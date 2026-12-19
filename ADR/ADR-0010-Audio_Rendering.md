# ADR-0010: Audio rendered by a separate program, one file per chapter

**Status:** Accepted, 2026-12-18. Research: [render_failsafe](../Notes/2026-12-18_render_failsafe.md),
[audio_render](../Notes/2026-12-18_audio_render.md).

## Context

All audio is made ahead of time, which takes days. The owner asked for a simple wxWidgets window that shows
it is still going, a log of where it is, a save after every chapter, and the graphics card where possible.

## Decision

- `audio_render/` is separate from the app. Its window uses the system's wxPython; the renderer is a second
  program with its own Python environment, so a crash in one doesn't end the other.
- Order: Matthew Henry first, then the rest by title, as the app lists them (owner).
- Audio goes in `audio/` in this project, ignored by git (owner).
- Each chapter is one `.opus` file plus one `.json` with the time of every sentence and its place in the original text.
- The finished files are the only record of progress.
- Not read aloud: Greek and Hebrew letters, source names such as `[CALVIN]`, and the footnotes of Gill and Barnes.

## Consequences

- Opus at 32 kbps, about 48 GB in all. **The owner has not confirmed this.** Change `BITRATE` before the full run.
- Changing the clean-up rules doesn't redo finished chapters. Delete their files to have them made again.
