# The tablet app: how other apps do the same jobs, and what Android itself says

Research for [ADR-0012](../ADR/ADR-0012-Tablet_App_Plan.md). Date: 2026-12-25.

## The question

The owner wants an APK for the Galaxy Tab A 8.0 (SM-T290, LineageOS 22.2 = Android 15): pick a book, then
a chapter, tick commentaries in a row of checkboxes, read the text, and listen with a player at the bottom
that has a queue, timestamps and bookmarks of where you last listened. An updater finds this PC on the home
Wi-Fi and pulls audio as the renderer finishes it.

Each part of that is something generic apps already do. For each part: how the nearest copy (an existing
app) does it, then one level deeper, what Android's own documentation says. Then a ruling for this project.

## Facts about the setup (measured 2026-12-25)

- Tablet: 20 GB free inside; a 119 GB microSD card with 82 GB free. The PC is on the same network.
- Audio files: `file` reports "Ogg data, Opus audio, mono, 24000 Hz". The extension is `.opus`.
- `audio/` has about 33 GB of audio so far. ADR-0010 estimates 48 GB in all at 32 kbps, which fits on the card.
- `database/commentaries.db` is 228 MB.
- The SDK here has compileSdk 37, and its `android.jar` already has `ACCESS_LOCAL_NETWORK`.
- `avahi-daemon` is running on the PC and `avahi-publish` is installed. The Python `zeroconf` package is not.

## 1. Playing audio in the background, with a queue

**Nearest (apps):** both open-source audio apps studied use Media3 (androidx).
- AntennaPod: `androidx.media3` exoplayer, session, ui and others. It plays from a `Media3PlaybackService`.
  (Cloned to `Test_Repos/AntennaPod`, read 2026-12-25.)
- Voice (an audiobook player): `androidx.media3`. (Cloned to `Test_Repos/Voice`.)
- Both are **GPLv3**: read for ideas only, no code copied.

