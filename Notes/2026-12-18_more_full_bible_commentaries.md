# More commentaries on the full Bible (Rule 1)

**Question.** Besides Gill, Clarke and Jamieson-Fausset-Brown, which English commentaries cover the
whole Bible, are in the public domain, and exist as usable text?

## Ready: downloaded and measured

CrossWire's modules, unpacked and read entry by entry.

| Commentary | Books | Chapters with comments | Comments | One step back |
|---|---|---|---|---|
| Matthew Henry, Complete (`MHC`) | 66 | 1,189 of 1,189 | 5,360 | CCEL, which had it from Logos |
| John Wesley, Notes (`Wesley`) | 66 | 1,189 of 1,189 | 18,901 | CCEL, corrected by Open Christian Data from printed editions |
| Matthew Henry, Concise (`MHCC`) | 66 | 1,189 of 1,189 | 4,059 | CCEL; said to match a Moody Press printing |

- A search for copyright wording, modern Bible versions, publishers, web addresses, later years and
  signed editor's notes found nothing modern in any of them. It was a shorter search than the one
  the first seven had, so run that one before loading `Wesley` or `MHCC`.
- `MHC` has the Song of Solomon, which the API's copy of Matthew Henry lacks. Use `MHC`.
- Public domain: Moderate (the distributor's statement, and authors who died in 1714 and 1791).
  The concise edition's date, and who abridged it, were not checked.

## Promising: real text, but more work

| Commentary | Found | What is in the way |
|---|---|---|
| John Trapp (1600s) | [66 files, one for each book](https://archive.org/details/JohnTrappsBibleCommentaries) | the uploader states no license or source edition. Three books sampled: nothing modern in the text |
| Haydock, Catholic (1859) | [75 files, the Catholic books included](https://archive.org/details/TheHaydockBible) | marked public domain by the uploader; source edition not stated. Three books sampled: nothing modern. The database has no place for the extra books |
| The Expositor's Bible (many authors) | [49 books as JSON](https://github.com/OpenChristianData/open-christian-data/tree/main/data/commentaries/expositors-bible), made from CCEL and others | long expositions, not verse by verse. 17 books are missing there; Gutenberg has some of them |

## Scans only

[Dummelow, 1909](https://archive.org/details/commentaryonholy00dumm) ·
[Peake, 1920](https://archive.org/details/commentarybible00peakuoft) (later editions are still in copyright) ·
[Thomas Scott, 1866](https://archive.org/details/holybibleaccordi01scotuoft) ·
[Matthew Poole, 1700](https://archive.org/details/bim_early-english-books-1641-1700_annotations-upon-the-hol_poole-matthew_1700_1) ·
Joseph Benson (only odd volumes found)

## Ruling

The owner chose `MHC`, loaded the same day after the full check for modern additions, which found
nothing. `database/sword.py` reads the module. `Wesley` and `MHCC` remain ready: `Wesley` is the same
kind of module, `MHCC` a slightly different one (`zCom`). Trapp comes after them, then Haydock.

## Open

- Where the Trapp and Haydock uploads came from.
- Thomas Coke, Joseph Sutcliffe and Robert Hawker: the Internet Archive search found nothing. Other sites were not searched.
- [Open Christian Data](https://github.com/OpenChristianData/open-christian-data) lists sources for
  each work. Its texts of Gill, Clarke and Matthew Henry come from the same API we use.
