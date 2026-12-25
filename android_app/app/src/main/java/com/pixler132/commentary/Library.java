package com.pixler132.commentary;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Reads commentaries.db, exactly as the PC serves it, opened read-only (ADR-0004, ADR-0012). */
public final class Library {
    public record Book(int id, String code, String name, String testament) {}
    public record Chapter(int id, int number) {}
    /** label: the title, with "(x of y books)" when it doesn't cover all of its testaments (ADR-0008). */
    public record Commentary(int id, String code, String title, String style, String label) {}
    public record Group(String heading, List<Commentary> commentaries) {}
    /** verseStart null = the whole chapter; verseEnd null = the source doesn't say. */
    public record Entry(int id, Integer verseStart, Integer verseEnd, String body) {}
    /** Where a chapter is: what the audio's path and the player's titles need. */
    public record Place(int bookId, String bookCode, String bookName, int chapter) {}

    /** The checklist's groups in order: the testaments covered, and the heading (ADR-0008). */
    private static final String[][] GROUPS = {{"NT OT", "Full Bible"}, {"OT", "Old Testament only"},
            {"NT", "New Testament only"}};

    private static List<Group> groups;

    private static SQLiteDatabase db;

    private Library() {}

    /** The open database, or null when the card is missing or the database isn't on it yet. */
    public static synchronized SQLiteDatabase open(Context context) {
        if (db == null) {
            File file = DataPlace.database(context);
            if (file == null) {
                return null;
            }
            // A database the updater downloaded while the old one was open takes its place now (ADR-0014).
            File waiting = new File(file.getParentFile(), Updater.NEW_DATABASE);
            if (waiting.isFile() && !waiting.renameTo(file) && !(file.delete() && waiting.renameTo(file))) {
                return null;
            }
            if (!file.isFile()) {
                return null;
            }
            try {
                db = SQLiteDatabase.openDatabase(file.getPath(), null,
                        SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
            } catch (SQLiteException e) {
                return null;
            }
        }
        return db;
    }

    public static List<Book> books(SQLiteDatabase db) {
        List<Book> books = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id, code, name, testament FROM book ORDER BY id", null)) {
            while (c.moveToNext()) {
                books.add(new Book(c.getInt(0), c.getString(1), c.getString(2), c.getString(3)));
            }
        }
        return books;
    }

    public static List<Chapter> chapters(SQLiteDatabase db, int bookId) {
        List<Chapter> chapters = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT id, number FROM chapter WHERE book_id = ? ORDER BY number",
                new String[] {String.valueOf(bookId)})) {
            while (c.moveToNext()) {
                chapters.add(new Chapter(c.getInt(0), c.getInt(1)));
            }
        }
        return chapters;
    }

    /**
     * The commentaries in groups, by the testaments they have comments on, as fill_checklist in the
     * desktop app (commentary_app/window.py). Commentaries with only word notes are left out. Read once.
     */
    public static synchronized List<Group> groups(SQLiteDatabase db) {
        if (groups != null) {
            return groups;
        }
        Map<String, Integer> bookTotals = new HashMap<>();
        try (Cursor c = db.rawQuery("SELECT testament, COUNT(*) FROM book GROUP BY testament", null)) {
            while (c.moveToNext()) {
                bookTotals.put(c.getString(0), c.getInt(1));
            }
        }
        // commentary id: testament: books with comments. The inner SELECT reads only an index.
        Map<Integer, TreeMap<String, Integer>> covers = new HashMap<>();
        try (Cursor c = db.rawQuery("""
                SELECT commentary_id, testament, COUNT(DISTINCT book_id)
                FROM (SELECT DISTINCT commentary_id, chapter_id FROM entry)
                JOIN chapter ON chapter.id = chapter_id JOIN book ON book.id = book_id
                GROUP BY commentary_id, testament""", null)) {
            while (c.moveToNext()) {
                covers.computeIfAbsent(c.getInt(0), k -> new TreeMap<>()).put(c.getString(1), c.getInt(2));
            }
        }
        Map<String, List<Commentary>> byKey = new HashMap<>();
        try (Cursor c = db.rawQuery("SELECT id, code, title, style FROM commentary ORDER BY title", null)) {
            while (c.moveToNext()) {
                TreeMap<String, Integer> books = covers.get(c.getInt(0));
                if (books == null) {  // only word notes, so there is nothing to show here
                    continue;
                }
                int covered = 0, total = 0;
                for (Map.Entry<String, Integer> testament : books.entrySet()) {
                    covered += testament.getValue();
                    total += bookTotals.get(testament.getKey());
                }
                String title = c.getString(2);
                String label = covered == total ? title : title + " (" + covered + " of " + total + " books)";
                byKey.computeIfAbsent(String.join(" ", books.keySet()), k -> new ArrayList<>())
                        .add(new Commentary(c.getInt(0), c.getString(1), title, c.getString(3), label));
            }
        }
        List<Group> result = new ArrayList<>();
        for (String[] group : GROUPS) {
            List<Commentary> commentaries = byKey.get(group[0]);
            if (commentaries != null) {
                result.add(new Group(group[1], List.copyOf(commentaries)));
            }
        }
        groups = List.copyOf(result);
        return groups;
    }

    /** The commentaries with comments on a chapter, of those in the groups (word notes alone don't count). */
    public static List<Commentary> onChapter(SQLiteDatabase db, int chapterId) {
        Set<Integer> ids = new HashSet<>();
        try (Cursor c = db.rawQuery("SELECT DISTINCT commentary_id FROM entry WHERE chapter_id = ?",
                new String[] {String.valueOf(chapterId)})) {
            while (c.moveToNext()) {
                ids.add(c.getInt(0));
            }
        }
        List<Commentary> result = new ArrayList<>();
        for (Group group : groups(db)) {
            for (Commentary commentary : group.commentaries()) {
                if (ids.contains(commentary.id())) {
                    result.add(commentary);
                }
            }
        }
        return result;
    }

    public static List<Entry> entries(SQLiteDatabase db, int chapterId, int commentaryId) {
        List<Entry> entries = new ArrayList<>();
        try (Cursor c = db.rawQuery("""
                SELECT id, verse_start, verse_end, body FROM entry
                WHERE chapter_id = ? AND commentary_id = ?
                ORDER BY verse_start, id""",
                new String[] {String.valueOf(chapterId), String.valueOf(commentaryId)})) {
            while (c.moveToNext()) {
                entries.add(new Entry(c.getInt(0), c.isNull(1) ? null : c.getInt(1),
                        c.isNull(2) ? null : c.getInt(2), c.getString(3)));
            }
        }
        return entries;
    }

    public static Place place(SQLiteDatabase db, int chapterId) {
        try (Cursor c = db.rawQuery("""
                SELECT book.id, book.code, book.name, chapter.number
                FROM chapter JOIN book ON book.id = chapter.book_id WHERE chapter.id = ?""",
                new String[] {String.valueOf(chapterId)})) {
            return c.moveToNext() ? new Place(c.getInt(0), c.getString(1), c.getString(2), c.getInt(3)) : null;
        }
    }
}
