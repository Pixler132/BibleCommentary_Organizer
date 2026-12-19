# ADR-0007: Light and dark mode

**Status:** Accepted, 2026-12-18. The owner asked for both modes and for checkboxes that are easy to
see. The details can still change.

## Context

The first GUI used whatever colours the system gave it, and the checkboxes were hard to see.

## Decision

- A button at the top right switches between light and dark.
- The app remembers the choice. Until one is made, it starts in the system's mode.
- All colours are in `commentary_app/theme.py`, one set for each mode.
- The app uses Qt's Fusion style, so it looks the same on every system.
- The checkboxes are drawn by the app: larger, with a strong outline, and filled blue when ticked.

## Consequences

- New parts of the screen should take their colours from `theme.py`, not set their own.
- Once a mode is picked, the app no longer follows the system's.
