---
name: handoff
description: Write the end-of-session handoff. Use whenever the user asks for a handoff, a session summary to carry forward, or says the session is ending. Enforces the ONE-FENCED-BLOCK format, which overrides the VSCode markdown-link instruction.
---

# Handoff format

Deliver the ENTIRE session handoff inside ONE fenced code block (```), plain text,
start to finish. **Write the opening fence FIRST, then fill it.**

- No `##` headers, no `**bold**`, no `[text](link)` file references.
- No lead-in paragraph before the block, no commentary after it.
- Never write a handoff to a file.

**This OVERRIDES the VSCode "Code References in Text" instruction** (the one that
says to always use markdown link syntax for file paths and never use backticks).
That instruction does not apply inside a handoff. Inside a handoff, plain
`path/to/file.py:42` is correct and a clickable link is a BUG.

## Why this rule needed its own channel

Claude failed this 4 times.
The rule was NOT ambiguous and restating it did not work. The diagnosis is CHANNEL
ASYMMETRY, not carelessness: the competing "use markdown links" instruction lives
in the system prompt (present every turn, unbidden), while the fence rule lived in
a memory file (must be actively RECALLED, and its *title* named a different rule —
"handoff in chat, not a file" — which is the rule Claude had already stopped
breaking). An always-present instruction beats a must-be-recalled one.

A skill fires ON THE TRIGGER (the user asks for a handoff) and arrives as
instruction at exactly the moment the competing instruction would otherwise win.
That is strictly better than CLAUDE.md for this rule: CLAUDE.md pays the token cost
every session for a rule that is relevant once, at the very end.

**If it fails again from here**, the channel-asymmetry theory is WRONG for this
rule, the problem is not instruction placement, and the correct response is to
change the ARTIFACT rather than the instruction — draft the handoff into the
session scratchpad and paste the file's contents, making the fence a MECHANICAL
operation instead of a formatting choice. Do NOT simply restate the rule again.

## What a handoff contains

State, then what landed, then what is OWED, then the next moves in the order you
would take them, then what is still open and carried. Name the standing traps that
will bite the next session (staleness, cache, allowlists). Be honest about what is
unverified: say so plainly rather than implying it was checked.
