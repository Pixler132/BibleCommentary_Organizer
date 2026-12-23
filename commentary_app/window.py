"""The main window: book and chapter dropdowns, commentary checklist, stacked reading view, player."""
from PySide6.QtCore import QSize, Qt, QUrl
from PySide6.QtGui import (QColor, QFont, QTextBlockFormat, QTextCharFormat, QTextCursor, QTextFormat,
                           QTextLength)
from PySide6.QtMultimedia import QAudioOutput, QMediaPlayer
from PySide6.QtWidgets import (QApplication, QComboBox, QHBoxLayout, QLabel, QListWidget,
                               QListWidgetItem, QMainWindow, QPushButton, QSlider, QSplitter,
                               QStyledItemDelegate, QTextBrowser, QTextEdit, QVBoxLayout, QWidget)

from commentary_app.audio import find_audio
from commentary_app.theme import CHECKBOX_SIZE, COLORS, apply_mode, save_mode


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


def clock(milliseconds):
    seconds = milliseconds // 1000
    hours, minutes = seconds // 3600, seconds // 60 % 60
    return f"{hours}:{minutes:02}:{seconds % 60:02}" if hours else f"{minutes}:{seconds % 60:02}"


class Page:
    """Writes the reading view block by block and remembers where each comment's text went.

    The places let a sentence of a comment, given as character offsets in its body, be found on screen.
    """
    def __init__(self, document, font_size):
        self.cursor = QTextCursor(document)
        self.formats = {}
        for kind, size, weight, top, bottom in (("title", 1.5, QFont.Bold, 14, 8),
                                                ("verses", 1.0, QFont.Bold, 10, 4),
                                                ("text", 1.0, QFont.Normal, 0, 8),
                                                ("note", 1.0, QFont.Normal, 0, 8)):
            block, char = QTextBlockFormat(), QTextCharFormat()
            block.setTopMargin(top)
            block.setBottomMargin(bottom)
            char.setFontPointSize(font_size * size)
            char.setFontWeight(weight)
            char.setFontItalic(kind == "note")
            self.formats[kind] = block, char

    def add(self, kind, text):
        """Adds one paragraph and returns where its text starts."""
        if not self.cursor.document().isEmpty():
            self.cursor.insertBlock()
        block, char = self.formats[kind]
        self.cursor.setBlockFormat(block)
        start = self.cursor.position()
        self.cursor.insertText(text, char)
        return start

    def add_line(self):
        rule = QTextBlockFormat()
        rule.setProperty(QTextFormat.BlockTrailingHorizontalRulerWidth,
                         QTextLength(QTextLength.PercentageLength, 100))
        self.cursor.insertBlock(rule)

    def add_commentary(self, title, style, entries):
        """Returns, for each comment, its lines as (start in body, end in body, start on screen, text)."""
        self.add("title", title)
        if not entries:
            self.add("note", "Nothing on this chapter.")
        places = []
        for start, end, body in entries:
            self.add("verses", verse_label(start, end, style))
            lines, offset = [], 0
            for line in body.splitlines(keepends=True):
                text = line.strip()
                if text:
                    begin = offset + len(line) - len(line.lstrip())
                    lines.append((begin, begin + len(text), self.add("text", text), text))
                offset += len(line)
            places.append(lines)
        return places


