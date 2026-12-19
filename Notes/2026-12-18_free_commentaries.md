# Which Bible commentaries are free to use (Rule 1)

**Question.** Which commentaries can this project use freely today: MIT or similar, openly
licensed, or public domain? The resulting list is [reference/README.md](../reference/README.md).

## Sources

| Source | Level | What it showed |
|---|---|---|
| [Free Use Bible API list](https://bible.helloao.org/api/available_commentaries.json) | nearest | 26 commentaries as JSON. Most license links point back to CrossWire |
| [CrossWire SWORD module configs](https://crosswire.org/ftpmirror/pub/sword/raw/mods.d.tar.gz) | one deeper | a license and often a text source for each module |
| [Tyndale Open Resources](https://tyndaleopenresources.com/) | original | the publisher's own CC BY-SA 4.0 statement (High) |
| [unfoldingWord license file](https://git.door43.org/unfoldingWord/en_tn/raw/branch/master/LICENSE.md) | original | CC BY-SA 4.0 plus a trademark condition (High) |
| [BibleAquifer repos](https://github.com/BibleAquifer) | nearest for Tyndale and unfoldingWord | CC BY-SA 4.0 in each README and metadata file. GitHub itself shows no license for them. Biblica's and SIL's own sites not read (Moderate) |
| [Church Fathers database license](https://raw.githubusercontent.com/HistoricalChristianFaith/Commentaries-Database/master/LICENSE) | original | public domain, with a fair-use exception |
| [Cornell copyright term chart](https://guides.library.cornell.edu/copyright/publicdomain) | reference | US: published before 1931 is public domain; 1931-1963 and renewed is 95 years |
| [CCEL copyright policy](https://www.ccel.org/about/copyright.html) | one deeper | asks for permission to republish or use its works commercially |

## What going one level deeper changed

- **Luther is not cleanly public domain.** The API passes on CrossWire's "Public Domain", but
  the module's own description lists a 1949 translation.
- **The Church Fathers database is mixed.** Its license file excludes some excerpts.
- **Robertson's Word Pictures:** the module says the copyrights on volumes 5 and 6 expired in 2006 and
  2007. The US 95-year term for renewed works gives the end of 2027 and 2028 instead.
- **Geneva and Family notes state no license**, though the API lists them beside the rest.
- **Several texts come from CCEL** (Calvin, JFB, Wesley, both Matthew Henrys), whose policy is
  stricter than "public domain". The old texts themselves are out of copyright; CCEL's added
  introductions and notes may not be. The API says CCEL identifies its Calvin texts as public
  domain; that statement was not checked.

## Ruling

| Way to get the texts | Ruling | Why |
|---|---|---|
| **Free Use Bible API** | **First** | already tied to verses, one JSON file each, no conversion |
| **CrossWire modules** | **Second** | for what the API lacks (Wesley, Spurgeon, Henry Concise), and to check it against |
| Publisher's own files | **For Tyndale and unfoldingWord** | the rights holder's copy |
| Gutenberg | **Later** | clean text, but has to be tied to verses |
| Internet Archive scans | **Last** | text recognition and clean-up for each volume |

## Open

- Text quality has not been checked: no commentary was downloaded or compared with a print edition.
- The API does not say where its Gill, Matthew Henry and JFB texts came from; its links go to Wikipedia.
- Settled later the same day: use the `calvincommentaries` version, which keeps the Greek and Hebrew.
- The API's Matthew Henry has 65 of 66 books, and CrossWire's Barnes is New Testament only. Find the missing parts.
- Public domain was judged for the United States only.
