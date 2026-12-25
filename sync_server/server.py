"""Serves the database and the finished audio to the tablet app over the home Wi-Fi (ADR-0012, chunk 1).

Read only, Python standard library only. Run it from the project root:

    python3 sync_server/server.py            # port 8765, announced on the network with avahi

GET /manifest.json   the database and every finished chapter, with sizes and sha256
GET /files/<path>    one file named in the manifest, and nothing else; Range is supported for resuming

The manifest also names the app's newest published build (sync_server/app/, put there by publish_app.py;
ADR-0017), so the tablet can update itself the same way.

The renderer keeps writing to audio/ while this runs, so a chapter is listed only when it passes the
app's own finished test (commentary_app/audio.py, ADR-0011). A half-made chapter is left out.
"""
import argparse
import hashlib
import json
import re
import shutil
import subprocess
import sys
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import unquote, urlsplit

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))

from commentary_app.audio import AUDIO_DIR, find_audio  # noqa: E402
from commentary_app.database import DEFAULT_DB, open_database  # noqa: E402

SERVICE_TYPE = "_commentary._tcp"  # what the tablet's NsdManager looks for
APP_DIR = Path(__file__).resolve().parent / "app"   # commentary.apk and app.json, from publish_app.py
CHUNK = 1 << 20


def file_sha256(path):
    digest = hashlib.sha256()
    with open(path, "rb") as source:
        for block in iter(lambda: source.read(CHUNK), b""):
            digest.update(block)
    return digest.hexdigest()


class Manifest:
    """Builds the manifest. A chapter's check is kept until its files or the database change."""

    def __init__(self, db_path, audio_dir):
        self.db_path, self.audio_dir = Path(db_path), Path(audio_dir)
        self.lock = threading.Lock()
        self.db_hash = None     # (size, mtime_ns, sha256)
        self.app_hash = None    # (size, mtime_ns, sha256) of the published APK
        self.chapters = {}      # .json path -> ((json stamp, opus size, db stamp), entry or None)
        self.files = {}         # served path -> file on disk, from the last manifest

    def build(self):
        with self.lock:
            db_stat = self.db_path.stat()
            db_stamp = (db_stat.st_size, db_stat.st_mtime_ns)
            if self.db_hash is None or self.db_hash[:2] != db_stamp:
                self.db_hash = (*db_stamp, file_sha256(self.db_path))
            files = {"database/commentaries.db": self.db_path}
            chapters = []
            db = open_database(self.db_path)
            try:
                for row in self.list_chapters(db):
                    entry = self.check_chapter(db, db_stamp, *row)
                    if entry:
                        chapters.append(entry)
                        for kind in ("audio", "sentences"):
                            files[entry[kind]["path"]] = self.audio_dir.parent / entry[kind]["path"]
            finally:
                db.close()
            result = {"version": 1,
                      "database": {"path": "database/commentaries.db", "size": db_stat.st_size,
                                   "sha256": self.db_hash[2]},
                      "chapters": chapters}
            app = self.app_entry()
            if app:
                result["app"] = app
                files[app["path"]] = APP_DIR / "commentary.apk"
            self.files = files
            return result

    def app_entry(self):
        """The published APK, or None when nothing has been published."""
        apk, info = APP_DIR / "commentary.apk", APP_DIR / "app.json"
        try:
            meta = json.loads(info.read_text())
            stat = apk.stat()
        except (OSError, ValueError):
            return None
        stamp = (stat.st_size, stat.st_mtime_ns)
        if self.app_hash is None or self.app_hash[:2] != stamp:
            self.app_hash = (*stamp, file_sha256(apk))
        return {"path": "app/commentary.apk", "version_code": meta["version_code"],
                "version_name": meta["version_name"], "size": stat.st_size, "sha256": self.app_hash[2]}

    @staticmethod
    def list_chapters(db):
        return db.execute(
            """SELECT DISTINCT c.id, c.code, b.id, b.code, ch.id, ch.number
               FROM entry e JOIN commentary c ON c.id = e.commentary_id
               JOIN chapter ch ON ch.id = e.chapter_id JOIN book b ON b.id = ch.book_id
               ORDER BY c.code, b.id, ch.number""").fetchall()

    def check_chapter(self, db, db_stamp, commentary_id, code, book_id, book_code, chapter_id, number):
        sound = self.audio_dir / code / f"{book_id:02}-{book_code}" / f"{book_code}-{number:03}.opus"
        record_path = sound.with_suffix(".json")
        try:
            record_stat, sound_size = record_path.stat(), sound.stat().st_size
        except OSError:
            return None
        stamp = ((record_stat.st_size, record_stat.st_mtime_ns), sound_size, db_stamp)
        cached = self.chapters.get(record_path)
        if cached and cached[0] == stamp:
            return cached[1]
        entry = self.read_chapter(db, commentary_id, code, book_id, book_code, chapter_id, number, sound)
        self.chapters[record_path] = (stamp, entry)
        return entry

    def read_chapter(self, db, commentary_id, code, book_id, book_code, chapter_id, number, sound):
        # The same rows, in the same order, as the app shows (commentary_app/window.py).
        entries = db.execute("""SELECT verse_start, verse_end, body FROM entry
                                WHERE chapter_id = ? AND commentary_id = ? ORDER BY verse_start, id""",
                             (chapter_id, commentary_id)).fetchall()
        if find_audio(code, book_id, book_code, number, entries, self.audio_dir) is None:
            return None
        try:
            record_bytes = sound.with_suffix(".json").read_bytes()
            record = json.loads(record_bytes)
            if sound.stat().st_size != record["audio_bytes"]:  # changed since the test above
                return None
            relative = sound.relative_to(self.audio_dir.parent).as_posix()
            return {"commentary": code, "book": book_code, "book_id": book_id, "chapter": number,
                    "seconds": record.get("seconds"),
                    "audio": {"path": relative, "size": record["audio_bytes"],
                              "sha256": record["audio_sha256"]},
                    "sentences": {"path": relative[:-len(".opus")] + ".json", "size": len(record_bytes),
                                  "sha256": hashlib.sha256(record_bytes).hexdigest()}}
        except (OSError, ValueError, KeyError, TypeError):
            return None


