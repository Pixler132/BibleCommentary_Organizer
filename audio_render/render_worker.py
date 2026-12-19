"""Render commentaries to audio, one file per chapter. Started by audio_render/window.py.

Finished files are the only record of progress, so there is no separate record that could disagree
with them. A chapter counts as done when its .json is there, and the .json is written last:
    1. the sound goes to CHAPTER.opus.part and is forced to disk
    2. it is read back in full to check it
    3. it is renamed to CHAPTER.opus, and only then is CHAPTER.json written the same way
Power lost at any point costs at most the chapter being made. Why: Notes/2026-12-18_render_failsafe.md

It prints one JSON message per line for the window, and takes "stop" or "stop after chapter" on its
input. If the window goes away, the input closes and the worker stops.
"""
import argparse
import fcntl
import hashlib
import itertools
import json
import os
import shutil
import sqlite3
import subprocess
import sys
import threading
import time
from collections import deque
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np

from speech_text import VERSION, sentences

ROOT = Path(__file__).resolve().parent.parent
DATABASE = ROOT / "database" / "commentaries.db"
AUDIO = ROOT / "audio"
MODEL = AUDIO / "models" / "kokoro-v1.0.onnx"
VOICES = AUDIO / "models" / "voices-v1.0.bin"

VOICE = "am_michael"
BITRATE = 32000           # 32 kbps Opus. Quality can't be added back later, so settle this first.
FIRST = "matthew-henry"   # then the rest by title, as the app lists them
RATE = 24000
AT_ONCE = 2               # sentences on the card at the same time; 3 gained almost nothing more
PAUSE = {"sentence": 0.25, "paragraph": 0.6, "comment": 1.0}  # seconds of silence after each
KEEP_FREE = 5 * 10**9     # stop before the disk is full
FAILURES_IN_A_ROW = 3     # then something is wrong with the machine, not with one chapter


class Stopped(Exception):
    """The owner asked to stop."""


class CannotContinue(Exception):
    """A problem that the next chapter would have too."""


def tell(kind, **details):
    print(json.dumps({"kind": kind, **details}), flush=True)


def sync_folder(folder):
    """A new or renamed file is only sure to survive a power cut once its folder is on disk too."""
    handle = os.open(folder, os.O_RDONLY)
    try:
        os.fsync(handle)
    finally:
        os.close(handle)


def sync_file(path):
    with open(path, "rb+") as file:
        os.fsync(file.fileno())


def put_in_place(partial, target):
    sync_file(partial)
    os.replace(partial, target)
    sync_folder(target.parent)


class Log:
    """audio/render.log: one line per event, forced to disk at once."""

    def __init__(self, path):
        self.file = open(path, "a", encoding="utf-8")

    def __call__(self, message):
        line = f"{time.strftime('%Y-%m-%d %H:%M:%S')}  {message}"
        self.file.write(line + "\n")
        self.file.flush()
        os.fsync(self.file.fileno())
        tell("log", line=line)


class Orders:
    """What the window asks for, read on a separate thread."""

    def __init__(self):
        self.now = self.after_chapter = False
        threading.Thread(target=self.listen, daemon=True).start()

    def listen(self):
        for line in sys.stdin:
            if line.strip() == "stop after chapter":
                self.after_chapter = True
            elif line.strip() == "stop":
                break
        self.now = True

    def check(self):
        if self.now:
            raise Stopped


def list_chapters(db, only_commentary=None, only_book=None):
    """Every chapter to make, in order, with the length of its text (to judge the time left)."""
    rows = db.execute(
        """SELECT c.id, c.code, c.title, ch.id, b.id, b.code, b.name, ch.number, sum(length(e.body))
           FROM entry e JOIN commentary c ON c.id = e.commentary_id
           JOIN chapter ch ON ch.id = e.chapter_id JOIN book b ON b.id = ch.book_id
           GROUP BY c.id, ch.id ORDER BY c.code <> ?, c.title, b.id, ch.number""", (FIRST,))
    names = ("commentary_id", "commentary", "title", "chapter_id", "book_id", "book", "book_name",
             "chapter", "size")
    chapters = [dict(zip(names, row)) for row in rows]
    return [c for c in chapters if only_commentary in (None, c["commentary"]) and only_book in (None, c["book"])]


