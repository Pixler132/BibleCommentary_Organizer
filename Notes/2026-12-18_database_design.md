# Database design: commentaries by book, chapter and verse

**Question.** How should the tables look so a commentary can be queried by book and chapter with
plain foreign keys, by verse where the source allows, with grouping, and with Greek/Hebrew notes
attached? Owner's direction (2026-12-18): follow general data management practice, not other Bible databases.

Schema: [database/schema.sql](../database/schema.sql). Example queries: [database/queries.sql](../database/queries.sql).

## The tables

```
book 1--< chapter 1--< entry      >--1 commentary
                  1--< word_note  >--1 commentary
```

| Table | One row is |
|---|---|
| `book` | a book of the Bible |
| `chapter` | a chapter, belonging to one book |
| `commentary` | a work, with its license and source |
| `entry` | one comment, on a chapter, a verse or a span of verses |
| `word_note` | one note on a Greek or Hebrew word or phrase |

`entry_view` joins these so simple queries need no ids.

## Choices

| Choice | Why |
|---|---|
| Each fact stored once (normalized tables) | a book name or license is corrected in one place |
| `entry` points to a chapter, not also to a book | the chapter already knows its book; storing both lets them disagree |
| Verse is a nullable number on `entry`, not its own table | chapter is the one level every source has. Empty means "about the whole chapter" |
| `verse_start` and `verse_end` | comments often cover several verses. An empty end means the source doesn't say; we don't guess |
| `style` is `verse` or `section` | a section commentary answers a verse lookup with the section that verse falls in |
| Foreign keys, checks, `STRICT` types | bad data is refused when loading, not found later |
| Indexes on the foreign keys and on chapter + commentary + verse | the lookups we will run most |

From SQLite's documentation (High, for what SQLite does): [foreign keys](https://www.sqlite.org/foreignkeys.html)
are **off by default and must be turned on for each connection**, and their child columns should be indexed;
[multi-column indexes](https://www.sqlite.org/queryplanner.html) serve several conditions at once.
Normalization goes back to Codd (1970); that paper was not read for this note.

## Grouping options

| Group by | Needs |
|---|---|
| book, chapter, testament, commentary, verse/section style, license | nothing more, works now |
| verse, with commentaries side by side | works now (query 5) |
| author's era or tradition | one column each on `commentary` |
| our own sets ("my favorites", "Reformed") | a `collection` table and a link table, since a commentary can be in several |
| topic (grace, covenant) | a `topic` table and a link table to `entry`, plus someone or something to do the tagging |
| words in the text | SQLite's full-text search, [FTS5](https://www.sqlite.org/fts5.html) |

Recommendation: start with the first two rows. The others can be added later without changing these tables.

## Trial

Six commentaries plus word notes for Romans and Genesis, loaded into a temporary database:
89,663 comments and 8,474 word notes, 178 MB. Chapter and verse lookups took about 1 ms.
A row for a chapter that doesn't exist and a backwards verse range were both refused.

Faults in the API's copies that the trial turned up:

- **Tyndale:** Judges is filed under Jude, and Jude's own notes were not found. Use the publisher's download.
- **Matthew Henry:** has an "Isaiah 68", whose text cites Isaiah 58, and lacks the Song of Solomon.

## Greek and Hebrew

Share of entries containing actual Greek or Hebrew letters, measured on the API's copies:

| Source | Greek | Hebrew |
|---|---|---|
| Keil & Delitzsch (OT) | 32% | **77%** |
| Adam Clarke (Bible) | 17% | 17% |
| Barnes (NT) | 19% | 0% |
| Calvin, `calvincommentaries` | 8% | 16% |

- **unfoldingWord Translation Notes** are the only source already split by word: 8,474 of the 8,498 notes in
  Romans and Genesis quote the original. They are written for translators, so many explain grammar or figures of speech, not why a word was chosen.
- JFB, Gill and the other Calvin copy (`john-calvin`) discuss the original languages but contain no Greek or Hebrew
  letters in these copies. Prefer `calvincommentaries`.
- **Vincent, Word Studies in the New Testament** (1887 onward, public domain) is a whole work on Greek word choices.
  Only [scans](https://archive.org/details/cu31924092322530) found so far.
- **Robertson's Word Pictures** does the same; volumes 1-4 only, see the [source list](../reference/README.md).

The older commentaries go in `entry`, because their word comments are mixed into the verse text. `word_note` is for sources split
by word. Both meet at the same chapter and verse.

## Open

- Some sources may number verses differently, especially in the Psalms. Not checked.
- A comment that runs across two chapters is stored under the chapter where it starts.
- A clean-text copy of Vincent has not been searched for.
