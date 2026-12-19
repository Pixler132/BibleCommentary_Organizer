"""The main window: book and chapter dropdowns, commentary checklist, stacked reading view."""
from html import escape

from PySide6.QtCore import Qt
from PySide6.QtWidgets import (QComboBox, QHBoxLayout, QLabel, QListWidget, QListWidgetItem,
                               QMainWindow, QSplitter, QTextBrowser, QVBoxLayout, QWidget)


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


class MainWindow(QMainWindow):
    def __init__(self, db):
        super().__init__()
        self.db = db
        self.setWindowTitle("Bible Commentaries")
        self.resize(1200, 760)

        self.books = QComboBox()
        self.chapters = QComboBox()
        self.reader = QTextBrowser()
        self.checklist = QListWidget()
        self.checklist.setWordWrap(True)

        top = QHBoxLayout()
        for label, box in (("Book", self.books), ("Chapter", self.chapters)):
            top.addWidget(QLabel(label))
            top.addWidget(box)
        top.addStretch()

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
        # Sources holding only word notes have nothing to show here, so they aren't listed.
        for row in db.execute("""SELECT id, title, style FROM commentary c
                                 WHERE EXISTS (SELECT 1 FROM entry WHERE commentary_id = c.id)
                                 ORDER BY title"""):
            item = QListWidgetItem(row[1])
            item.setData(Qt.UserRole, row)
            item.setFlags(Qt.ItemIsEnabled | Qt.ItemIsUserCheckable)
            item.setCheckState(Qt.Unchecked)
            self.checklist.addItem(item)

        self.books.currentIndexChanged.connect(self.fill_chapters)
        self.chapters.currentIndexChanged.connect(self.show_chapter)
        self.checklist.itemChanged.connect(self.refresh)
        self.fill_chapters()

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
