"""Finding a chapter's audio, made ahead of time by audio_render/ (ADR-0010, ADR-0011).

The renderer is still filling audio/ while the app is used, so audio is looked for each time a
chapter is shown. A chapter has audio only when it counts as finished by the renderer's own test:
its .json is there, the .opus has the size the .json records, and the text hasn't changed since.
Anything else, missing, half made or out of date, is treated as no audio.
"""
import hashlib
import json
from bisect import bisect_right
from pathlib import Path

AUDIO_DIR = Path(__file__).resolve().parent.parent / "audio"


def fingerprint(entries):
    """The same as fingerprint() in audio_render/render_worker.py: keep the two alike.

    entries are (verse_start, verse_end, body) rows, in the order the app shows them.
    """
    return hashlib.sha256(json.dumps([list(entry) for entry in entries]).encode()).hexdigest()


class ChapterAudio:
    def __init__(self, path, sentences):
        self.path = path
        self.sentences = sentences  # each: comment (its place in the chapter), from, to, start, end
        self.starts = [sentence["start"] for sentence in sentences]

    def sentence_at(self, seconds):
        """The sentence being spoken, or the last one during the pause after it."""
        index = bisect_right(self.starts, seconds) - 1
        return index if index >= 0 else None


def find_audio(commentary_code, book_id, book_code, chapter, entries, audio_dir=AUDIO_DIR):
    """The finished audio for one commentary on one chapter, or None. sync_server/ uses it too."""
    sound = Path(audio_dir) / commentary_code / f"{book_id:02}-{book_code}" / f"{book_code}-{chapter:03}.opus"
    try:
        record = json.loads(sound.with_suffix(".json").read_text(encoding="utf-8"))
        if (sound.stat().st_size != record["audio_bytes"]
                or record["text_sha256"] != fingerprint(entries)):
            return None
        return ChapterAudio(sound, record["sentences"])
    except (OSError, ValueError, KeyError, TypeError):
        return None
