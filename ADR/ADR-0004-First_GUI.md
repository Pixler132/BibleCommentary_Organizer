# ADR-0004: First version of the GUI

**Status:** Accepted, 2026-12-18. The owner set the features; the details under "Chosen while building" can still change.

## Context

The first need is to read several commentaries on the same chapter together.

## Decision

Set by the owner:

- PySide, with dropdowns for book and chapter.
- A checklist of commentaries on the right.
- The ticked commentaries stacked in one scrolling view, with a line between them.

Chosen while building:

- The app opens the database read-only, so it can't damage the data.
- A ticked commentary with nothing on the chapter says so instead of disappearing.
- For a commentary written in sections, a comment is labelled "From verse 5" when its end isn't recorded.
- Sources that hold only word notes are not listed.

## Consequences

- On the trial data the longest chapters opened in about 0.05 seconds with all six commentaries ticked.
- Unticking a commentary above the one being read shifts the text.
- Verse lookup, grouping and word notes are possible with the database but not in this version.
