# ADR-0003: Database design

**Status:** Accepted, 2026-12-18

## Context

Commentaries divide the Bible differently: by verse, by group of verses, or by chapter. They must
all be found by book and chapter, and by verse where the source allows. The owner asked for a
design from general data management practice, not one copied from other Bible databases.

## Decision

- SQLite, in one file.
- `book` has chapters, `chapter` has entries, and each `entry` belongs to one `commentary`.
- Chapter is the shared level, because every source has it. The verse is optional; empty means the whole chapter.
- Comments are stored as the source divides them. If the source doesn't say where a comment ends, that stays empty.
- Notes on single Greek or Hebrew words have their own table, `word_note`.
- The database refuses bad data through foreign keys, checks and strict types.

## Consequences

- Looking up a chapter or verse took about 1 ms in a trial with 89,663 comments.
- SQLite leaves foreign keys off by default, so every connection must turn them on.
- A comment that runs across two chapters is stored under the one where it starts.
- Sources may number verses differently, especially in the Psalms. This is not checked yet.

Tables: [schema.sql](../database/schema.sql). Research: [database design](../Notes/2026-12-18_database_design.md).
