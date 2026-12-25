# ADR-0012: A tablet app, fed by this PC over Wi-Fi (plan)

**Status:** Proposed, 2026-12-25. A plan only: nothing is built. Research: [tablet_app](../Notes/2026-12-25_tablet_app.md).

## Context

The owner wants the commentaries and their audio on the Galaxy Tab A 8.0 (SM-T290, LineageOS 22.2 = Android 15,
82 GB free on its SD card). The audio takes days to make (ADR-0010), so the tablet should pick up each chapter
as the renderer finishes it, the way the desktop app does (ADR-0011). The work is split into chunks that each
fit in one session, joined by handoffs (`.claude/skills/handoff/`).

## Decision

Set by the owner:

- An APK for the tablet.
- Open the app → pick a book → pick a chapter → a row of checkboxes to choose the commentaries → their text shows.
- An audio player along the bottom.
- A queue: line up other sections to play after the current one.
- Timestamps, and bookmarks of the last place heard, so a section can be played again.
- An updater that sees this PC and fetches audio as it finishes rendering.
- **The player is Media3** (ExoPlayer in a `MediaSessionService`, foreground type `mediaPlayback`), so AndroidX
  and outside libraries may come in (owner, 2026-12-25: "we can bring things in"). Playback goes on with the
  screen off, and the queue is its playlist.
- The tablet's SD card is cleared of the earlier owner's files as part of this work (owner, 2026-12-25).
  Done 2026-12-25: the card was emptied and the standard empty folders put back.
- **The bulk of the app's data goes on the SD card** (owner, 2026-12-25): the audio and `commentaries.db`,
  in the app's own folder there (the removable entry of `getExternalFilesDirs`, no storage permission).
  The small `user.db` stays in internal storage, so taking the card out or swapping it can't lose the
  queue or bookmarks. Android deletes the app's folder on the card when the app is uninstalled; everything
  there can be downloaded again.
- **Internal storage while building, the SD card at the end** (owner, 2026-12-25). The APK is installed on
  internal storage. During development the data also lives there (the database is pushed with adb), so the
  framework works before the card layout is settled. One class picks the data folder, so the final step
  only changes where that class points. Once that change is made, if the card is missing the app says so.

Proposed while planning (the owner can change these):

- **Two parts.** `sync_server/` on the PC: a small, read-only Python web server, standard library only.
  `android_app/` in this repo: the Android project. Both new folders get listed in `README.md`.
- **What the PC serves.** `GET /manifest.json` lists the database and every finished chapter with its size and
  `audio_sha256`. "Finished" is ADR-0011's test, done on the PC with `commentary_app/audio.py`, so the
  fingerprint is not rewritten in Java. `GET /files/...` serves only those files, and nothing outside
  `audio/` and the database.
- **Finding the PC.** It announces itself on the network with `avahi-publish` (already running here).
  The tablet looks for it with Android's `NsdManager`, with a typed-in address as the fallback.
- **The network.** Plain HTTP, home network only, allowed in a network security config. The content is public domain.
  Target API 37, so declare and request `ACCESS_LOCAL_NETWORK`.
  Home network only, over the same router the PC and tablet already share (owner, 2026-12-25): nothing is
  reachable from outside. This PC's `ufw` must let in 8765/tcp and 5353/udp (mDNS) from 192.168.1.0/24.
- **The updater.** Its own downloader, not `DownloadManager`. Write `.part`, check the size and sha256,
  rename. Runs on unmetered Wi-Fi, when the app opens and on a schedule. Files go in the app's own folder on the
  SD card (no storage permission). The database is downloaded too (228 MB), so the APK stays small and
  database updates arrive the same way as audio. A setting chooses which commentaries to fetch.
- **Two databases on the tablet.** `commentaries.db` exactly as served, opened read-only (as ADR-0004).
  `user.db` for the app's own data: queue, last-heard places, bookmarks, settings.
- **Reading.** The same rules as the desktop app: groups from ADR-0008, verse labels from ADR-0004, and the
  sentence being read highlighted from the `.json` (ADR-0011). Tapping a sentence plays from it.
- **Last heard and bookmarks.** Save the place every 5 seconds while playing, and on pause, skip and stop,
  as AntennaPod does. One "last heard" place per commentary and chapter, named bookmarks besides, and a
  "Continue listening" list on the first screen.
- **Build.** Java, AGP 9.3.1 and Gradle 9.5 as in Music_App (already cached on this PC). minSdk 29, target and
  compile 37. Installed and tested on the tablet over adb.

## The chunks, one session each

| # | Chunk | Done when |
|---|---|---|
| 1 | `sync_server/`: manifest, file serving, avahi announcement | `curl` gets the manifest and one chapter; a half-made chapter is left out; `../` paths are refused |
| 2 | `android_app/` builds; book and chapter screens from a database pushed by adb | the APK installs on the tablet and lists the 66 books and their chapters |
| 3 | Reading screen: the checkbox row and the stacked text | Genesis 1 with all commentaries reads the same as on the desktop |
| 4 | Player: Media3 service, bottom bar, seek, time, sentence highlight, tap to play | a `.opus` chapter plays with the screen off; the highlight follows |
| 5 | Updater: find the PC, compare the manifest, download, check, choose commentaries | a chapter rendered after install shows up on the tablet without reinstalling |
| 6 | Queue: add, reorder, remove, plays on by itself, kept after a restart | three sections queued play one after another |
| 7 | Last heard and bookmarks, "Continue listening" | after closing the app, playback starts where it stopped |
| 8 | Finish: light and dark mode (ADR-0007), sync with the app closed, an ADR for what changed | the owner uses it for a day |

Each chunk ends with a commit and a handoff. A decision made inside a chunk gets its own ADR.

## Consequences

- Media3 brings in AndroidX (`android.useAndroidX=true`) and needs downloads the first time it builds.
- Tested 2026-12-25 (chunk 4): ExoPlayer (Media3 1.11.2) plays the `.opus` files on the tablet, through
  Android's own decoder `c2.android.opus.decoder`; no extra decoder library is needed.
- The total size on the card depends on ADR-0010's bitrate, which is still not confirmed: about 48 GB at 32 kbps.
- Anyone on the home Wi-Fi can read what the server serves while it runs: only public domain texts and audio.
