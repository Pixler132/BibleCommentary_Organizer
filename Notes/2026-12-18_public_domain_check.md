# Are the first eight texts purely public domain? (Rule 1)

**Question.** The API or CrossWire labels all eight "public domain". Does the text itself bear that out?

## How it was checked

1. **License claim:** the API's list (nearest), then the CrossWire module file it points to (one deeper).
2. **Age:** Internet Archive library records for printings before 1931 (public domain in the US). Links are in each `SOURCE.md`.
3. **The text itself:** every comment was searched for copyright wording, modern Bible versions, publishers,
   web addresses, years after 1930, signed editor's notes, and modern words (NASA, DNA, computer ...).

## Ruling

| Commentary | Found | Ruling |
|---|---|---|
| Adam Clarke; JFB; Barnes; People's New Testament; Keil & Delitzsch | nothing modern | **Use** |
| Calvin | CCEL's name and web address in three comments | **Use**, with those lines removed |
| John Gill | notes by a modern editor, citing books from 1967 to 1994 and signed "Ed." or "Editor" | **Use without the 69 comments that hold them** |
| Fourfold Gospel and Acts | a 1993-1997 electronic edition; its editor states he changed text and added references and notes | **Leave out**: the changes can't be separated |

Confidence that the seven are public domain in the US: Moderate. The age is well supported, but the texts were not compared with the
printed books, and a search can miss an unsigned note.

CCEL asks for permission before its works are republished or used commercially. Calvin and JFB came
through CCEL. Its [policy](https://www.ccel.org/about/copyright.html) says most of its editions are
based on public domain books, and that added introductions and other special contents may be
copyrighted. Only the branding lines were found here.

Added later the same day: **Matthew Henry, Complete** (CrossWire `MHC`). Nothing modern found: **Use**.

## Open

- John Gill's 69 missing comments, from a clean copy.
- Book introductions (Gill, JFB, Keil & Delitzsch) are not stored: the tables have no place for a comment on a whole book. They were not searched either.
- Garbled characters in 251 JFB and 60 Barnes comments.
