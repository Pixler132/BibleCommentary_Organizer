# CLAUDE.md

Adapted from Visual_Project's CLAUDE.md, with the research rule as Music_App uses it.

## What this project is

BibleCommentary_Organizer gathers Bible commentaries that are free to use and organizes them.
**English only.** Verse-by-verse commentaries come first, then ones by chapter or section.
Current stage: **first GUI**. The list of candidates is [reference/README.md](reference/README.md).
Eight commentaries are in `reference/`, and `database/build_database.py` builds
`database/commentaries.db` from them. Both are kept out of git;
a packed copy, `database/commentaries.db.xz`, is in git (ADR-0009).

## Layout and decisions

`main.py` on the root starts the app and only that; the code goes in `commentary_app/`. Every folder
is listed in [README.md](README.md). Decisions are numbered ADRs in [ADR/](ADR/README.md): read them
first, and give a new decision a new ADR.

## Claude commits, the owner pushes

Claude makes the commits. The owner reviews each one and runs `git push` themselves.
`.claude/hooks/guard.py` blocks `git push` from Claude's Bash calls. The same rule and hook as
Music_App and Visual_Project. Commit messages: a short summary line, then a body that says what
changed and why, and what was or was not verified.

## Rule 1: research goes one level deeper

Use the `original-source` skill (`.claude/skills/original-source/`). Don't stop at the first
site that has a text or states a license: follow it one step back to where that site got it,
judge both, then stop. Write-ups go in `Notes/YYYY-MM-DD_<topic>.md`.

## Only public domain or MIT commentaries

- **Accepted:** purely public domain, or MIT. Nothing else (owner, 2026-12-18; ADR-0006).
- **Not accepted:** CC BY, CC BY-SA, non-commercial only, "permission granted to X", fair-use
  excerpts, or no license found.
- **A "public domain" label is not enough.** Digital copies can hold a modern editor's notes. Search
  the text itself before it goes in the database (`Notes/2026-12-18_public_domain_check.md`).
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

## The working log

Claude keeps a log in `Log/YYYY-MM-DD.md` as it works: what it did, what it found, and why
(owner, 2026-12-25). Write in it during the session, not only at the end. No secrets in it. See `Log/README.md`.

## Handoffs

At the end of a session, use the `handoff` skill (`.claude/skills/handoff/`), copied from
Visual_Project. The whole handoff goes in ONE fenced plain-text block.
