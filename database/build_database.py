"""Build database/commentaries.db from the files in reference/.

    python database/build_database.py

A source file that is missing is downloaded first. Each file must match its recorded SHA-256:
the search for copyrighted additions (Notes/2026-12-18_public_domain_check.md) covers those exact
files only. If a source changes, repeat that check before updating the number here.
"""
import hashlib
import json
import os
import re
import shutil
import sqlite3
import urllib.request
from pathlib import Path

from sword import read_module

HERE = Path(__file__).resolve().parent
REFERENCE = HERE.parent / "reference"
URL = "https://bible.helloao.org/api/c/{}/complete.json"

# code, title, author, style, SHA-256
SOURCES = [
    ("john-gill", "John Gill, Exposition of the Bible", "John Gill", "verse",
     "53adfaa6120408a6563cbdb033581eacc11d390a2950937c98f087c41cd984e2"),
    ("adam-clarke", "Adam Clarke, Commentary and Critical Notes", "Adam Clarke", "verse",
     "aacfc1c7472bca261c55a6f8483aa304df872cde247b103575c659a4a9e51fad"),
    ("jamieson-fausset-brown", "Jamieson, Fausset & Brown", "Robert Jamieson, A. R. Fausset, David Brown", "verse",
     "fe1a2a181d55ece54f1cbd7f6cd9aa956fa06eab96e86c3269b18dd63dcb66dc"),
    ("barnes", "Albert Barnes, Notes on the New Testament", "Albert Barnes", "verse",
     "4bd99bd71aa74c79427f7ea409182800cc1b665549f68147d95852ada6eb8af5"),
    ("pnt", "The People's New Testament", "B. W. Johnson", "verse",
     "31c2fe50e8e52db5e01744b1fe961e54b1266dda54a59e9a7e9423feb4eedf51"),
    ("calvincommentaries", "John Calvin, Commentaries", "John Calvin", "section",
     "0f9ab5677f2b4a4fdb9b5c8166502a782653e9a403891fbfc87fa6bd9e2954fb"),
    ("keil-delitzsch", "Keil & Delitzsch, Commentary on the Old Testament", "C. F. Keil, Franz Delitzsch", "section",
     "0b428182e9063e4c91f3793d34560e8696ccb3fad1a0c00996ac3be1d1533d22"),
]

# The same, for CrossWire modules, plus the module's file and the folder inside it.
SWORD_URL = "https://www.crosswire.org/ftpmirror/pub/sword/packages/rawzip/{}"
SWORD_SOURCES = [
    ("matthew-henry", "Matthew Henry, Complete Commentary", "Matthew Henry", "section",
     "6bcb936873ca144e317805e5c1677940fd86e2403f7c14517752e44f25c8882b",
     "MHC.zip", "modules/comments/zcom4/mhc"),
]

# code, name, number of chapters, in order; the first 39 are the Old Testament
BOOKS = [line.split("|") for line in """GEN|Genesis|50
EXO|Exodus|40
LEV|Leviticus|27
NUM|Numbers|36
DEU|Deuteronomy|34
JOS|Joshua|24
JDG|Judges|21
RUT|Ruth|4
1SA|1 Samuel|31
2SA|2 Samuel|24
1KI|1 Kings|22
2KI|2 Kings|25
1CH|1 Chronicles|29
2CH|2 Chronicles|36
EZR|Ezra|10
NEH|Nehemiah|13
EST|Esther|10
JOB|Job|42
PSA|Psalms|150
PRO|Proverbs|31
ECC|Ecclesiastes|12
SNG|Song of Solomon|8
ISA|Isaiah|66
JER|Jeremiah|52
LAM|Lamentations|5
EZK|Ezekiel|48
DAN|Daniel|12
HOS|Hosea|14
JOL|Joel|3
AMO|Amos|9
OBA|Obadiah|1
JON|Jonah|4
MIC|Micah|7
NAM|Nahum|3
HAB|Habakkuk|3
ZEP|Zephaniah|3
HAG|Haggai|2
ZEC|Zechariah|14
MAL|Malachi|4
MAT|Matthew|28
MRK|Mark|16
LUK|Luke|24
JHN|John|21
ACT|Acts|28
ROM|Romans|16
1CO|1 Corinthians|16
2CO|2 Corinthians|13
GAL|Galatians|6
EPH|Ephesians|6
PHP|Philippians|4
COL|Colossians|4
1TH|1 Thessalonians|5
2TH|2 Thessalonians|3
1TI|1 Timothy|6
2TI|2 Timothy|4
TIT|Titus|3
PHM|Philemon|1
HEB|Hebrews|13
JAS|James|5
1PE|1 Peter|5
2PE|2 Peter|3
1JN|1 John|5
2JN|2 John|1
3JN|3 John|1
JUD|Jude|1
REV|Revelation|22""".splitlines()]

# A modern editor added notes to this copy of Gill, usually signed "Ed.)" or "Editor". Where such a
# note starts is not marked, so the whole comment is left out.
GILL_MODERN = re.compile(
    r"\bEditor\b|\bEd\.?\s?\)|Scofield|\bICR\b|TE[FV] Publishing|Baker Book House|"
    r"\bNASA\b|Whitcomb|Witcomb|Henry Morris")