def read_comments(db, chapter):
    """In the order the app shows them."""
    return db.execute("""SELECT id, verse_start, verse_end, body FROM entry
                         WHERE chapter_id = ? AND commentary_id = ? ORDER BY verse_start, id""",
                      (chapter["chapter_id"], chapter["commentary_id"])).fetchall()


def fingerprint(comments):
    """Changes when the text does, but not when a rebuilt database only numbers its rows differently."""
    return hashlib.sha256(json.dumps([c[1:] for c in comments]).encode()).hexdigest()


def target_for(out, chapter):
    """audio/matthew-henry/08-RUT/RUT-002.opus"""
    folder = out / chapter["commentary"] / f"{chapter['book_id']:02}-{chapter['book']}"
    return folder / f"{chapter['book']}-{chapter['chapter']:03}.opus"


def is_done(db, target, chapter):
    try:
        record = json.loads(target.with_suffix(".json").read_text(encoding="utf-8"))
        return (target.stat().st_size == record["audio_bytes"]
                and record["text_sha256"] == fingerprint(read_comments(db, chapter)))
    except (OSError, ValueError, KeyError, TypeError):
        return False


class Voice:
    def __init__(self, use_processor):
        import onnxruntime
        from kokoro_onnx import Kokoro
        options = onnxruntime.SessionOptions()
        options.log_severity_level = 3
        onnxruntime.set_default_logger_severity(3)
        after_run = None
        if use_processor:
            providers = ["CPUExecutionProvider"]
        else:
            onnxruntime.preload_dlls()
            providers = [("CUDAExecutionProvider", {"cudnn_conv_algo_search": "DEFAULT",
                                                    "arena_extend_strategy": "kSameAsRequested"}),
                         "CPUExecutionProvider"]
            # Give card memory back after each sentence. Without this it grew to 5.6 of 6 GB in minutes.
            after_run = onnxruntime.RunOptions()
            after_run.add_run_config_entry("memory.enable_memory_arena_shrinkage", "gpu:0")
        session = onnxruntime.InferenceSession(str(MODEL), options, providers=providers)
        self.used = session.get_providers()[0].replace("ExecutionProvider", "")
        if not use_processor and self.used != "CUDA":
            raise CannotContinue("The graphics card could not be used. Nothing was rendered, because the "
                                 "processor is far slower. Run: bash audio_render/setup.sh")
        run_session = session.run
        session.run = lambda outputs, inputs: run_session(outputs, inputs, after_run)
        self.engine = Kokoro.from_session(session, str(VOICES))
        # Read once, here: the voice file can't be read from two threads at the same time.
        self.style = np.array(self.engine.get_voice_style(VOICE))

    def sounds(self, text):
        """Pronunciation. espeak-ng is not safe on several threads, so only the main one calls this."""
        return self.engine.tokenizer.phonemize(text, "en-us")

    def speak(self, sounds):
        for attempt in (1, 2):
            try:
                audio, rate = self.engine.create(sounds, voice=self.style, speed=1.0, is_phonemes=True)
                if rate != RATE:
                    raise ValueError(f"the voice gave {rate} samples a second, not {RATE}")
                if len(audio) < RATE // 20 or not np.isfinite(audio).all() or np.abs(audio).max() < 0.001:
                    raise ValueError("the voice gave no usable sound")
                return audio
            except Exception:
                if attempt == 2:
                    raise


