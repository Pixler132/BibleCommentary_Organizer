-- Example queries for database/schema.sql. Tested 2026-12-18 on a trial copy.

-- 1. Everything on a chapter
SELECT commentary, verse_start, body FROM entry_view
WHERE book = 'ROM' AND chapter = 8
ORDER BY commentary, verse_start;

-- 2. One verse. A section commentary answers with the section the verse falls in.
SELECT v.commentary, v.verse_start, v.body FROM entry_view v
WHERE v.book = 'ROM' AND v.chapter = 8
  AND ( (v.style = 'verse'   AND 28 BETWEEN v.verse_start AND coalesce(v.verse_end, v.verse_start))
     OR (v.style = 'section' AND v.verse_start =
          (SELECT max(s.verse_start) FROM entry_view s
           WHERE s.commentary = v.commentary AND s.book = v.book AND s.chapter = v.chapter
             AND s.verse_start <= 28)) );

-- 3. Greek/Hebrew word notes on the same verse
SELECT w.original, w.note
FROM word_note w
JOIN chapter ch ON ch.id = w.chapter_id
JOIN book b     ON b.id = ch.book_id
WHERE b.code = 'ROM' AND ch.number = 8 AND w.verse = 28;

-- 4. Grouping: change the GROUP BY columns to book, chapter, testament, style ...
SELECT commentary, testament, count(*) AS entries
FROM entry_view
GROUP BY commentary, testament;

-- 5. One row per verse, with every commentary that has an entry starting there
SELECT verse_start, count(*) AS how_many, group_concat(commentary, ', ') AS who
FROM entry_view
WHERE book = 'ROM' AND chapter = 8 AND verse_start IS NOT NULL
GROUP BY verse_start;
