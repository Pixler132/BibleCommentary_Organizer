"""Reads a commentary from a CrossWire SWORD module (the "zCom4" kind, King James verse numbers).

A module has three files for each testament: the compressed text (.bzz), where each compressed block
is (.bzs), and where each verse's comment is inside its block (.bzv). The verses have no names in
there, only positions, so the number of verses in every chapter is needed to tell which is which.
"""
import io
import re
import struct
import zipfile
import zlib
from html import unescape
from itertools import groupby
from pathlib import Path

VERSE_COUNTS = Path(__file__).resolve().parent / "kjv_verse_counts.txt"
OLD_TESTAMENT_BOOKS = 39

PARAGRAPH = re.compile(r'<div [^>]*type="x-p"/>|</?title\b[^>]*>|<l\b[^>]*>')
NOTE = re.compile(r"<note\b[^>]*>(.*?)</note>", re.S)
INTRO_END = re.compile(r'<div eID="[^"]*" type="introduction"/>')


def plain_text(markup):
    """Paragraphs on lines of their own, footnotes in square brackets where they belong."""
    markup = NOTE.sub(r" [\1]", markup)
    text = re.sub(r"<[^>]+>", "", PARAGRAPH.sub("\0", markup))
    text = unescape(unescape(text))  # a few characters are encoded twice
    lines = (" ".join(line.split()) for line in text.split("\0"))
    return "\n".join(line for line in lines if line)


def positions(books):
    """What each place in the index stands for: (book, chapter, verse). 0 = an introduction."""
    places = [None, None]  # the module's and the testament's own introductions
    for code, counts in books:
        places.append((code, 0, 0))
        for chapter, verses in enumerate(counts, 1):
            places += [(code, chapter, verse) for verse in range(verses + 1)]
    return places


def read_module(zip_bytes, folder):
    """Yield (book, chapter, first verse, last verse, text); both verses are None for a chapter's introduction."""
    lines = [line.split() for line in VERSE_COUNTS.read_text().splitlines() if not line.startswith("#")]
    books = [(code, [int(n) for n in counts]) for code, *counts in lines]
    module = zipfile.ZipFile(io.BytesIO(zip_bytes))
    for testament, part in (("ot", books[:OLD_TESTAMENT_BOOKS]), ("nt", books[OLD_TESTAMENT_BOOKS:])):
        starts, index, packed = (module.read(f"{folder}/{testament}.{kind}") for kind in ("bzs", "bzv", "bzz"))
        blocks = [zlib.decompress(packed[start:start + size]) if size else b""
                  for start, size, _ in struct.iter_unpack("<III", starts)]
        pointers = list(struct.iter_unpack("<III", index))
        places = positions(part)
        if len(places) != len(pointers):
            raise SystemExit(f"{folder}: the module's verse numbers are not the King James ones.")
        # One comment on several verses is stored as neighbours that point to the same text.
        for (pointer, _), group in groupby(zip(pointers, places), lambda p: (p[0], p[1] and p[1][:2])):
            block, start, size = pointer
            group = [place for _, place in group]
            if not size or group[0] is None:
                continue
            (book, chapter, first), last = group[0], group[-1][2]
            markup = blocks[block][start:start + size].decode("utf-8")
            if chapter == 0:
                # Books hold only their name here. Anything more would need a place in the tables.
                if len(plain_text(markup).split()) > 3:
                    raise SystemExit(f"{folder}: {book} has an introduction that would be lost.")
                continue
            if first == 0:
                yield book, chapter, None, None, plain_text(markup)
                continue
            # The introduction to a book or chapter often runs on into the comment on verse 1. In
            # later verses the same mark is only a tag closed in the wrong place.
            ends = [match.end() for match in INTRO_END.finditer(markup)]
            if ends and first == 1 and plain_text(markup[ends[-1]:]):
                yield book, chapter, None, None, plain_text(markup[:ends[-1]])
                markup = markup[ends[-1]:]
            yield book, chapter, first, last, plain_text(markup)
