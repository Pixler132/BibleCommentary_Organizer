# ADR-0008: The checklist is grouped by testament

**Status:** Accepted, 2026-12-18. The owner set the three groups; the details can still change.

## Decision

- The checklist has three groups: Full Bible, Old Testament only, New Testament only.
- The app works out the group from the comments in the database, so a new commentary sorts itself.
- "Full Bible" holds any commentary with comments in both testaments. If books are missing, the
  list says so: "John Calvin, Commentaries (48 of 66 books)".

## Consequences

- A commentary on a few books in each testament would also be under Full Bible, with its count.
- The count is of books with at least one comment, not of complete books.
