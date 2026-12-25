# ADR-0016: The queue is filled from the choice, and "Add more" picks a book and chapter

**Status:** Accepted, 2026-12-25 (owner). Adds to [ADR-0013](ADR-0013-Queue_And_Places.md) and
[ADR-0015](ADR-0015-Choosing_Commentaries_To_Read.md).

## Context

With ADR-0015, the first chapter opened asks which commentaries to read and in what order. Adding each one to
the queue by hand afterwards repeats that choice. The owner wants the choice to fill the queue, and a plain
way to add more chapters.

## Decision

Set by the owner, 2026-12-25:

- **Read fills the queue and starts playing.** The ticked commentaries that have audio on the chapter go on
  the end of the queue in the chosen order, and the first of them plays.
- **"Add more" opens the book list, then the chapter list.** The chapter picked goes on the end of the queue
  with the same commentaries in the same order; what is playing keeps playing (ADR-0013). If nothing has
  been chosen yet, the chooser comes up for that chapter first.
- **The button is on the player bar**, so it is on the reading screen and the queue screen.

Claude's, while building:

- A commentary already in the queue for that chapter isn't added twice. Ones without audio are left out,
  with a message if none of them has any.
- After a chapter is picked, the queue screen opens; the picking screens close, so BACK returns to where
  "Add more" was pressed. The per-commentary "Add to queue" buttons stay on the reading screen.

## Consequences

- `QueueFill` builds and adds a chapter's items; the reading screen's own items are made the same way.
