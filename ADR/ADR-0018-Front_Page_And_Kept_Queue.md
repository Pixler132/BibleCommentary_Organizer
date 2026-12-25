# ADR-0018: The tablet's front page, and the queue kept across restarts

**Status:** Accepted, 2026-12-25 (owner asked for the front page; the layout below is Claude's, to be judged on
the tablet). Adds to [ADR-0012](ADR-0012-Tablet_App_Plan.md) and [ADR-0013](ADR-0013-Queue_And_Places.md);
brings the "kept after a restart" part of chunk 6 forward.

## Context

The app opened on the list of books, and the queue was lost whenever the player service ended. The owner:
"we should start with a front page with the last commentary queue loaded ... a front page that shows the last
audio so it can be easily continued."

## Decision

- **A front page is the first screen** (`HomeActivity`). At the top, "Continue listening": a large card with
  the commentary, the chapter and the time reached, and two buttons, **Continue** (Pause while playing) and
  **Read along** (the chapter's reading screen, with that commentary ticked). Below it, "Up next": the next
  few items of the queue and a button that opens the queue. Then **Browse the Bible**, the book list. The
  usual player bar runs along the bottom. With an empty queue the card says how to fill it.
- **The queue and its place are kept in `user.db`**, in internal storage (ADR-0012), not on the card. The
  player service saves them: the whole queue when it changes, and the item and position every 5 seconds
  while playing and on pause, skip, a move to another item and when the service ends. When the service
  starts it loads them back, paused at that place; an item whose file is no longer on the card is left out.
- **Tables** (general data management practice, as `Notes/2026-12-18_database_design.md`):
  `queue_item(position, media_id, file, title, artist)`, one row per item in play order, and
  `player_state(id = 1, current_position, position_ms, saved_at)`, a single row. The item keeps its file
  path and its two display lines, so the queue plays even before the commentaries database is opened.
  Plain tables, not STRICT (minSdk 29: Android 10-12 ship SQLite older than 3.37).

## Consequences

- The book list is no longer the first screen; BACK from it returns to the front page.
- `media_id` is "commentary id/chapter id" from `commentaries.db`. If a new database renumbers those ids,
  the queue still plays (it has the file), but Read along could open the wrong chapter. Not handled yet.
- Still to come from chunks 6 and 7: the chooser's order and the settings in `user.db`, "Last heard" for
  every commentary and chapter, and bookmarks.
