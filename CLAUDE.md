# CLAUDE.md

Adapted from Visual_Project's CLAUDE.md, with the research rule as Music_App uses it.

## What this project is

BibleCommentary_Organizer gathers Bible commentaries that are free to use and organizes them.
**English only.** Verse-by-verse commentaries come first, then ones by chapter or section.
Current stage: **research**. The list of candidates is [reference/README.md](reference/README.md).
No commentary text has been downloaded yet.

## Rule 1: research goes one level deeper

Use the `original-source` skill (`.claude/skills/original-source/`). Don't stop at the first
site that has a text or states a license: follow it one step back to where that site got it,
judge both, then stop. Write-ups go in `Notes/YYYY-MM-DD_<topic>.md`.

## Only free-to-use commentaries

- **Accepted:** public domain, CC0, MIT and similar, CC BY, CC BY-SA (keep its attribution and
  share-alike terms).
- **Not accepted:** non-commercial only, "permission granted to X", fair-use excerpts, or no
  license found.
- The license of a repo's **code** is not the license of the **text** in it. Check the text.
- Public domain here means in the United States. For an old work, check the date of the
  edition *and of the translation*, not only when the author lived.

## The database

SQLite, designed from general data management practice, **not** from other Bible databases
(owner, 2026-12-18). Tables: `database/schema.sql`. Reasons: `Notes/2026-12-18_database_design.md`.

## `reference/` holds the sources

Every commentary is listed in `reference/README.md` before it is fetched. Fetched files keep
their original form, in `reference/<commentary-id>/`, with the source URL, date and license
noted beside them.

## Outside repositories go in `Test_Repos/`

A repository cloned for study goes in `~/Documents/GitHub/Test_Repos/<repo-name>/`, never
inside this project.

## Handoffs

At the end of a session, use the `handoff` skill (`.claude/skills/handoff/`), copied from
Visual_Project. The whole handoff goes in ONE fenced plain-text block.