# Website branding pasted into three comments of the Calvin files.
CCEL_LINES = {"CHRISTIAN CLASSICS ETHEREAL LIBRARY", "GRAND RAPIDS, MI", "http://www.ccel.org"}

# End-of-volume marks in the Matthew Henry file, with the next volume's heading after some of them.
HENRY_MARKS = re.compile(r"\s*<<<+(\n(Unabridged|PREFACE))?$|^<\n")
# The module files these comments under verse 2, but their text begins with verse 1.
HENRY_FROM_VERSE_1 = {("JOS", 18), ("1SA", 25), ("2SA", 22)}


def plain_text(node):
    if isinstance(node, str):
        return node
    if isinstance(node, list):
        return "\n".join(filter(None, map(plain_text, node)))
    if isinstance(node, dict):
        return plain_text(node.get("content", node.get("text", "")))
    return ""


def load(code, file_name, url, sha256):
    path = REFERENCE / code / file_name
    if not path.exists():
        print(f"downloading {code}")
        path.parent.mkdir(parents=True, exist_ok=True)
        part = path.with_suffix(".part")
        with urllib.request.urlopen(url, timeout=300) as reply, open(part, "wb") as out:
            shutil.copyfileobj(reply, out)
        part.replace(path)
    data = path.read_bytes()
    if hashlib.sha256(data).hexdigest() != sha256:
        raise SystemExit(f"{path} is not the file that was checked. Nothing was built.")
    return data


def add_title(db, code, title, author, style, url):
    return db.execute(
        "INSERT INTO commentary (code, title, author, style, license, source_url) VALUES (?,?,?,?,?,?)",
        (code, title, author, style, "Public domain", url)).lastrowid


def add_sword_commentary(db, chapters, source):
    code, title, author, style, sha256, file_name, folder = source
    url = SWORD_URL.format(file_name)
    data = load(code, file_name, url, sha256)
    commentary = add_title(db, code, title, author, style, url)
    rows = [(commentary, chapters[book, chapter],
             1 if first == 2 and (book, chapter) in HENRY_FROM_VERSE_1 else first, last, HENRY_MARKS.sub("", body))
            for book, chapter, first, last, body in read_module(data, folder) if body]
    db.executemany(
        "INSERT INTO entry (commentary_id, chapter_id, verse_start, verse_end, body) VALUES (?,?,?,?,?)", rows)
    print(f"{code}: {len(rows)} comments")


def add_commentary(db, chapters, source):
    code, title, author, style, sha256 = source
    url = URL.format(code)
    data = json.loads(load(code, "complete.json", url, sha256))
    commentary = add_title(db, code, title, author, style, url)
    added = 0
    left_out, book_intros = [], 0
    for book in data["books"]:
        book_intros += bool(plain_text(book.get("introduction")).strip())
        for wrapper in book["chapters"]:
            chapter = wrapper["chapter"]
            place = (book["id"], chapter["number"])
            comments = [(None, chapter.get("introduction"))]
            for item in chapter["content"]:
                if item["type"] != "verse":
                    raise SystemExit(f"{code} {place}: unexpected {item['type']!r}")
                comments.append((item["number"], item["content"]))
            for verse, content in comments:
                body = plain_text(content).strip()
                if code == "calvincommentaries":
                    body = "\n".join(l for l in body.split("\n") if l.strip() not in CCEL_LINES)
                if not body:
                    continue
                if code == "john-gill" and GILL_MODERN.search(body):
                    left_out.append(f"{place[0]} {place[1]}:{verse}")
                    continue
                # An unknown book or chapter raises KeyError and stops the build.
                db.execute("INSERT INTO entry (commentary_id, chapter_id, verse_start, body) VALUES (?,?,?,?)",
                           (commentary, chapters[place], verse, body))
                added += 1
    print(f"{code}: {added} comments, {book_intros} book introductions not stored")
    if left_out:
        print(f"  left out, modern notes ({len(left_out)}): {', '.join(left_out)}")


def main():
    target, building = HERE / "commentaries.db", HERE / "building.db"
    building.unlink(missing_ok=True)
    db = sqlite3.connect(building)
    db.executescript((HERE / "schema.sql").read_text())
    db.execute("PRAGMA foreign_keys = ON")
    chapters = {}
    for book_id, (code, name, count) in enumerate(BOOKS, 1):
        db.execute("INSERT INTO book VALUES (?,?,?,?)", (book_id, code, name, "OT" if book_id <= 39 else "NT"))
        for number in range(1, int(count) + 1):
            chapters[code, number] = db.execute(
                "INSERT INTO chapter (book_id, number) VALUES (?,?)", (book_id, number)).lastrowid
    for source in SOURCES:
        add_commentary(db, chapters, source)
    for source in SWORD_SOURCES:
        add_sword_commentary(db, chapters, source)
    db.commit()
    if db.execute("PRAGMA foreign_key_check").fetchall() or db.execute("PRAGMA integrity_check").fetchone() != ("ok",):
        raise SystemExit("The new database failed its check; the old one was kept.")
    db.close()
    os.replace(building, target)
    print(f"built {target}, {target.stat().st_size / 1e6:.0f} MB")


if __name__ == "__main__":
    main()
