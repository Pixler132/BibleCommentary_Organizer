---
name: original-source
description: Rule 1, research one level deeper. Settle a fact by putting the ORIGINAL source and the NEAREST source on the table as equals. Use when researching a commentary, its text, edition, translation or license, when about to add or fetch a source for reference/, when a site or repo claims something is public domain or openly licensed, or when facing a contested technical decision.
---

# Rule 1: one level deeper, the original and the nearest source judged as equals

Carried over from Visual_Project by way of Music_App. The procedure and guardrails are
theirs; the sources and the problem are rewritten for this project.

Find where a thing came from, not just the closest copy of it.

## How deep: one level

1. Start at the **nearest** source: the API, repo or site that has the text or the claim.
2. Go **one step back**: where did *they* get it? Read that too.
3. Judge both and rule. Stop there. Go further only if the two disagree, or the license is
   still unclear.

It does not fire on every call. Research for its own sake burns sessions.

## What counts as each source here

| Question | Nearest | One level deeper |
|---|---|---|
| May we use it? | a repo's license badge, an API's license link | the rights holder's own license page, or the edition's publication date |
| Is the text right? | an API's JSON, a SWORD module | the transcription it was made from, then a scan of the print edition |
| How should we store or parse it? | a library or another app | the format's own specification |

## The procedure

> **Judge the two as equals. Then rule on each one's merits for the problem at hand.**

Neither source is the authority; the problem is: a commentary that is free to use, complete,
and can be tied to verses. The original is often a scan with no usable text, so the nearest
copy may well win. A rule that always picked the original would be as wrong as one that
always picked the copy.

**From the inside a downstream copy looks exactly like an origin.** Ask "where did they get
this?" If the answer is "I assumed they originated it", go and look.

## Grading claims

As in Music_App, grade claims that matter **High / Moderate / Low / Very low** (GRADE),
with the reason:

- **High:** the rights holder's own license text, or a print edition's date read from the edition.
- **Moderate:** a careful distributor's stated license (a SWORD module's config).
- **Low:** a claim with no stated basis, or a date from general knowledge.
- **Not cited:** wikis, blogs, forums, search summaries. They may only point to a real source.

## Guardrails

- **Location, never authority.** The original tells you where to look, not what to believe.
- **"There is no original" is a real answer.** "No license found" and "source not stated" are
  findings. Report them; never fill the gap with a plausible guess.
- **Triggered, not blanket.**

## Writing it up

Research goes in `Notes/YYYY-MM-DD_<topic>.md`: the question, the sources marked nearest or
original, the ruling, what is still open. The result for each commentary goes in
`reference/README.md`.
