# Project layout (Rule 1)

**Question.** How should this project be laid out, given that the owner wants `main.py` on the
root and wants to run it from VS Code?

## Sources

| Source | Level | What it showed |
|---|---|---|
| [PyPA, src layout vs flat layout](https://packaging.python.org/en/latest/discussions/src-layout-vs-flat-layout/) | nearest | the src layout must be installed before its code runs; the flat layout need not be (High) |
| [Python docs, how `sys.path` is set up](https://docs.python.org/3/library/sys_path_init.html) | original | the reason: the folder holding the script being run comes first on the import path (High) |
| [setuptools, package discovery](https://setuptools.pypa.io/en/latest/userguide/package_discovery.html) | original for packaging | flat layout: the package folder sits directly under the root (High) |
| [VS Code, Python environments](https://code.visualstudio.com/docs/python/environments) | original | finds a `.venv` folder in the workspace; which interpreter setting wins (High) |
| [Nygard, Documenting Architecture Decisions](https://www.cognitect.com/blog/2011/11/15/documenting-architecture-decisions) (2011) | original for ADRs | one decision per record: context, decision, status, consequences; reversed records are kept and marked |

Also looked at: Visual_Project (src layout, launch settings) and Music_App (numbered ADRs).

## Ruling

| Layout | Ruling | Why |
|---|---|---|
| **Flat: `main.py` on the root, code in one package folder** | **Chosen** | runs directly, and `main.py` can import the folder beside it |
| src layout | Not now | its main gain is for code that gets packaged and installed; it adds an install step |
| Everything in `main.py` | No | an importer and more screens are coming |

The decision is [ADR-0005](../ADR/ADR-0005-Project_Layout.md).

## Open

- If the app is ever packaged for others, look at the src layout and `pyproject.toml` again.
