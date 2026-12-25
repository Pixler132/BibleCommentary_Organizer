package com.pixler132.commentary;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * The app's own data (ADR-0012, ADR-0018): user.db in internal storage, so a card swap can't lose it.
 * For now the queue and the place reached in it.
 */
final class UserDb extends SQLiteOpenHelper {
    /** One queue item as kept: enough to play it and show it without commentaries.db. */
    record Item(String mediaId, String file, String title, String artist) {}

    /** The queue and the place in it; index -1 when nothing was saved. */
    record Saved(List<Item> items, int index, long positionMs) {}

    private static UserDb instance;

    private UserDb(Context context) {
        super(context, "user.db", null, 1);
    }

    static synchronized UserDb get(Context context) {
        if (instance == null) {
            instance = new UserDb(context.getApplicationContext());
        }
        return instance;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // Plain tables, not STRICT: minSdk 29 (ADR-0018).
        db.execSQL("CREATE TABLE queue_item ("
                + " position INTEGER PRIMARY KEY CHECK (position >= 0),"  // play order, from 0
                + " media_id TEXT NOT NULL UNIQUE,"                     // commentary id/chapter id
                + " file TEXT NOT NULL,"                                // the .opus on the card
                + " title TEXT NOT NULL,"                               // e.g. Genesis 1
                + " artist TEXT NOT NULL)");                            // the commentary's title
        db.execSQL("CREATE TABLE player_state ("
                + " id INTEGER PRIMARY KEY CHECK (id = 1),"              // a single row
                + " current_position INTEGER NOT NULL,"                 // queue_item.position playing
                + " position_ms INTEGER NOT NULL CHECK (position_ms >= 0),"
                + " saved_at INTEGER NOT NULL)");                       // unix milliseconds
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int from, int to) {}

    /** Replaces the kept queue with this one. */
    void saveQueue(List<Item> items) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("queue_item", null, null);
            for (int i = 0; i < items.size(); i++) {
                Item item = items.get(i);
                ContentValues row = new ContentValues();
                row.put("position", i);
                row.put("media_id", item.mediaId());
                row.put("file", item.file());
                row.put("title", item.title());
                row.put("artist", item.artist());
                db.insertWithOnConflict("queue_item", null, row, SQLiteDatabase.CONFLICT_IGNORE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void savePlace(int index, long positionMs) {
        ContentValues row = new ContentValues();
        row.put("id", 1);
        row.put("current_position", index);
        row.put("position_ms", Math.max(0, positionMs));
        row.put("saved_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("player_state", null, row, SQLiteDatabase.CONFLICT_REPLACE);
    }

    Saved load() {
        SQLiteDatabase db = getReadableDatabase();
        List<Item> items = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT media_id, file, title, artist FROM queue_item ORDER BY position", null)) {
            while (c.moveToNext()) {
                items.add(new Item(c.getString(0), c.getString(1), c.getString(2), c.getString(3)));
            }
        }
        int index = -1;
        long position = 0;
        try (Cursor c = db.rawQuery("SELECT current_position, position_ms FROM player_state WHERE id = 1", null)) {
            if (c.moveToFirst()) {
                index = c.getInt(0);
                position = c.getLong(1);
            }
        }
        return new Saved(items, index, position);
    }
}
