# ADR-0005: Project layout

**Status:** Accepted, 2026-12-18. The owner asked for `main.py` on the root, an `ADR` folder, and
running from VS Code. The name `commentary_app` and the split inside it can still change.

The database is now also in git, packed: [ADR-0009](ADR-0009-Packed_Database_In_Git.md).

## Context

The GUI began as `gui/main.py`, which hid the file you start the app with. Python projects usually
use a "flat" layout, with the code folder directly under the root, or a "src" layout, with it
inside `src/`. The src layout has to be installed before it runs.

## Decision

We use the flat layout:

```
main.py             start here
commentary_app/     the app's code: window.py, database.py
database/           table definitions, build script, the database file
reference/          the commentaries' original files and their list
ADR/                decisions
Notes/              research
.vscode/            settings for running from VS Code
requirements.txt    what to install
```

- `main.py` only starts the app. New code goes in `commentary_app/`.
- PySide6 is installed in `.venv/` inside the project, and VS Code is set to use it.
- The database file stays out of git: it can be rebuilt, and GitHub refuses files over 100 MB.

## Consequences

- `main.py` runs directly, with nothing to install beyond `requirements.txt`.
- A fresh copy of the project has no database until `database/build_database.py` is run.
- If the app is ever packaged for other people, this choice should be looked at again.

Research: [project layout](../Notes/2026-12-18_project_layout.md).
