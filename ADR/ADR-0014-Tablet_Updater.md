# ADR-0014: How the tablet's updater checks and replaces files

**Status:** Accepted in part, 2026-12-25. The owner set how Update works (below); the rest is Claude's, from
chunk 5, and the owner can change it. Adds to and changes [ADR-0012](ADR-0012-Tablet_App_Plan.md).

## Context

ADR-0012 says what the updater does: find the PC, compare the manifest, download to `.part`, check the size
and sha256, rename, and let a setting choose the commentaries. Building it raised questions the plan leaves
open: how to compare about 10,000 files on the card with the manifest without hashing 35 GB on every run,
what to do with a new `commentaries.db` while the app has the old one open, and in what order a chapter's
two files arrive. The bulk of the data was first copied to the card with adb (Log, 2026-12-25), so the
updater must also accept files it did not download itself.

## Decision

Set by the owner, 2026-12-25:

- **Update is one button.** When the PC can be reached, pressing Update fetches what is missing, one chapter
  at a time. It does not run by itself when the app opens (this changes ADR-0012's "when the app opens and on
  a schedule"; chunk 8 can bring back a schedule if the owner wants one).
- **A chapter is all or nothing, as the renderer makes them on the PC.** If a download is interrupted or a
  checksum doesn't match, what there is of that chapter is deleted and the chapter is fetched again from
  the start, until the sha256 matches (3 tries in one run, then Update stops and says so). There is no
  resuming half a file: a bad transfer can never be left in place.

Claude's, while building:

- **The card is compared by sha256, with an index so each file is hashed once.** A file counts as present
  when its size matches and its sha256 matches the manifest's. The sha256 is kept in `card_files.tsv` in
  internal storage (path, size, modification time, sha256), and is trusted only while the size and time
  are the ones recorded. On the first run every file copied by adb is hashed, which also checks that copy.
- **A chapter's `.opus` is downloaded before its `.json`.** The app counts a chapter as finished only when
  the `.json` matches the `.opus` and the database (ADR-0011's test, as in chunk 4), so a chapter appears
  only once both are in, and a stale `.json` hides a new `.opus` rather than pointing into it wrongly.
- **A new database waits beside the open one.** It is saved as `commentaries.db.new` and takes the place of
  `commentaries.db` the next time the app starts (`Library.open`), so the open database is never replaced
  under the screens that use it. With no database on the card, it is saved as `commentaries.db` at once.
- **Finding the PC: every address is tried for real.** NsdManager's addresses for `_commentary._tcp`, then
  the typed address; the first that answers `GET /manifest.json` is used. Avahi also announces the PC's
  docker addresses (172.17-19.x), which the tablet can't reach. The server announces a TXT entry
  (`path=/manifest.json`): with an empty TXT record, Android 15's NsdService fails ("Key cannot be empty")
  and ends the whole discovery (seen on the tablet, 2026-12-25).
- **The database is a unit too,** fetched first. It runs on a background thread with a partial wake lock.
- **Cleartext for the whole app.** The server's address is an IP address from mDNS or typed in, which a
  network security config can't list as a domain, so `base-config` allows cleartext. The app talks to
  nothing but the PC.
- **Settings in SharedPreferences for now:** the typed address and the commentaries to download (none
  saved = all, so a commentary added later comes too). ADR-0012 puts settings in `user.db`; they move there
  when user.db arrives (chunk 6).
- **Unticking a commentary stops new downloads for it.** Nothing is deleted from the card.

## Consequences

- The first run after the adb copy hashes about 35 GB on the tablet before it downloads anything.
- A chapter fetched again while it is playing: its files are deleted under the player. Not tested.
- LineageOS can block an app's network ("Restricted networking mode"); the app then can't reach the PC
  and says the PC was not found. The owner allows it in the app's settings.
- Chapters the manifest no longer lists stay on the card; nothing cleans them up yet.
- `ACCESS_LOCAL_NETWORK` is asked for only on API 37 and later; the tablet (Android 15) can't test that path.

## Changed, 2026-12-25 (owner)

- No choice of commentaries: every commentary downloads with Update. No typed PC address on the Updates
  page; the app finds the PC by mDNS, then tries the last address that answered.
