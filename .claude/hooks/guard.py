#!/usr/bin/env python3
"""PreToolUse guard: Claude commits, the owner pushes.

Copied from Music_App, which has it from Visual_Project (the push rule only). A rule written in
CLAUDE.md can be overlooked in a long session; a hook runs on every Bash call.

Exit 2 blocks the call, and stderr goes back to Claude as the reason.
"""
import json
import re
import sys

#: `git push` in command position: at the start of a line or after a shell
#: separator. Anchored so that a mention inside a quoted string (an echo, or a
#: commit message) is not blocked; only an actual invocation is.
_GIT_PUSH = re.compile(r"(?:^|[;&|]|\n)\s*git\s+(?:-C\s+\S+\s+)?push\b")


def main() -> None:
    try:
        ev = json.load(sys.stdin)
    except (json.JSONDecodeError, ValueError):
        sys.exit(0)

    if ev.get("tool_name") == "Bash":
        cmd = (ev.get("tool_input") or {}).get("command", "") or ""
        if _GIT_PUSH.search(cmd):
            sys.stderr.write(
                "BLOCKED: Claude COMMITS, the OWNER PUSHES.\n"
                "The owner reviews every commit and pushes it. Commit and stop.\n"
            )
            sys.exit(2)
    sys.exit(0)


if __name__ == "__main__":
    main()
