package com.pixler132.commentary;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The app's own data (ADR-0012, ADR-0018, ADR-0019): user.db in internal storage, so a card swap can't lose it.
 * For now the queues, each with the place reached in it, and which queue is current.
 */
final class UserDb extends SQLiteOpenHelper {
    /** One queue item as kept: enough to play it and show it without commentaries.db. */
    record Item(String mediaId, String file, String title, String artist) {}

    /** A queue and the place in it; index -1 when no place was saved. */
    record Saved(long id, List<Item> items, int index, long positionMs) {
        /** The item at the place, or null. */
        Item current() {
            return index >= 0 && index < items.size() ? items.get(index) : null;
        }
    }

    private static UserDb instance;

    private UserDb(Context context) {
        super(context, "user.db", null, 2);
    }

    static synchronized UserDb get(Context context) {
        if (instance == null) {
            instance = new UserDb(context.getApplicationContext());
        }
        return instance;
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);   // deleting a queue deletes its items
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        createTables(db);
    }

    /** Plain tables, not STRICT: minSdk 29 (ADR-0018). */
    private static void createTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE queue ("
                + " id INTEGER PRIMARY KEY,"
                + " created_at INTEGER NOT NULL,"                       // unix milliseconds
                + " current_position INTEGER NOT NULL DEFAULT 0,"       // queue_item.position reached
                + " position_ms INTEGER NOT NULL DEFAULT 0 CHECK (position_ms >= 0),"
                + " saved_at INTEGER NOT NULL)");                       // last change: the newest is listed first
        db.execSQL("CREATE TABLE queue_item ("
                + " queue_id INTEGER NOT NULL REFERENCES queue(id) ON DELETE CASCADE,"
                + " position INTEGER NOT NULL CHECK (position >= 0),"  // play order, from 0
                + " media_id TEXT NOT NULL,"                            // commentary id/chapter id
                + " file TEXT NOT NULL,"                                // the .opus on the card
                + " title TEXT NOT NULL,"                               // e.g. Genesis 1
                + " artist TEXT NOT NULL,"                              // the commentary's title
                + " PRIMARY KEY (queue_id, position),"
                + " UNIQUE (queue_id, media_id))");
        db.execSQL("CREATE TABLE app_state ("
                + " id INTEGER PRIMARY KEY CHECK (id = 1),"              // a single row
                + " current_queue_id INTEGER REFERENCES queue(id) ON DELETE SET NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int from, int to) {
        if (from < 2) {
            // Version 1 kept one queue (queue_item without queue_id, player_state): it becomes queue 1.
            db.execSQL("ALTER TABLE queue_item RENAME TO queue_item_v1");
            createTables(db);
            long now = System.currentTimeMillis();
            db.execSQL("INSERT INTO queue (id, created_at, current_position, position_ms, saved_at)"
                    + " SELECT 1, ?, COALESCE((SELECT current_position FROM player_state WHERE id = 1), 0),"
                    + " COALESCE((SELECT position_ms FROM player_state WHERE id = 1), 0), ?",
                    new Object[] {now, now});
            db.execSQL("INSERT INTO queue_item (queue_id, position, media_id, file, title, artist)"
                    + " SELECT 1, position, media_id, file, title, artist FROM queue_item_v1");
            db.execSQL("INSERT INTO app_state (id, current_queue_id) VALUES (1, 1)");
            db.execSQL("DROP TABLE queue_item_v1");
            db.execSQL("DROP TABLE player_state");
        }
    }

    /** The current queue's id; makes an empty queue when there is none. */
    long currentQueueId() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT current_queue_id FROM app_state WHERE id = 1 AND current_queue_id IS NOT NULL", null)) {
            if (c.moveToFirst()) {
                return c.getLong(0);
            }
        }
        long id = newestQueue();
        if (id < 0) {
            id = newQueue();
        }
        setCurrent(id);
        return id;
    }

    void setCurrent(long queueId) {
        ContentValues row = new ContentValues();
        row.put("id", 1);
        row.put("current_queue_id", queueId);
        getWritableDatabase().insertWithOnConflict("app_state", null, row, SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** A new, empty queue. Returns its id. */
    long newQueue() {
        long now = System.currentTimeMillis();
        ContentValues row = new ContentValues();
        row.put("created_at", now);
        row.put("saved_at", now);
        return getWritableDatabase().insertOrThrow("queue", null, row);
    }

    /** The most recently changed queue, or -1 when there is none. */
    long newestQueue() {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT id FROM queue ORDER BY saved_at DESC, id DESC LIMIT 1", null)) {
            return c.moveToFirst() ? c.getLong(0) : -1;
        }
    }

    void deleteQueue(long queueId) {
        getWritableDatabase().delete("queue", "id = ?", new String[] {String.valueOf(queueId)});
    }

    /** Replaces the items of a queue. */
    void saveQueue(long queueId, List<Item> items) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            String[] id = {String.valueOf(queueId)};
            db.delete("queue_item", "queue_id = ?", id);
            for (int i = 0; i < items.size(); i++) {
                Item item = items.get(i);
                ContentValues row = new ContentValues();
                row.put("queue_id", queueId);
                row.put("position", i);
                row.put("media_id", item.mediaId());
                row.put("file", item.file());
                row.put("title", item.title());
                row.put("artist", item.artist());
                db.insertWithOnConflict("queue_item", null, row, SQLiteDatabase.CONFLICT_IGNORE);
            }
            ContentValues touched = new ContentValues();
            touched.put("saved_at", System.currentTimeMillis());
            db.update("queue", touched, "id = ?", id);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void savePlace(long queueId, int index, long positionMs) {
        ContentValues row = new ContentValues();
        row.put("current_position", Math.max(0, index));
        row.put("position_ms", Math.max(0, positionMs));
        row.put("saved_at", System.currentTimeMillis());
        getWritableDatabase().update("queue", row, "id = ?", new String[] {String.valueOf(queueId)});
    }

    Saved load(long queueId) {
        SQLiteDatabase db = getReadableDatabase();
        String[] id = {String.valueOf(queueId)};
        List<Item> items = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT media_id, file, title, artist FROM queue_item"
                + " WHERE queue_id = ? ORDER BY position", id)) {
            while (c.moveToNext()) {
                items.add(new Item(c.getString(0), c.getString(1), c.getString(2), c.getString(3)));
            }
        }
        int index = -1;
        long position = 0;
        try (Cursor c = db.rawQuery("SELECT current_position, position_ms FROM queue WHERE id = ?", id)) {
            if (c.moveToFirst()) {
                index = c.getInt(0);
                position = c.getLong(1);
            }
        }
        return new Saved(queueId, items, index, position);
    }

    /** Every queue but this one that has items, the most recently changed first. */
    List<Saved> otherQueues(long currentId) {
        List<Long> ids = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT id FROM queue WHERE id <> ?"
                + " AND EXISTS (SELECT 1 FROM queue_item WHERE queue_id = queue.id)"
                + " ORDER BY saved_at DESC, id DESC", new String[] {String.valueOf(currentId)})) {
            while (c.moveToNext()) {
                ids.add(c.getLong(0));
            }
        }
        List<Saved> queues = new ArrayList<>();
        for (long id : ids) {
            queues.add(load(id));
        }
        return queues;
    }

    /** Empty queues other than this one: left behind by "New queue", never shown. */
    void deleteEmptyQueues(long keepId) {
        getWritableDatabase().execSQL("DELETE FROM queue WHERE id <> ?"
                + " AND NOT EXISTS (SELECT 1 FROM queue_item WHERE queue_id = queue.id)", new Object[] {keepId});
    }

    /** A queue's name, from what it starts with (owner, ADR-0019): "Genesis 1 · Clarke, Jamieson +1". */
    static String name(List<Item> items) {
        if (items.isEmpty()) {
            return "";
        }
        Set<String> who = new LinkedHashSet<>();
        String chapter = items.get(0).title();
        for (Item item : items) {
            if (item.title().equals(chapter)) {
                who.add(shortName(item.artist()));
            }
        }
        List<String> names = new ArrayList<>(who);
        String people = String.join(", ", names.subList(0, Math.min(2, names.size())));
        if (names.size() > 2) {
            people += " +" + (names.size() - 2);
        }
        String name = chapter + " \u00b7 " + people;
        int chapters = (int) items.stream().map(Item::title).distinct().count();
        return chapters > 1 ? name + " (" + chapters + " chapters)" : name;
    }

    /** "Adam Clarke, Commentary and Critical Notes" -> "Adam Clarke"; "Jamieson, Fausset & Brown" stays whole. */
    static String shortName(String title) {
        int comma = title.indexOf(", ");
        if (comma < 0 || title.substring(comma).contains("&")) {
            return title;
        }
        return title.substring(0, comma);
    }
}
