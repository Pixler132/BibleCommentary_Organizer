-- Commentary database (SQLite). Why it looks like this: Notes/2026-12-18_database_design.md
-- SQLite leaves foreign keys OFF by default: run this pragma on EVERY connection.
PRAGMA foreign_keys = ON;

CREATE TABLE book (
  id        INTEGER PRIMARY KEY,            -- 1 = Genesis ... 66 = Revelation
  code      TEXT NOT NULL UNIQUE,           -- GEN, ROM ...
  name      TEXT NOT NULL UNIQUE,
  testament TEXT NOT NULL CHECK (testament IN ('OT','NT'))
) STRICT;

CREATE TABLE chapter (
  id      INTEGER PRIMARY KEY,
  book_id INTEGER NOT NULL REFERENCES book(id),
  number  INTEGER NOT NULL CHECK (number > 0),
  UNIQUE (book_id, number)
) STRICT;

CREATE TABLE commentary (
  id         INTEGER PRIMARY KEY,
  code       TEXT NOT NULL UNIQUE,          -- john-gill
  title      TEXT NOT NULL,
  author     TEXT,
  style      TEXT NOT NULL CHECK (style IN ('verse','section')),
  license    TEXT NOT NULL,
  source_url TEXT NOT NULL
) STRICT;

-- One row per comment, exactly as the source divides it.
CREATE TABLE entry (
  id            INTEGER PRIMARY KEY,
  commentary_id INTEGER NOT NULL REFERENCES commentary(id),
  chapter_id    INTEGER NOT NULL REFERENCES chapter(id),
  verse_start   INTEGER CHECK (verse_start > 0),        -- NULL = about the whole chapter
  verse_end     INTEGER CHECK (verse_end >= verse_start), -- NULL = the source doesn't say
  body          TEXT NOT NULL CHECK (body <> ''),
  CHECK (verse_start IS NOT NULL OR verse_end IS NULL)
) STRICT;
CREATE INDEX entry_by_place ON entry (chapter_id, commentary_id, verse_start);
CREATE INDEX entry_by_commentary ON entry (commentary_id);

-- Notes on a Greek or Hebrew word or phrase. Meets `entry` at chapter + verse.
CREATE TABLE word_note (
  id            INTEGER PRIMARY KEY,
  commentary_id INTEGER NOT NULL REFERENCES commentary(id),
  chapter_id    INTEGER NOT NULL REFERENCES chapter(id),
  verse         INTEGER NOT NULL CHECK (verse > 0),
  original      TEXT NOT NULL CHECK (original <> ''),   -- the Greek/Hebrew/Aramaic text
  note          TEXT NOT NULL
) STRICT;
CREATE INDEX word_note_by_place ON word_note (chapter_id, verse);
CREATE INDEX word_note_by_commentary ON word_note (commentary_id);

-- Readable names in place of ids, for simple queries.
CREATE VIEW entry_view AS
SELECT e.id, c.code AS commentary, c.title, c.style, b.code AS book, b.name AS book_name,
       b.testament, b.id AS book_id, ch.number AS chapter, e.verse_start, e.verse_end, e.body
FROM entry e
JOIN commentary c ON c.id = e.commentary_id
JOIN chapter ch   ON ch.id = e.chapter_id
JOIN book b       ON b.id = ch.book_id;
