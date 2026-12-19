"""Opening the commentary database. Its tables are defined in database/schema.sql."""
import sqlite3
from pathlib import Path

DEFAULT_DB = Path(__file__).resolve().parent.parent / "database" / "commentaries.db"


def open_database(path):
    """Open read-only: the app never changes the data, and a wrong path isn't created."""
    db = sqlite3.connect(Path(path).resolve().as_uri() + "?mode=ro", uri=True)
    db.execute("PRAGMA foreign_keys = ON")
    return db
