package com.pixler132.commentary;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Reads commentaries.db, exactly as the PC serves it, opened read-only (ADR-0004, ADR-0012). */
public final class Library {
    public record Book(int id, String code, String name, String testament) {}

    private static SQLiteDatabase db;

    private Library() {}

    /** The open database, or null when it hasn't been pushed or downloaded yet. */
    public static synchronized SQLiteDatabase open(Context context) {
        if (db == null) {
            File file = DataPlace.database(context);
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

    public static List<Integer> chapters(SQLiteDatabase db, int bookId) {
        List<Integer> numbers = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT number FROM chapter WHERE book_id = ? ORDER BY number",
                new String[] {String.valueOf(bookId)})) {
            while (c.moveToNext()) {
                numbers.add(c.getInt(0));
            }
        }
        return numbers;
    }
}
