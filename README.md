# BibleCommentary_Organizer

Gathers public domain English Bible commentaries and shows them side by side, chapter by chapter.

## Run it

In VS Code, open `main.py` and press Run, or press F5. From a terminal: `.venv/bin/python main.py`

First time on a new machine:

```
python3 -m venv .venv
.venv/bin/pip install -r requirements.txt
.venv/bin/python database/unpack_database.py
```

The last line unpacks the database that comes with the project. To build it from the original sources
instead, run `database/build_database.py`, which downloads them (about 175 MB).

## Make the audio

Needs an NVIDIA card. Set up once (about 4 GB of downloads), then start it:

```
bash audio_render/setup.sh
python3 audio_render/window.py
```

A window shows where it is. Stop it whenever you like: the same command carries on after the last finished chapter.
The audio and `render.log` go in `audio/`. The app plays each chapter as soon as it is finished:
tick a commentary, then use the player under the text.

## Send audio to the tablet

```
python3 sync_server/server.py
```

Serves the database and every finished chapter on port 8765, on the home network only, and announces
itself so the tablet app finds this PC. The firewall must let the home network in (see ADR-0012).

## The tablet app

```
cd android_app && ./gradlew installDebug
adb push database/commentaries.db /sdcard/Android/data/com.pixler132.commentary/files/
```

Run the push from the project root. While the app is being built its data sits on internal storage; it moves to
the SD card at the end (ADR-0012).

## Where things are

| Path | What it holds |
|---|---|
| `main.py` | **start here**: runs the app |
| `commentary_app/` | the app's code: `window.py` (the screen and the player), `audio.py` (finding a chapter's audio), `theme.py` (light and dark colours), `database.py` (opening the data) |
| `database/` | table definitions, example queries, the build script, the packed database and the script that unpacks it |
| `audio_render/` | makes the audio: `window.py` (start here), `render_worker.py` (the rendering), `speech_text.py` (what is read aloud), `setup.sh` |
| `sync_server/` | `server.py`: serves the database and finished audio to the tablet app over the home Wi-Fi (ADR-0012) |
| `android_app/` | the tablet app (ADR-0012): a Gradle project, Java; `DataPlace.java` decides where its data lives |
| `android_app/icon/` | the launcher icon: `book_icon.py` renders it with the owner's Visual_Project engine, `make_mipmaps.sh` writes the mipmap PNGs |
| `audio/` | the audio, its log and the voice model; not in git |
| `reference/` | the list of commentaries, and the original files |
| `ADR/` | what was decided, and why |
| `Notes/` | the research behind the decisions |
| `Log/` | Claude's working log: what was done each session, and why |
