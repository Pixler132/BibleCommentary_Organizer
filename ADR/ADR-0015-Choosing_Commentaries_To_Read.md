# ADR-0015: Choosing the commentaries to read on the tablet, and their order

**Status:** Accepted, 2026-12-25 (owner). Changes the tablet's reading screen from [ADR-0012](ADR-0012-Tablet_App_Plan.md)
(chunk 3); the desktop app is unchanged.

## Context

The reading screen's top row listed every commentary in the database under the group headings of
ADR-0008, also the ones with nothing on the chapter (Barnes on Genesis, for example). Its order was fixed.
The owner wants to choose the order, and to see only what is there.

## Decision

Set by the owner, 2026-12-25:

- **The top row lists only the commentaries with comments on the chapter.** ("The clickable options on the
  top should only ever be the items that actually have commentary on chapter x y z.")
- **The first chapter opened after the app starts asks first.** A list of the commentaries on that chapter,
  each with a round bubble: tap to tick it, and a ticked bubble shows its number in the reading order. Drag a
  commentary by its handle (≡) to move it. Read opens the chapter.
- **Later chapters open straight to the reading screen** with the same choice and order; the top row is for
  changes after that ("the top bar is nice for after that is done").

Claude's, while building:

- The text is stacked in the chosen order, and the top row uses it too. The group headings are left out of
  the tablet's top row, because the person's order can mix the groups.
- A commentary not on the first chapter (Barnes, when the first chapter is in the Old Testament) joins the
  end of the order, unticked, when a chapter with it is first opened.
- The choice is kept while the app runs, like the ticks before. Keeping it across restarts belongs with
  user.db (chunk 6).

## Consequences

- The reading screen and the chooser share one place for the choice (`Reading.java`).
- Word notes alone don't put a commentary in the list, as with the groups (ADR-0008).
