# Free-to-use Bible commentaries

**Only public domain or MIT texts are used** ([ADR-0006](../ADR/ADR-0006-Public_Domain_Or_MIT_Only.md)).

**Downloaded and in the database (2026-12-18):** John Gill, Adam Clarke, Jamieson-Fausset-Brown,
Barnes, People's New Testament, Calvin, Keil & Delitzsch, and Matthew Henry Complete. Each has a `SOURCE.md` in its folder.
Anything else below still needs the [check for modern additions](../Notes/2026-12-18_public_domain_check.md) first.

Checked 2026-12-18. How this was researched, and the reasons
behind the rulings: [Notes/2026-12-18_free_commentaries.md](../Notes/2026-12-18_free_commentaries.md).

- **API** = `https://bible.helloao.org/api/c/<id>/complete.json`, the whole commentary in one JSON file.
- **SWORD** = `https://www.crosswire.org/ftpmirror/pub/sword/packages/rawzip/<id>.zip`, a module that needs converting.
- "Verses" is the number of verse entries the API reports.
- PD = public domain, as stated by the distributor (Moderate). Every API and SWORD link below answered when checked.

**Also ready, full Bible (checked 2026-12-18):** Wesley and Matthew Henry Concise, from their SWORD modules.
Not loaded: the owner chose Matthew Henry Complete. Details: [more full-Bible commentaries](../Notes/2026-12-18_more_full_bible_commentaries.md).

## 1. Ready to fetch: whole Bible or a whole testament

| Commentary | Covers | License | Get it from | Verses | Size |
|---|---|---|---|---|---|
| Matthew Henry, Complete | Bible (the API copy lacks the Song of Solomon) | PD | SWORD `MHC`; API `matthew-henry` | 4,124 | 33 MB |
| Matthew Henry, Concise | Bible | PD | SWORD `MHCC` | | 1.8 MB |
| John Gill, Exposition | Bible | PD | API `john-gill` | 29,707 | 47 MB |
| Adam Clarke | Bible | PD | API `adam-clarke`; SWORD `Clarke` | 21,051 | 21 MB |
| Jamieson, Fausset & Brown (1871) | Bible | PD | API `jamieson-fausset-brown`; SWORD `JFB` | 17,056 | 12 MB |
| John Wesley, Notes | Bible | PD | SWORD `Wesley` | | 2.8 MB |
| Keil & Delitzsch | Old Testament | PD | API `keil-delitzsch`; SWORD `KD` | 6,516 | 24 MB |
| Albert Barnes, Notes | New Testament | PD | API `barnes` | 7,431 | 15 MB |
| William Burkitt, Expository Notes | New Testament | PD | API `burkitt` | 3,276 | 6.4 MB |
| John Abbott, Illustrated New Testament | New Testament | PD | API `abbott` | 3,340 | 0.9 MB |
| The People's New Testament | 26 NT books | PD | API `pnt` | 6,068 | 2.4 MB |

## 2. Ready to fetch: some books, or short notes

