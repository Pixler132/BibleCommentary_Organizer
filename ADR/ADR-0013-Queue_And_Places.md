# ADR-0013: The tablet's audio queue, places and test set

**Status:** Accepted, 2026-12-25 (owner). Adds to [ADR-0012](ADR-0012-Tablet_App_Plan.md) (chunks 4, 6 and 7).

## Context

ADR-0012 plans a queue, "last heard" places and bookmarks, but not how they behave together. The owner set
the behaviour before chunk 4, so the player is built for it from the start. The aim: whatever the app does
to what's playing, it should be clear, and a place in a recording is never lost without a warning.

## Decision

Set by the owner, 2026-12-25:

- **The test set is Genesis.** Adam Clarke (all 50 chapters, 312 MB) is the main one; Jamieson, Fausset &
  Brown (50 chapters, 69 MB, short) is the second, so "two commentaries in the queue" can be tested. Both
  are pushed to internal storage (ADR-0012: internal while building). Chunks 4, 6 and 7 are judged on them.
- **The checkboxes choose what to read, nothing else.** Ticking or unticking on the reading screen never
  changes what plays. Each commentary on the reading screen has its own "Add to queue".
- **Adding goes to the end of the queue.** What is playing keeps playing. The queue can be reordered by
  dragging.
- **Removing keeps the others and their places.** Taking one item out leaves the rest in their order; if
  another item is playing, it keeps playing from where it is.
- **Removing the one playing asks first**, and says what will happen: playback stops, and the place
  reached (e.g. 12:34) stays saved in "Last heard". Nothing is erased without that message.
- **Places are remembered** (as ADR-0012): the last place heard for each commentary and chapter, saved
  every 5 seconds while playing and on pause, skip and stop; the queue and its current position are saved
  too, so after closing the app it opens where it stopped. Named bookmarks besides.

## Consequences

- The queue, places and bookmarks live in `user.db` (ADR-0012), so they survive restarts and a card swap.
- The reading screen needs an "Add to queue" for each commentary shown; chunk 4 adds it with the player.
- The confirmation needs the place to show, so the player must know the position of the item playing at
  any time, not only when it saves.
- The queue screen (drag by the handle to reorder, tap to play, cross to remove) was built with chunk 4,
  ahead of ADR-0012's chunk 6, at the owner's request (2026-12-25). Keeping the queue across a restart is
  still chunk 6. Until "Last heard" exists (chunk 7), the warning for removing the item playing says only
  "This stops playback. You were at 12:34."; the words about "Last heard" are added with it.
