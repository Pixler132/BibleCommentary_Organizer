# ADR-0011: The app plays the audio as it is, and skips what isn't made yet

**Status:** Accepted, 2026-12-23. Builds on [ADR-0010](ADR-0010-Audio_Rendering.md).

## Context

The audio takes days to make, and the owner wants to use it while the rest is still being made. Asked
for (owner): look for the audio as it becomes ready; where it isn't there, skip it, the same as for a
chapter a commentary doesn't have.

## Decision

Set by the owner:

- The app reads `audio/` directly. Nothing is converted: the `.opus` and `.json` files are the format the app uses.
- A chapter without finished audio is skipped quietly. It is not an error.

Chosen while building:

- Audio is looked for each time a chapter is shown, so newly finished chapters appear without restarting.
- A chapter has audio only if it passes the renderer's own test for "done": the `.json` is there, the
  `.opus` has the size it records, and the fingerprint of the text matches. A chapter being made, or made
  from older text, counts as none. `fingerprint()` in `commentary_app/audio.py` must stay the same as the renderer's.
- A player under the reading view: "Listen to" offers only the ticked commentaries with audio for the
  chapter, then Play/Pause, a seek bar and the time. With none, it is greyed out and says "No audio for this chapter yet".
- The sentence being read is coloured and underlined, in the colours of the
  [audio_render plan](../Notes/2026-12-18_audio_render.md#highlight-colours), and scrolled into view when it leaves the screen.
- To place the highlight exactly, the reading view is built paragraph by paragraph instead of from HTML.
  HTML would merge spaces and lose the link between the text on screen and the offsets in the `.json`.
- Changing chapter stops the sound. It does not go on to the next chapter.
- QtMultimedia comes from `PySide6-Addons`, now in `requirements.txt`.

## Consequences

- Tested 2026-12-23, without a screen and with the sound muted: Qt plays the `.opus` files. Every sentence of
  Matthew Henry and Adam Clarke on Genesis 1, Psalm 119, John 1 and Revelation 22 (3,871 in all) highlights exactly
  its own text. Seeking works, and Keil & Delitzsch, not yet made, is skipped.
- **Not tested:** listening on speakers, and how the highlight looks on a real screen.
- Psalm 119 with all eight commentaries ticked takes about 0.7 seconds to draw, up from about 0.05 with HTML.
