# ADR-0009: A packed copy of the database in git

**Status:** Accepted, 2026-12-18. Replaces the line in [ADR-0005](ADR-0005-Project_Layout.md) and
[ADR-0006](ADR-0006-Public_Domain_Or_MIT_Only.md) that keeps the built database out of git.

## Context

The owner wants another machine to get the data from GitHub. The texts are public domain, so they may
be shared. GitHub refuses files over 100 MB, and the database is 228 MB.

## Decision

- `database/commentaries.db.xz` is in git: the whole database, compressed to 48 MB.
- `database/unpack_database.py` unpacks it and checks its SHA-256 fingerprint.
- The unpacked database and the raw downloads stay out of git. The raw John Gill file still holds modern notes.

## Consequences

- A fresh copy of the project works without downloading or building anything.
- Git keeps every version, so each new packed copy adds about 48 MB for good. Pack it again only when the data has really changed.
- After a rebuild, the packed copy and the fingerprint in the script must be updated together.
