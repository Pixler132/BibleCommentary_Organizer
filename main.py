"""START HERE: runs the Bible commentary app.

In VS Code, open this file and press Run, or press F5. From a terminal:

    .venv/bin/python main.py [database file]
"""
import sqlite3
import sys
from pathlib import Path

from PySide6.QtWidgets import QApplication, QMessageBox

from commentary_app.database import DEFAULT_DB, open_database
from commentary_app.theme import apply_mode, starting_mode
from commentary_app.window import MainWindow


def main():
    app = QApplication(sys.argv)
    mode = starting_mode(app)
    apply_mode(app, mode)
    path = Path(app.arguments()[1]) if len(app.arguments()) > 1 else DEFAULT_DB
    try:
        window = MainWindow(open_database(path), mode)
    except sqlite3.Error as error:
        QMessageBox.critical(None, "Bible Commentaries", f"Can't read the database:\n{path}\n\n{error}")
        return 1
    window.show()
    return app.exec()


if __name__ == "__main__":
    sys.exit(main())