**One level deeper (Android):** the Media3 guide says to put the player and the MediaSession in a separate
service so playback goes on when the app is not on screen. The service needs `FOREGROUND_SERVICE` and
`FOREGROUND_SERVICE_MEDIA_PLAYBACK`, with `foregroundServiceType="mediaPlayback"`. Since Android 14 a
foreground service without a declared type throws `MissingForegroundServiceTypeException`.
Grade: **High** (the platform's own documentation).

**Ruling:** Media3, with ExoPlayer in a `MediaSessionService`. Its playlist is the queue, and the lock
screen and notification controls come with it. This is a change from Music_App, which builds without
AndroidX. The plain framework (`MediaPlayer` plus `android.media.session`) would avoid AndroidX, but the
queue, notification and media button handling would all have to be written by hand. The owner should confirm.

## 2. Will Android play these files?

**Nearest:** Media3's format page lists Ogg containing Opus as supported.
**One level deeper:** Android's own format table, Opus row: decoder from Android 5.0, extractor
containers Ogg (.ogg), MPEG-4 (.mp4), Matroska (.mkv). Grade: **High**.

**Ruling:** the files are Ogg Opus, so they should play as they are, without conversion, as the desktop app
does (ADR-0011). The `.opus` extension is not in the table. ExoPlayer detects the format from the file's
contents, but this is **not tested** yet: chunk 4 tries it on the tablet first.

## 3. Saving where you stopped

**Nearest:** AntennaPod checks the position every second and saves it every 5 seconds
(`POSITION_SAVE_INTERVAL_MS = 5000`). It also saves on pause, skip and stop. Voice remembers the position
for each book. AndBible's docs describe bookmarks as labels on verses. Its "speak bookmarks" are mentioned
on its site, but not explained.
**One level deeper:** no Android standard for this exists. It is app data. "There is no original" is the
answer here.

**Ruling:** do the same as AntennaPod. Save every 5 seconds while playing, and on pause, skip, stop and
leaving the chapter. Store one "last heard" place per commentary and chapter, and named bookmarks on top,
in the app's own database. A bookmark is a time in a chapter's audio, and through the `.json` it also
gives the sentence and verse.

## 4. Finding the PC on the home network

**Nearest:** the usual ways are a typed-in address, a UDP broadcast, or mDNS/DNS-SD.
**One level deeper:** Android's `NsdManager` does DNS-SD over mDNS (RFC 6763). Discovery uses bandwidth
until it is stopped. On some builds a `WifiManager.MulticastLock` is needed to receive the packets.
Grade: **High**.

**Ruling:** the PC announces itself with `avahi-publish`, which is already running, so nothing needs
installing. The tablet finds it with `NsdManager`. A typed-in address (192.168.1.8 today) is the fallback.

## 5. Permissions for talking to the PC

- **Unencrypted HTTP:** since Android 9, apps that target 28 or higher can't use plain HTTP unless they
  allow it. A `domain-config` lists single hosts or IP addresses, not a range such as 192.168.1.x.
  Grade: **High** (Android's network security config page).
- **Local network permission:** apps that target Android 17 (API 37) or higher must declare **and request at
  run time** `ACCESS_LOCAL_NETWORK`, which is in the Nearby devices group. Apps that target lower get it
  silently for now, and the docs say this is temporary. Grade: **High** (Android's local network permission page).

**Ruling:** plain HTTP on the home network, allowed in a network security config. The texts and audio are
public domain, so there is nothing secret in transit. The server must be read-only and serve only
`audio/` and the database. Target API 37, declare `ACCESS_LOCAL_NETWORK` and ask for it at first sync. The
tablet runs Android 15, so it won't enforce this yet, but it will be needed on any newer device.

## 6. Downloading many files

**Nearest:** the system `DownloadManager` is the obvious choice.
**One level deeper:** Android's security guidance calls `DownloadManager` "an insecure choice" and suggests an
HTTP client, a scheduler and your own retries. A Stack Overflow report (not cited, only a pointer) says it
leaves an empty folder for an `http://` URL on Android 10 and later.

**Ruling:** the app's own downloader (`HttpURLConnection`). It writes `.part`, checks the size and
`audio_sha256` from the `.json`, then renames. A job runs it on unmetered Wi-Fi. Files go in the app's own
folder on the SD card (`getExternalFilesDirs`), which needs no storage permission.

## 7. Which chapters are "finished"

This project already has a test (ADR-0011): the `.json` is there, the `.opus` has the size it records, and
the text fingerprint matches. The PC runs the test and serves only chapters that pass. The tablet then
only checks the file it receives. That way the fingerprint doesn't have to be rewritten in Java, where
matching Python's `json.dumps` exactly would be easy to get wrong.

## Still open

- ~~Media3 or plain framework~~: Media3, owner 2026-12-25.
- Whether `.opus` plays in ExoPlayer on this tablet: test in chunk 4.
- ADR-0010's bitrate is still not confirmed. It sets the total size on the card.

## Sources

- https://developer.android.com/media/platform/supported-formats
- https://developer.android.com/media/media3/exoplayer/supported-formats
- https://developer.android.com/media/media3/session/background-playback
- https://developer.android.com/guide/components/fg-service-types
- https://developer.android.com/training/articles/security-config
- https://developer.android.com/privacy-and-security/local-network-permission
- https://developer.android.com/develop/connectivity/wifi/use-nsd
- https://developer.android.com/reference/android/net/nsd/NsdManager
- https://developer.android.com/privacy-and-security/risks/unsafe-download-manager
- https://github.com/AntennaPod/AntennaPod (`Media3PlaybackService.java`), GPLv3
- https://github.com/PaulWoitaschek/Voice, GPLv3
- https://andbible.readthedocs.io/en/stable/bookmarks.html, https://andbible.readthedocs.io/en/stable/speak.html
