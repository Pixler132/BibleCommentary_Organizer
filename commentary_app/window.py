"""The main window: book and chapter dropdowns, commentary checklist, stacked reading view."""
from html import escape

from PySide6.QtCore import QSize, Qt
from PySide6.QtWidgets import (QApplication, QComboBox, QHBoxLayout, QLabel, QListWidget,
                               QListWidgetItem, QMainWindow, QPushButton, QSplitter,
                               QStyledItemDelegate, QTextBrowser, QVBoxLayout, QWidget)

from commentary_app.theme import CHECKBOX_SIZE, apply_mode, save_mode


# The checklist's groups in order: the testaments covered, and the heading.
GROUPS = [(("NT", "OT"), "Full Bible"), (("OT",), "Old Testament only"),
          (("NT",), "New Testament only")]


def verse_label(start, end, style):
    if start is None:
        return "Whole chapter"
    if end is not None and end != start:
        return f"Verses {start}\u2013{end}"
    # A section's end is often not recorded, so don't present it as one verse.
    if style == "section" and end is None:
        return f"From verse {start}"
    return f"Verse {start}"


def commentary_html(title, style, entries):
    parts = [f"<h2>{escape(title)}</h2>"]
    if not entries:
        parts.append("<p><i>Nothing on this chapter.</i></p>")
    for start, end, body in entries:
        parts.append(f"<h4>{verse_label(start, end, style)}</h4>")
        parts += [f"<p>{escape(line)}</p>" for line in body.splitlines() if line.strip()]
    return "".join(parts)


class ChecklistRow(QStyledItemDelegate):
    """Makes each row tall enough for its whole title and for the checkbox.

    Qt's own size leaves out the checkbox's outline, which clips the box and the title.
    """
    def sizeHint(self, option, index):
        width = self.parent().viewport().width()
        text_width = width - CHECKBOX_SIZE - 20  # 20: the gaps around the box and the title
        text = option.fontMetrics.boundingRect(0, 0, text_width, 10000, Qt.TextWordWrap,
                                               index.data())
        return QSize(width, max(text.height(), CHECKBOX_SIZE) + 10)


class MainWindow(QMainWindow):
    def __init__(self, db, mode):
        super().__init__()
        self.db = db
        self.mode = mode
        self.setWindowTitle("Bible Commentaries")
        self.resize(1200, 760)

        self.books = QComboBox()
        self.chapters = QComboBox()
        self.reader = QTextBrowser()
        self.checklist = QListWidget()
        self.checklist.setWordWrap(True)
        self.checklist.setItemDelegate(ChecklistRow(self.checklist))
        self.checklist.setResizeMode(QListWidget.Adjust)  # wrap titles again when resized
        self.checklist.setHorizontalScrollBarPolicy(Qt.ScrollBarAlwaysOff)

        self.mode_button = QPushButton()
        self.label_mode_button()

        top = QHBoxLayout()
        for label, box in (("Book", self.books), ("Chapter", self.chapters)):
            top.addWidget(QLabel(label))
            top.addWidget(box)
        top.addStretch()
        top.addWidget(self.mode_button)

        left, right = QWidget(), QWidget()
        left_layout, right_layout = QVBoxLayout(left), QVBoxLayout(right)
        left_layout.addLayout(top)
        left_layout.addWidget(self.reader)
        right_layout.addWidget(QLabel("Commentaries"))
        right_layout.addWidget(self.checklist)
        splitter = QSplitter()
        splitter.addWidget(left)
        splitter.addWidget(right)
        splitter.setStretchFactor(0, 1)
        splitter.setSizes([880, 320])
        self.setCentralWidget(splitter)

        for book_id, name in db.execute("SELECT id, name FROM book ORDER BY id"):
            self.books.addItem(name, book_id)
        self.fill_checklist()

        self.mode_button.clicked.connect(self.switch_mode)
        self.books.currentIndexChanged.connect(self.fill_chapters)
        self.chapters.currentIndexChanged.connect(self.show_chapter)
        self.checklist.itemChanged.connect(self.refresh)
        self.fill_chapters()

    def fill_checklist(self):
        """List the commentaries in groups, by the testaments they have comments on."""
        book_totals = dict(self.db.execute("SELECT testament, COUNT(*) FROM book GROUP BY testament"))
        groups = {testaments: [] for testaments, _ in GROUPS}
        covers = {}
        # The inner SELECT reads only an index, which keeps the app quick to start.
        for commentary_id, testament, count in self.db.execute(
                """SELECT commentary_id, testament, COUNT(DISTINCT book_id)
                   FROM (SELECT DISTINCT commentary_id, chapter_id FROM entry)
                   JOIN chapter ON chapter.id = chapter_id JOIN book ON book.id = book_id
                   GROUP BY commentary_id, testament"""):
            covers.setdefault(commentary_id, {})[testament] = count
        for commentary_id, title, style in self.db.execute(
                "SELECT id, title, style FROM commentary ORDER BY title"):
            books = covers.get(commentary_id)
            if not books:  # only word notes, so there is nothing to show here
                continue
            covered, total = sum(books.values()), sum(book_totals[t] for t in books)
            label = title if covered == total else f"{title} ({covered} of {total} books)"
            groups[tuple(sorted(books))].append((label, (commentary_id, title, style)))

        for testaments, heading in GROUPS:
            if not groups[testaments]:
                continue
            item = QListWidgetItem(heading)
            item.setFlags(Qt.ItemIsEnabled)  # a heading has no checkbox
            font = item.font()
            font.setBold(True)
            item.setFont(font)
            self.checklist.addItem(item)
            for label, row in groups[testaments]:
                item = QListWidgetItem(label)
                item.setData(Qt.UserRole, row)
                item.setFlags(Qt.ItemIsEnabled | Qt.ItemIsUserCheckable)
                item.setCheckState(Qt.Unchecked)
                self.checklist.addItem(item)

    def label_mode_button(self):
        """The button names the mode it switches to."""
        self.mode_button.setText("Light mode" if self.mode == "dark" else "Dark mode")

    def switch_mode(self):
        self.mode = "light" if self.mode == "dark" else "dark"
        apply_mode(QApplication.instance(), self.mode)
        save_mode(self.mode)
        self.label_mode_button()

    def fill_chapters(self):
        self.chapters.blockSignals(True)  # show the new book once, not once per change
        self.chapters.clear()
        for chapter_id, number in self.db.execute(
                "SELECT id, number FROM chapter WHERE book_id = ? ORDER BY number",
                (self.books.currentData(),)):
            self.chapters.addItem(str(number), chapter_id)
        self.chapters.blockSignals(False)
        self.show_chapter()

    def show_chapter(self):
        self.refresh()
        self.reader.verticalScrollBar().setValue(0)

    def refresh(self):
        """Redraw the checked commentaries, keeping the scroll position."""
        items = [self.checklist.item(i) for i in range(self.checklist.count())]
        sections = []
        for item in items:
            if item.checkState() == Qt.Checked:
                commentary_id, title, style = item.data(Qt.UserRole)
                entries = self.db.execute(
                    """SELECT verse_start, verse_end, body FROM entry
                       WHERE chapter_id = ? AND commentary_id = ?
                       ORDER BY verse_start, id""",
                    (self.chapters.currentData(), commentary_id)).fetchall()
                sections.append(commentary_html(title, style, entries))
        bar = self.reader.verticalScrollBar()
        position = bar.value()
        self.reader.setHtml("<hr>".join(sections) or
                            "<p><i>Tick a commentary on the right to read it here.</i></p>")
        bar.setValue(position)
