# Rendering for days without losing work

**Question:** how should the audio rendering save its progress, so that a power cut or crash costs little
and never leaves a damaged file that looks finished?

## What the sources say

| Point | Source | Grade |
|---|---|---|
| `rename` replaces a file in one step: there is never a moment with half a file | [rename(2)](https://man7.org/linux/man-pages/man2/rename.2.html) | High |
| `fsync` on a file doesn't put its folder entry on disk; the folder needs its own `fsync` | [fsync(2)](https://man7.org/linux/man-pages/man2/fsync.2.html) | High |
| The full order: temporary file on the same disk, write, `fsync`, rename, `fsync` the folder | [LWN, Ensuring data reaches disk](https://lwn.net/Articles/457667/) | Moderate |
| Write errors may only show up at `fsync`, so its result must be checked | the same article | Moderate |
| SQLite's write-ahead log needs `synchronous=FULL` to keep every commit through a power cut | [SQLite pragmas](https://www.sqlite.org/pragma.html) | High |

## Ruling

- **The finished files are the record of progress.** A separate progress file or database could disagree with
  them after a power cut. SQLite would be safe, but it would be a second record to keep in step.
- A chapter is done when its `.json` exists, its `.opus` has the recorded size, and the text is unchanged.
  The `.json` is written last. Size, not the whole fingerprint, is checked at each start, to start quickly.
- Each new file is played back in full before it counts.
- `render.log` is for people to read. Nothing depends on it.

| What goes wrong | What happens |
|---|---|
| Power cut or crash | The unfinished chapter is cleared and made again. Finished ones are skipped |
| The renderer crashes | The window starts it again, up to 5 times without a saved chapter in between |
| It hangs for 5 minutes | The window ends it and starts it again |
| The window is closed or dies | The renderer notices and stops |
| Started twice | The second one refuses |
| One chapter fails | It is logged and passed over, and tried again at the next start |
| Three chapters in a row fail | It stops and says so |
| Under 5 GB of disk left | It stops and says so |
| The graphics card can't be used | It refuses to start, instead of quietly running far slower |
| The computer would go to sleep | Sleep is held off while it renders |

**Tested 2026-12-18:** the renderer killed by force in mid-chapter, resuming, a damaged finished file, a
second start, both stop buttons, and the window killed by force. **Not tested:** a real power cut, a hang, a
full disk, and a run lasting days.

## Speed on this machine (GTX 1660, 6 GB)

| Setting | Times faster than speech |
|---|---|
| Processor, while the computer was in use | 0.9 |
| Graphics card, one sentence at a time | 12 |
| Graphics card, two at a time (**used**) | 16 |
| Graphics card, three at a time | 17 |

Whole chapters, with pauses, encoding and checking, came out at about 13. That puts Matthew Henry at about 2.3
days and all eight at about 11, nonstop. Card memory grew to 5.6 of 6 GB until it was handed back after
every sentence, which cost no speed; then it peaked near 2.2 GB.