| Commentary | Covers | License | Get it from | Verses | Size |
|---|---|---|---|---|---|
| John Calvin, Commentaries | 48 books | PD | API `calvincommentaries` (keeps the Greek and Hebrew; `john-calvin` doesn't) | 11,063 | 35 MB |
| Spurgeon, Treasury of David | Psalms | PD | SWORD `TDavid` | | 5 MB |
| Aquinas, Catena Aurea | Gospels | PD | API `catena` | 821 | 6 MB |
| John Lightfoot | 4 books | PD | API `lightfoot` | 849 | 1.8 MB |
| Scofield Reference Notes (1917) | 66 books, selected verses | PD | API `scofield` | 3,207 | 1 MB |
| Darby, Translation Notes | Bible | PD | API `dtn` | 7,684 | 1.2 MB |
| Treasury of Scripture Knowledge | Bible, cross-references only | PD | API `tsk` | 31,087 | 6.8 MB |

## 3. Not used: modern and openly licensed (CC BY-SA 4.0)

Left out since 2026-12-18, because they are neither public domain nor MIT. Listed for the record.

| Commentary | Rights holder | Get it from |
|---|---|---|
| Tyndale Open Study Notes | Tyndale House Publishers | [official download](https://tyndaleopenresources.com/); the API copy `tyndale` files Judges under Jude, so use the official one |
| Aquifer Open Study Notes (adapted from Tyndale, many languages) | Mission Mutual | [GitHub](https://github.com/BibleAquifer/AquiferOpenStudyNotes) |
| Biblica Study Notes | Biblica | [GitHub](https://github.com/BibleAquifer/BiblicaStudyNotes) |
| unfoldingWord Translation Notes | unfoldingWord | [Door43](https://git.door43.org/unfoldingWord/en_tn). Remove their trademark from modified copies |
| Open Translator's Notes | SIL | [GitHub](https://github.com/BibleAquifer/SILOpenTranslatorsNotes) |

## Greek and Hebrew word comments

| Source | Covers | Status |
|---|---|---|
| unfoldingWord Translation Notes | Bible books, one note per word or phrase | not used, CC BY-SA 4.0 |
| Keil & Delitzsch | Old Testament, Hebrew | ready, PD |
| Adam Clarke | Bible, both | ready, PD |
| Albert Barnes | New Testament, Greek | ready, PD |
| John Calvin | 48 books, both | ready, PD |
| [Vincent, Word Studies in the New Testament](https://archive.org/details/cu31924092322530) (1887) | New Testament, Greek | PD by age, scans only so far |
| Robertson's Word Pictures, volumes 1-4 | New Testament, Greek | see section 5 |

Measurements: [Notes/2026-12-18_database_design.md](../Notes/2026-12-18_database_design.md).

## 4. Public domain by age, more work to get

Published before 1931, so out of copyright in the US. Sets with later reprints need an early
printing. The scans need text recognition and clean-up. Examples found, not complete sets.

| Commentary | Where | Form |
|---|---|---|
| The Expositor's Bible (many authors) | [Gutenberg, e.g. 2 Kings](https://www.gutenberg.org/ebooks/42027) | clean text, one book per volume |
| Alexander Maclaren, Expositions of Holy Scripture | [Gutenberg, e.g. Luke](https://www.gutenberg.org/ebooks/8200) | clean text, sermons by passage |
| The Pulpit Commentary | [Internet Archive, 1890 volume](https://archive.org/details/cu31924101104499) | scans |
| Ellicott, Commentary for English Readers | [Internet Archive, NT 1897](https://archive.org/details/anewtestamentcom00elliuoft) | scans |
| Expositor's Greek Testament | [Internet Archive, 1910 volume](https://archive.org/details/expositorsgreek01nico) | scans |
| Cambridge Bible for Schools and Colleges | [Internet Archive, 1877 volume](https://archive.org/details/cambridgebiblefo41unse) | scans |
| Lange, Commentary on the Holy Scriptures | [Internet Archive, 26 volumes](https://archive.org/details/CommentaryOnTheHolyScripturesCriticalDoctrinalAndHomilectical.Lange) | scans |
| International Critical Commentary, pre-1931 volumes only | [Internet Archive, Mark 1896](https://archive.org/details/acriticalandexe01goulgoog) | scans |
| Meyer, Critical and Exegetical Handbook (NT) | [Internet Archive, Romans 1881](https://archive.org/details/criticalexeg00meye) | scans |
| Bengel, Gnomon of the New Testament | [Internet Archive, 1877](https://archive.org/details/cu31924092350531) | scans |
| Henry Alford, The Greek Testament | [Internet Archive, 1868](https://archive.org/details/greektestament02alfo) | scans |
| Matthew Poole, Annotations | [Internet Archive, 1700](https://archive.org/details/bim_early-english-books-1641-1700_annotations-upon-the-hol_poole-matthew_1700_1_0) | scans, old type |
| Haydock, Catholic Bible Commentary (1859) | [Internet Archive](https://archive.org/details/TheHaydockBible) | text, one e-book for each book; edition not checked |
| John Trapp, Commentary on the Old and New Testaments | [Internet Archive](https://archive.org/details/JohnTrappsBibleCommentaries) | text, one e-book for each of the 66 books; source and edition not checked |
| Dummelow, Commentary on the Holy Bible (1909) | [Internet Archive](https://archive.org/details/commentaryonholy00dumm) | scans, one volume |
| Peake, Commentary on the Bible (1920 edition only) | [Internet Archive](https://archive.org/details/commentarybible00peakuoft) | scans, one volume |
| Thomas Scott, The Holy Bible with notes (1866) | [Internet Archive](https://archive.org/details/holybibleaccordi01scotuoft) | scans, 6 volumes |

## 5. Usable after a check

| Commentary | What to check first |
|---|---|
| [Historical Christian Faith, Church Fathers database](https://github.com/HistoricalChristianFaith/Commentaries-Database) | **Mixed.** Public domain, except excerpts from copyrighted works included as "fair use". Those must be filtered out |
| Luther, selected commentaries (API `luther`) | Marked PD, but it includes a **1949** Zondervan translation of Galatians and volumes up to 1933. Check their copyright renewals, or keep only the pre-1931 parts |
| Geneva Bible notes (API `geneva`), Family Bible Notes (API `family`) | Old texts, but their SWORD modules state **no license**. Confirm the edition |
| [Rashi on Genesis and other Jewish commentaries, Sefaria](https://www.sefaria.org/api/texts/versions/Rashi_on_Genesis) | License varies by version: PD, CC0, CC BY, CC BY-SA and "unknown" all appear for this one work. Only the PD ones qualify |
| Robertson's Word Pictures (SWORD `RWP`) | Its notice says volumes 1-4 are PD and 5-6 (1932, 1933) were renewed in 1960. By US rules those two stay protected until 2028 and 2029 |

## 6. Other languages, marked public domain

Dutch `dutkant`; German `rieger`, `mak` (all API). Latin `VulgGlossa`; French `FreAug` (Augustine),
`FreChry` (Chrysostom), `FreJer` (Jerome) (all SWORD).

## 7. Not free to use: leave out

| Commentary | Why |
|---|---|
| McGarvey & Pendleton, Fourfold Gospel and Acts (API `tfg`) | the books are old, but this copy is a 1993-1997 electronic edition whose editor changed the text and added references and notes throughout |
| KingComments | copyrighted, non-commercial only |
| NET Bible notes | copyrighted |
| Chaque jour les Écritures (French); Lời Chúa Cho Mọi Người notes (Vietnamese) | permission given to CrossWire only |

## MIT-licensed commentaries

**None found** whose text is under MIT. MIT turns up on the code around the texts, such as the
[Free Use Bible API](https://github.com/HelloAOLab/bible-api), which is a useful tool to borrow from.
