# ADR-0006: Only public domain or MIT texts

**Status:** Accepted, 2026-12-18. Supersedes the list of licenses in [ADR-0001](ADR-0001-Scope_And_Licenses.md)

The database is now also in git, packed: [ADR-0009](ADR-0009-Packed_Database_In_Git.md).

## Context

The owner narrowed the rule: "only things purely in public domain or mit licenseed". While the first eight
commentaries were being fetched, two that are labelled public domain turned out to contain
modern writing: John Gill and the Fourfold Gospel.

## Decision

- Only texts that are purely public domain, or under the MIT license, go in the database. CC BY and CC BY-SA are out.
- A label is not enough. Each text is searched for modern additions before it is loaded.
- Where modern notes can be found and separated, the whole comment holding one is left out. Where they can't, the commentary is left out.
- The build accepts only the exact files that were checked, by their SHA-256 fingerprint.
- The raw downloads and the built database stay out of git.

## Consequences

- unfoldingWord, Tyndale, Aquifer, Biblica and SIL are not used. The `word_note` table stays empty for now, because unfoldingWord was the only source split by word.
- John Gill lacks 69 of 29,707 comments, including Genesis 1:2 and Romans 5:12. A clean copy would restore them.
- The Fourfold Gospel needs a copy made straight from the printed book.
- A search can miss a modern note that is unsigned and uses no modern words, so "purely" is well supported but not proven.

Research: [public domain check](../Notes/2026-12-18_public_domain_check.md).
