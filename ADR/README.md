# Architecture Decision Records

One file per decision: what was decided, why, and what follows from it. Numbers are never reused.
If a decision changes, write a new ADR and mark the old one as superseded; don't delete it.

| ADR | Decision |
|---|---|
| [0001](ADR-0001-Scope_And_Licenses.md) | English only, verse-by-verse first, free-to-use texts only (licenses: see 0006) |
| [0002](ADR-0002-Commentary_Sources.md) | Where the texts come from |
| [0003](ADR-0003-Database_Design.md) | SQLite, built around book, chapter and entry |
| [0004](ADR-0004-First_GUI.md) | PySide window with dropdowns, checklist and stacked reading |
| [0005](ADR-0005-Project_Layout.md) | `main.py` on the root, code in `commentary_app/` |
| [0006](ADR-0006-Public_Domain_Or_MIT_Only.md) | Only public domain or MIT texts, checked in the text itself |
| [0007](ADR-0007-Light_And_Dark_Mode.md) | Light and dark mode, and checkboxes drawn by the app |
| [0008](ADR-0008-Commentary_Groups.md) | Checklist grouped into Full Bible, Old Testament only, New Testament only |
| [0009](ADR-0009-Packed_Database_In_Git.md) | A packed copy of the database in git |
| [0010](ADR-0010-Audio_Rendering.md) | Audio rendered by a separate program, one file per chapter |
| [0011](ADR-0011-Audio_Player.md) | The app plays the audio as it is, and skips what isn't made yet |
| [0012](ADR-0012-Tablet_App_Plan.md) | Plan: a tablet app fed by this PC over Wi-Fi, built in eight chunks (proposed) |
| [0013](ADR-0013-Queue_And_Places.md) | The tablet's queue: add to the end, remove with a warning, places kept; Genesis as the test set |
| [0014](ADR-0014-Tablet_Updater.md) | The tablet's updater: files checked by sha256 with an index, Update fetches whole chapters, redone until the checksum matches |
| [0015](ADR-0015-Choosing_Commentaries_To_Read.md) | Tablet: the first chapter asks which commentaries and in what order; the top row lists only those on the chapter |
| [0016](ADR-0016-Queue_Filled_From_The_Choice.md) | Tablet: Read fills the queue and plays; "Add more" picks a book and chapter |
| [0017](ADR-0017-App_Updates_From_The_PC.md) | Tablet: the app updates itself from the PC; a yellow "!" when something is new |
| [0018](ADR-0018-Front_Page_And_Kept_Queue.md) | Tablet: a front page to continue the last audio; the queue and its place kept in user.db |
| [0019](ADR-0019-Several_Queues.md) | Tablet: several queues, named by what they start with; deleting one always asks first |
