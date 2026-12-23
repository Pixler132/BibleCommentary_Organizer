"""Light and dark mode: the colours, the checkbox look, and remembering the choice."""
from pathlib import Path

from PySide6.QtCore import QSettings, Qt
from PySide6.QtGui import QColor, QPalette

CHECK_IMAGE = (Path(__file__).resolve().parent / "check.svg").as_posix()
CHECKBOX_SIZE = 22  # outline included

COLORS = {
    "light": {"window": "#f1f2f4", "base": "#ffffff", "button": "#e4e6ea", "text": "#1b1d21",
              "muted": "#6b7078", "accent": "#1d5fd1", "box": "#ffffff", "box_border": "#4a505a",
              "speaking": "#ffd9b3", "speaking_text": "#1b1d21"},
    "dark": {"window": "#26282c", "base": "#1b1c1f", "button": "#363940", "text": "#e6e7ea",
             "muted": "#9a9fa8", "accent": "#2f6fe0", "box": "#33363d", "box_border": "#c3c7ce",
             "speaking": "#5a4500", "speaking_text": "#ffffff"},
}


def settings():
    return QSettings("BibleCommentaryOrganizer", "BibleCommentaryOrganizer")


def starting_mode(app):
    """The mode picked last time, or the system's if none has been picked."""
    saved = settings().value("mode")
    if saved in COLORS:
        return saved
    return "dark" if app.styleHints().colorScheme() == Qt.ColorScheme.Dark else "light"


def save_mode(mode):
    settings().setValue("mode", mode)


def apply_mode(app, mode):
    colors = COLORS[mode]
    # Also tells the system, so the title bar can match.
    app.styleHints().setColorScheme(
        Qt.ColorScheme.Dark if mode == "dark" else Qt.ColorScheme.Light)
    app.setStyle("Fusion")  # the same look on every system, and it follows the palette

    # Qt works out the shades in between from the button and window colours.
    palette = QPalette(QColor(colors["button"]), QColor(colors["window"]))
    for role, name in ((QPalette.WindowText, "text"), (QPalette.Text, "text"),
                       (QPalette.ButtonText, "text"), (QPalette.ToolTipText, "text"),
                       (QPalette.Base, "base"), (QPalette.AlternateBase, "window"),
                       (QPalette.ToolTipBase, "window"), (QPalette.PlaceholderText, "muted"),
                       (QPalette.Highlight, "accent"), (QPalette.Link, "accent")):
        palette.setColor(role, QColor(colors[name]))
    palette.setColor(QPalette.HighlightedText, QColor("#ffffff"))
    for role in (QPalette.WindowText, QPalette.Text, QPalette.ButtonText):
        palette.setColor(QPalette.Disabled, role, QColor(colors["muted"]))
    app.setPalette(palette)

    app.setStyleSheet(f"""
        QListView::indicator {{
            width: {CHECKBOX_SIZE - 4}px; height: {CHECKBOX_SIZE - 4}px; border-radius: 4px;
            border: 2px solid {colors["box_border"]}; background: {colors["box"]};
        }}
        QListView::indicator:hover {{ border-color: {colors["accent"]}; }}
        QListView::indicator:checked {{
            background: {colors["accent"]}; image: url("{CHECK_IMAGE}");
        }}
    """)
