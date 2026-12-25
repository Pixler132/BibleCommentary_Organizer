"""Publish the tablet app's newest build, so the tablet offers it as an update (ADR-0017).

Run from the project root after building and testing (cd android_app && ./gradlew assembleDebug):

    python3 sync_server/publish_app.py

Copies the debug APK and its version to sync_server/app/ (kept out of git), where the sync server finds it.
The APK is written under a temporary name and renamed, so the server never serves half of it.
"""
import json
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BUILD = ROOT / "android_app/app/build/outputs/apk/debug"
APP_DIR = Path(__file__).resolve().parent / "app"


def main():
    meta = json.loads((BUILD / "output-metadata.json").read_text())
    element = meta["elements"][0]
    apk = BUILD / element["outputFile"]
    APP_DIR.mkdir(exist_ok=True)
    temporary = APP_DIR / "commentary.apk.tmp"
    shutil.copyfile(apk, temporary)
    temporary.replace(APP_DIR / "commentary.apk")
    (APP_DIR / "app.json").write_text(json.dumps(
        {"version_code": element["versionCode"], "version_name": element["versionName"]}, indent=2) + "\n")
    print(f"Published version {element['versionName']} ({element['versionCode']}), {apk.stat().st_size} bytes")


if __name__ == "__main__":
    sys.exit(main())
