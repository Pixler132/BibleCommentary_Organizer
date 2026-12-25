# ADR-0019: Several queues on the tablet, each deleted only after a question

**Status:** Accepted, 2026-12-25 (owner). Adds to [ADR-0018](ADR-0018-Front_Page_And_Kept_Queue.md).

## Context

The front page continues one queue. The owner: "a way to delete the queue as well, so we should be able to
have more than one, and an easy delete option with a 'sure to delete?' notification."

## Decision

Set by the owner, 2026-12-25 (chosen from options Claude offered):

- **"New queue" on the front page** keeps the current queue with its place and starts an empty one. Read
  and "Add more" fill whichever queue is current, as before.
- **A queue is named by what it starts with**, no typing: its first chapter and the commentaries on it,
  e.g. "Genesis 1 · Adam Clarke, Jamieson, Fausset & Brown", with "+N" past two commentaries and
  "(N chapters)" when it holds more than one chapter.
- **The front page:** the current queue keeps the big "Continue listening" card; under "Up next" are
  Queue (N), New queue and a trash button for it. Below, **"Other queues"**: one row each with its name and
  place ("At Adam Clarke, Genesis 1 · 41:42 · 2 items") and a trash button. Tapping a row makes that
  queue current, paused at its own place.
- **Deleting always asks first:** "Delete this queue?" with its name and place, and that the queue and its
  place are deleted and it can't be undone. Delete or Cancel. Deleting the current queue stops it and
  loads the most recently used other queue (or an empty one).

Claude's, for the build:

- `user.db` version 2: `queue(id, created_at, current_position, position_ms, saved_at)`,
  `queue_item(queue_id, position, media_id, file, title, artist)` (deleted with its queue), and
  `app_state(id = 1, current_queue_id)`. Version 1's single queue becomes queue 1.
- The player service does the switching, starting and deleting (Media3 custom commands), so it saves the
  place of the queue it leaves before it loads another, and nothing is saved into a queue being deleted.
- Empty queues left behind by "New queue" are removed when another queue is loaded; they are never listed.

## Consequences

- The queue screen still edits only the current queue; there is no delete-all there.
- Switching queues pauses playback; Continue starts the new one.
