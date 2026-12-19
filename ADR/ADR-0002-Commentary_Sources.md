# ADR-0002: Where the texts come from

**Status:** Accepted, 2026-12-18. Point 3 no longer applies: [ADR-0006](ADR-0006-Public_Domain_Or_MIT_Only.md) rules out Tyndale and unfoldingWord

## Context

The same commentary is often available in several places, with different faults. Each copy was
judged on license, completeness, and whether the text is already tied to verses.

## Decision

1. **Free Use Bible API first.** One JSON file per commentary, already tied to verses.
2. **CrossWire SWORD modules second**, for what the API lacks (such as Wesley) and to check against it.
3. **The publisher's own files** for Tyndale and unfoldingWord.
4. Project Gutenberg later, because its texts must first be tied to verses.
5. Internet Archive scans last, because they need text recognition and clean-up.

Every commentary is listed in `reference/README.md` before it is fetched. Fetched files keep their
original form in `reference/`, with the source, date and license beside them.

## Consequences

- Known faults in the API must be handled: its Tyndale files Judges under Jude, its Matthew Henry
  lacks the Song of Solomon, and its `john-calvin` has no Greek or Hebrew letters
  (`calvincommentaries` does).
- Text quality has not been compared with print editions.

Research: [free commentaries](../Notes/2026-12-18_free_commentaries.md), [database design](../Notes/2026-12-18_database_design.md).