def screen_position(lines, offset):
    """Where a character of a comment's body is on screen. Offsets in a gap go to the nearest text."""
    if not lines:
        return None
    begin, end, start, text = lines[0]
    for line in lines:
        if line[0] > offset:
            break
        begin, end, start, text = line
    count = min(max(offset - begin, 0), len(text))
    return start + len(text[:count].encode("utf-16-le")) // 2  # Qt counts in UTF-16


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
        self.reader.document().setUndoRedoEnabled(False)
        self.checklist = QListWidget()
        self.checklist.setWordWrap(True)
        self.checklist.setItemDelegate(ChecklistRow(self.checklist))
        self.checklist.setResizeMode(QListWidget.Adjust)  # wrap titles again when resized
        self.checklist.setHorizontalScrollBarPolicy(Qt.ScrollBarAlwaysOff)

        self.mode_button = QPushButton()
        self.label_mode_button()

        # The player: only commentaries that are ticked and have finished audio for the chapter.
        self.listen = QComboBox()
        self.listen.setSizeAdjustPolicy(QComboBox.AdjustToContents)
        self.play_button = QPushButton("Play")
        self.seek = QSlider(Qt.Horizontal)
        self.time = QLabel()
        self.player = QMediaPlayer(self)
        self.player.setAudioOutput(QAudioOutput(self))
        self.audio = {}        # commentary id: ChapterAudio, for the chapter shown
        self.places = {}       # commentary id: where each comment's lines are on screen
        self.loaded = None     # (commentary id, audio file) in the player
        self.spoken = None     # the sentence highlighted

        top = QHBoxLayout()
        for label, box in (("Book", self.books), ("Chapter", self.chapters)):
            top.addWidget(QLabel(label))
            top.addWidget(box)
        top.addStretch()
        top.addWidget(self.mode_button)

        bottom = QHBoxLayout()
        bottom.addWidget(QLabel("Listen to"))
        bottom.addWidget(self.listen)
        bottom.addWidget(self.play_button)
        bottom.addWidget(self.seek, 1)
        bottom.addWidget(self.time)

        left, right = QWidget(), QWidget()
        left_layout, right_layout = QVBoxLayout(left), QVBoxLayout(right)
        left_layout.addLayout(top)
        left_layout.addWidget(self.reader)
        left_layout.addLayout(bottom)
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
        self.listen.currentIndexChanged.connect(self.load_audio)
        self.play_button.clicked.connect(self.play_or_pause)
        self.seek.valueChanged.connect(self.seek_clicked)
        self.seek.sliderReleased.connect(lambda: self.player.setPosition(self.seek.value()))
        self.player.durationChanged.connect(self.seek.setMaximum)
        self.player.positionChanged.connect(self.follow)
        self.player.playbackStateChanged.connect(self.label_play_button)
        self.player.errorOccurred.connect(lambda _, message: self.time.setText(f"Can't play: {message}"))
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
        for commentary_id, code, title, style in self.db.execute(
                "SELECT id, code, title, style FROM commentary ORDER BY title"):
            books = covers.get(commentary_id)
            if not books:  # only word notes, so there is nothing to show here
                continue
            covered, total = sum(books.values()), sum(book_totals[t] for t in books)
            label = title if covered == total else f"{title} ({covered} of {total} books)"
            groups[tuple(sorted(books))].append((label, (commentary_id, code, title, style)))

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
        self.highlight(self.spoken, scroll=False)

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
        """Redraw the checked commentaries, keeping the scroll position, and look for their audio."""
        bar = self.reader.verticalScrollBar()
        position = bar.value()
        self.reader.setExtraSelections([])
        self.reader.clear()
        page = Page(self.reader.document(), self.reader.font().pointSizeF())
        page.cursor.beginEditBlock()
        self.places, self.audio, titles = {}, {}, {}
        book_id, book_code = self.db.execute("SELECT id, code FROM book WHERE id = ?",
                                             (self.books.currentData(),)).fetchone()
        chapter = int(self.chapters.currentText())
        for item in (self.checklist.item(i) for i in range(self.checklist.count())):
            if item.checkState() != Qt.Checked:
                continue
            commentary_id, code, title, style = item.data(Qt.UserRole)
            entries = self.db.execute(
                """SELECT verse_start, verse_end, body FROM entry
                   WHERE chapter_id = ? AND commentary_id = ?
                   ORDER BY verse_start, id""",
                (self.chapters.currentData(), commentary_id)).fetchall()
            if self.places:
                page.add_line()
            self.places[commentary_id] = page.add_commentary(title, style, entries)
            audio = find_audio(code, book_id, book_code, chapter, entries) if entries else None
            if audio:
                self.audio[commentary_id], titles[commentary_id] = audio, title
        if not self.places:
            page.add("note", "Tick a commentary on the right to read it here.")
        page.cursor.endEditBlock()
        bar.setValue(position)
        self.fill_listen(titles)

    def fill_listen(self, titles):
        """Offer the ticked commentaries that have audio, keeping the one chosen if it is still there."""
        chosen = self.loaded[0] if self.loaded else self.listen.currentData()
        self.listen.blockSignals(True)
        self.listen.clear()
        for commentary_id, title in titles.items():
            self.listen.addItem(title, commentary_id)
        if chosen in titles:
            self.listen.setCurrentIndex(self.listen.findData(chosen))
        self.listen.blockSignals(False)
        has_audio = bool(titles)
        for widget in (self.listen, self.play_button, self.seek):
            widget.setEnabled(has_audio)
        self.load_audio()

    def load_audio(self):
        commentary_id = self.listen.currentData()
        audio = self.audio.get(commentary_id)
        if audio is None:
            self.player.stop()
            self.player.setSource(QUrl())
            self.loaded = self.spoken = None
            self.seek.setValue(0)
            self.time.setText("No audio for this chapter yet")
            return
        if self.loaded != (commentary_id, audio.path):
            self.player.stop()
            self.player.setSource(QUrl.fromLocalFile(str(audio.path)))
            self.loaded, self.spoken = (commentary_id, audio.path), None
            self.follow(0)
        else:
            self.highlight(self.spoken, scroll=False)  # the page was redrawn

    def play_or_pause(self):
        if self.player.playbackState() == QMediaPlayer.PlayingState:
            self.player.pause()
        else:
            self.player.play()

    def label_play_button(self, state):
        self.play_button.setText("Pause" if state == QMediaPlayer.PlayingState else "Play")

    def seek_clicked(self, value):
        """A click on the bar moves the sound; a drag moves it when let go."""
        if not self.seek.isSliderDown():
            self.player.setPosition(value)

    def follow(self, milliseconds):
        """Keep the bar, the time and the highlight in step with the sound."""
        if not self.seek.isSliderDown():
            self.seek.blockSignals(True)
            self.seek.setValue(milliseconds)
            self.seek.blockSignals(False)
        self.time.setText(f"{clock(milliseconds)} / {clock(self.player.duration())}")
        if self.loaded:
            sentence = self.audio[self.loaded[0]].sentence_at(milliseconds / 1000)
            if sentence != self.spoken:
                self.spoken = sentence
                self.highlight(sentence, scroll=True)

    def highlight(self, sentence, scroll):
        """Colour and underline the sentence being read, and bring it into view if it is out of sight."""
        if sentence is None or not self.loaded:
            self.reader.setExtraSelections([])
            return
        commentary_id = self.loaded[0]
        said = self.audio[commentary_id].sentences[sentence]
        places = self.places.get(commentary_id)
        if places is None or said["comment"] >= len(places):
            return
        lines = places[said["comment"]]
        start, end = screen_position(lines, said["from"]), screen_position(lines, said["to"])
        if start is None:
            return
        colors = COLORS[self.mode]
        selection = QTextEdit.ExtraSelection()
        selection.cursor = QTextCursor(self.reader.document())
        selection.cursor.setPosition(start)
        selection.cursor.setPosition(end, QTextCursor.KeepAnchor)
        selection.format.setBackground(QColor(colors["speaking"]))
        selection.format.setForeground(QColor(colors["speaking_text"]))
        selection.format.setFontUnderline(True)
        self.reader.setExtraSelections([selection])
        if scroll:
            at_start = QTextCursor(self.reader.document())
            at_start.setPosition(start)
            where = self.reader.cursorRect(at_start)
            height = self.reader.viewport().height()
            if where.top() < 0 or where.bottom() > height:
                bar = self.reader.verticalScrollBar()
                bar.setValue(bar.value() + where.top() - height // 3)
