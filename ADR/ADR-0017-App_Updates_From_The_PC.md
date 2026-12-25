# ADR-0017: The tablet app updates itself from the PC

**Status:** Accepted, 2026-12-25 (owner). Adds to [ADR-0014](ADR-0014-Tablet_Updater.md).

## Context

New features reach the tablet only when Claude installs a build over adb. The owner wants it to feel like any
other app's update: "app connects to server, server says update available, it updates app. That's it."

## Decision

Set by the owner, 2026-12-25:

- **A yellow "!" says an update is ready,** and Update installs it, with the chapters, in the same run.

Claude's, while building:

- **Publishing is a deliberate step.** `python3 sync_server/publish_app.py` copies the built debug APK and its
  version into `sync_server/app/` (not in git). The server's manifest names that build (`app`: path,
  version_code, version_name, size, sha256) and serves it like any other file. A build that was not
  published is never offered, so work in progress doesn't reach the tablet.
- **Every build has a higher versionCode:** minutes since 2026-12-01 UTC, set in `build.gradle.kts`.
- **The quiet check.** When the first screen opens (at most every 15 minutes), the app asks the PC for the
  manifest and compares it with what it knows, without hashing or downloading. A newer app, a new database
  or chapters the card lacks show the "!" on the first screen's Updates and on the player bar.
- **Install.** After the chapters, the APK goes to the app's cache as a unit (`.part`, size and sha256,
  3 tries) and is installed with PackageInstaller. The first time, Android asks once to allow "Install
  unknown apps" for Commentaries; the app opens that setting. With `USER_ACTION_NOT_REQUIRED` and
  `UPDATE_PACKAGES_WITHOUT_USER_ACTION`, Android 12+ installs updates of an app that installed itself
  without asking. The app closes during the install; it is opened again by hand.
- **Signing:** builds are signed with this PC's debug key; an update must carry the same key.

## Consequences

- Tested 2026-12-25: build 35950 installed by adb; build 35951 published; the "!" showed; the owner allowed
  installing; Update installed 35951 with no further question, and the app is now its own installer of
  record, so later updates should install without asking too.
- If this PC's debug keystore is lost, the tablet can't take updates until the app is reinstalled by hand.
- The quiet check can count more chapters than Update then fetches (22 offered, 10 fetched once); a file
  not yet in the card's index counts as new. Update itself decides by sha256.

## Changed, 2026-12-25 (owner)

- The quiet check runs once, when the app is opened (the front page is created), not on every screen
  and not on a timer. Tapping the yellow "!" starts Update at once, without the Updates page.