def make_handler(manifest):
    class Handler(BaseHTTPRequestHandler):
        server_version = "CommentarySync/1"

        def do_GET(self):
            self.answer(send_body=True)

        def do_HEAD(self):
            self.answer(send_body=False)

        def answer(self, send_body):
            path = unquote(urlsplit(self.path).path)
            if path == "/manifest.json":
                body = json.dumps(manifest.build(), separators=(",", ":")).encode()
                self.send_response(200)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(body)))
                self.send_header("Cache-Control", "no-store")
                self.end_headers()
                if send_body:
                    self.wfile.write(body)
            elif path.startswith("/files/"):
                self.send_file(path[len("/files/"):], send_body)
            else:
                self.send_error(404)

        def send_file(self, name, send_body):
            # Only a path named in the manifest is served, so ../ and anything outside it can't be.
            if ".." in name.split("/") or "\\" in name or "\0" in name:
                self.send_error(400, "Bad path")
                return
            if not manifest.files:
                manifest.build()
            on_disk = manifest.files.get(name)
            if on_disk is None:
                self.send_error(404)
                return
            try:
                source = open(on_disk, "rb")
            except OSError:
                self.send_error(404)
                return
            with source:
                size = Path(on_disk).stat().st_size
                start, end = 0, size - 1
                ranged = re.fullmatch(r"bytes=(\d+)-(\d*)", self.headers.get("Range", ""))
                if ranged:
                    start = int(ranged[1])
                    end = min(int(ranged[2]), size - 1) if ranged[2] else size - 1
                    if start >= size or start > end:
                        self.send_response(416)
                        self.send_header("Content-Range", f"bytes */{size}")
                        self.end_headers()
                        return
                self.send_response(206 if ranged else 200)
                self.send_header("Content-Type", "application/octet-stream")
                self.send_header("Content-Length", str(end - start + 1))
                self.send_header("Accept-Ranges", "bytes")
                if ranged:
                    self.send_header("Content-Range", f"bytes {start}-{end}/{size}")
                self.end_headers()
                if send_body:
                    source.seek(start)
                    left = end - start + 1
                    while left:
                        block = source.read(min(CHUNK, left))
                        if not block:
                            break
                        self.wfile.write(block)
                        left -= len(block)

    return Handler


def announce(port):
    """Announce on the network so the tablet finds the PC even when DHCP changes its address."""
    if shutil.which("avahi-publish") is None:
        print("avahi-publish not found: the tablet will need the address typed in")
        return None
    # The TXT record must not be empty: Android 15's NsdService fails on it ("Key cannot be empty") and
    # stops the whole discovery (seen 2026-12-25). One key=value entry avoids that.
    return subprocess.Popen(["avahi-publish", "-s", "Bible commentary audio", SERVICE_TYPE, str(port),
                             "path=/manifest.json"])


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--port", type=int, default=8765)
    parser.add_argument("--bind", default="0.0.0.0")
    parser.add_argument("--database", default=DEFAULT_DB)
    parser.add_argument("--audio", default=AUDIO_DIR)
    parser.add_argument("--no-announce", action="store_true")
    args = parser.parse_args()

    manifest = Manifest(args.database, args.audio)
    server = ThreadingHTTPServer((args.bind, args.port), make_handler(manifest))
    publisher = None if args.no_announce else announce(args.port)
    print(f"Serving on port {args.port}. Stop with Ctrl+C.")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()
        if publisher:
            publisher.terminate()


if __name__ == "__main__":
    main()
