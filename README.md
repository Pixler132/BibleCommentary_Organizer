# BibleCommentary_Organizer

Gathers public domain English Bible commentaries and shows them side by side, chapter by chapter.

## Run it

In VS Code, open `main.py` and press Run, or press F5. From a terminal: `.venv/bin/python main.py`

First time on a new machine:

```
python3 -m venv .venv
.venv/bin/pip install -r requirements.txt
.venv/bin/python database/unpack_database.py
```

The last line unpacks the database that comes with the project. To build it from the original sources
instead, run `database/build_database.py`, which downloads them (about 175 MB).

## Where things are

| Path | What it holds |
|---|---|
| `main.py` | **start here**: runs the app |
| `commentary_app/` | the app's code: `window.py` (the screen), `theme.py` (light and dark colours), `database.py` (opening the data) |
| `database/` | table definitions, example queries, the build script, the packed database and the script that unpacks it |
| `reference/` | the list of commentaries, and the original files |
| `ADR/` | what was decided, and why |
| `Notes/` | the research behind the decisions |