def spoken_in_order(voice, texts):
    """The sound of each text, in order, made AT_ONCE at a time, which the card does about 30% faster."""
    with ThreadPoolExecutor(AT_ONCE) as pool:
        waiting = deque()
        texts = iter(texts)
        while True:
            for text in itertools.islice(texts, AT_ONCE + 1 - len(waiting)):
                waiting.append((text, pool.submit(voice.speak, voice.sounds(text))))
            if not waiting:
                return
            text, sound = waiting.popleft()
            try:
                yield sound.result()
            except Exception as problem:
                raise ValueError(f"{text[:80]!r}: {problem}") from problem


def read_back(path):
    """Decode the whole file; its length in seconds. Raises if any of it is damaged."""
    done = subprocess.run(["ffmpeg", "-v", "error", "-xerror", "-i", str(path), "-f", "s16le", "-ac", "1",
                           "-ar", "8000", "-"], stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    if done.returncode or done.stderr:
        raise ValueError(f"the finished file does not play: {done.stderr.decode(errors='replace')[:200]}")
    return len(done.stdout) / 16000


def silence(seconds):
    return np.zeros(int(seconds * RATE), dtype=np.float32)


def render_chapter(voice, comments, chapter, target, orders, progress):
    lines = []  # (which comment, from, to, words to say, pause after)
    for index, (_, _, _, body) in enumerate(comments):
        found = list(sentences(body, chapter["commentary"]))
        for (start, end, said), after in zip(found, found[1:] + [None]):
            pause = "comment" if after is None else "paragraph" if "\n" in body[end:after[0]] else "sentence"
            lines.append((index, start, end, said, pause))
    if not lines:
        raise ValueError("there is nothing to read in this chapter")

    target.parent.mkdir(parents=True, exist_ok=True)
    for folder in (target.parent, target.parent.parent, target.parent.parent.parent):
        sync_folder(folder)
    partial = target.with_name(target.name + ".part")
    encoder = subprocess.Popen(
        ["ffmpeg", "-v", "error", "-y", "-f", "s16le", "-ar", str(RATE), "-ac", "1", "-i", "-",
         "-c:a", "libopus", "-b:a", str(BITRATE), "-f", "ogg", str(partial)],
        stdin=subprocess.PIPE, start_new_session=True)
    timings, samples = [], 0
    try:
        made = spoken_in_order(voice, [line[3] for line in lines])
        for number, ((index, start, end, _, pause), sound) in enumerate(zip(lines, made), 1):
            orders.check()
            timings.append({"comment": index, "from": start, "to": end,
                            "start": round(samples / RATE, 3), "end": round((samples + len(sound)) / RATE, 3)})
            sound = np.concatenate([sound, silence(PAUSE[pause])])
            samples += len(sound)
            encoder.stdin.write((np.clip(sound, -1, 1) * 32767).astype("<i2").tobytes())
            progress(number, len(lines), samples / RATE)
        encoder.stdin.close()
        if encoder.wait(timeout=120):
            raise ValueError("ffmpeg could not make the audio file")
    except BaseException:
        encoder.kill()
        encoder.wait()
        partial.unlink(missing_ok=True)
        raise

    sync_file(partial)
    seconds = samples / RATE
    if abs(read_back(partial) - seconds) > 0.5:
        partial.unlink()
        raise ValueError("the finished file has the wrong length")
    record = {
        "commentary": chapter["commentary"], "book": chapter["book"], "chapter": chapter["chapter"],
        "voice": VOICE, "bitrate": BITRATE, "cleanup_version": VERSION, "seconds": round(seconds, 3),
        "text_sha256": fingerprint(comments), "audio_bytes": partial.stat().st_size,
        "audio_sha256": hashlib.sha256(partial.read_bytes()).hexdigest(),
        "comments": [{"entry_id": c[0], "verse_start": c[1], "verse_end": c[2]} for c in comments],
        "sentences": timings,
    }
    # An old .json must not stand beside new sound, so it goes first.
    described = target.with_suffix(".json")
    described.unlink(missing_ok=True)
    sync_folder(target.parent)
    put_in_place(partial, target)
    partial = described.with_name(described.name + ".part")
    partial.write_text(json.dumps(record), encoding="utf-8")
    put_in_place(partial, described)
    return seconds


def run(args, out, log, orders):
    if not DATABASE.exists():
        raise CannotContinue("No database. Run: python3 database/unpack_database.py")
    for leftover in out.glob("*/*/*.part"):
        leftover.unlink()
        log(f"CLEARED   {leftover.name}, unfinished when the last run ended")
    db = sqlite3.connect(DATABASE.as_uri() + "?mode=ro", uri=True)
    chapters = list_chapters(db, args.commentary, args.book)
    if not chapters:
        raise CannotContinue("No such commentary or book.")
    todo = [c for c in chapters if not is_done(db, target_for(out, c), c)]
    size_all, size_left = (sum(c["size"] for c in group) for group in (chapters, todo))
    tell("plan", chapters=len(chapters), done=len(chapters) - len(todo), size=size_all, size_done=size_all - size_left)
    if not todo:
        log("COMPLETE  every chapter is made")
        return
    log(f"START     {len(chapters) - len(todo)} of {len(chapters)} chapters already done")
    voice = Voice(args.processor)
    log(f"VOICE     {VOICE} on {voice.used}")

    failed = in_a_row = 0
    for chapter in todo:
        orders.check()
        if orders.after_chapter:
            raise Stopped
        if shutil.disk_usage(out).free < KEEP_FREE:
            raise CannotContinue("Less than 5 GB left on the disk.")
        name = f"{chapter['title']}, {chapter['book_name']} {chapter['chapter']}"
        tell("chapter", title=chapter["title"], place=f"{chapter['book_name']} {chapter['chapter']}",
             size=chapter["size"])
        log(f"RENDERING {name}")
        began = time.monotonic()
        try:
            seconds = render_chapter(voice, read_comments(db, chapter), chapter, target_for(out, chapter), orders,
                                     lambda done, total, sound: tell("sentence", done=done, total=total, sound=sound))
        except (Stopped, CannotContinue):
            raise
        except Exception as problem:  # one bad chapter is listed and passed over, not fatal
            failed += 1
            in_a_row += 1
            log(f"FAILED    {name}: {problem}")
            tell("failed")
            if in_a_row == FAILURES_IN_A_ROW:
                raise CannotContinue(f"{in_a_row} chapters failed in a row.") from problem
            continue
        in_a_row = 0
        took = time.monotonic() - began
        log(f"SAVED     {name}: {seconds / 60:.1f} min of sound in {took / 60:.1f} min")
        tell("saved", size=chapter["size"], took=took, sound=seconds)
    log("COMPLETE  every chapter is made" if not failed else
        f"FINISHED  but {failed} chapters failed. Start again to retry them.")


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--commentary", help="only this one, such as matthew-henry")
    parser.add_argument("--book", help="only this book, such as RUT")
    parser.add_argument("--out", type=Path, default=AUDIO, help="where the audio goes")
    parser.add_argument("--processor", action="store_true", help="use the processor, not the graphics card")
    args = parser.parse_args()
    out = args.out.resolve()
    out.mkdir(parents=True, exist_ok=True)
    lock = open(out / ".lock", "w")
    try:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
    except BlockingIOError:
        tell("error", message="The renderer is already running.")
        return 2
    log, orders = Log(out / "render.log"), Orders()
    try:
        run(args, out, log, orders)
    except Stopped:
        log("STOPPED   by request. Start again to carry on from here")
    except CannotContinue as problem:
        log(f"ERROR     {problem}")
        tell("error", message=str(problem))
        return 2
    except Exception as problem:  # unexpected: the window starts the worker again
        log(f"CRASHED   {type(problem).__name__}: {problem}")
        raise
    tell("end")
    return 0


if __name__ == "__main__":
    sys.exit(main())
