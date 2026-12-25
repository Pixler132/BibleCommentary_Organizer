package com.pixler132.commentary;

import android.content.Context;

import java.io.File;

/**
 * The one place that decides where the app's data lives (ADR-0012).
 *
 * While the app is being built, the data is in the app's own folder on internal storage
 * (/sdcard/Android/data/com.pixler132.commentary/files), where adb can push the database without root.
 * At the end the bulk moves to the SD card: change {@link #bulkFolder} to the removable entry of
 * getExternalFilesDirs. No storage permission is needed for either.
 * The user's own data (queue, bookmarks) stays in internal storage, in getFilesDir().
 */
public final class DataPlace {
    private DataPlace() {}

    /** The audio and commentaries.db. */
    public static File bulkFolder(Context context) {
        return context.getExternalFilesDir(null);
    }

    public static File database(Context context) {
        return new File(bulkFolder(context), "commentaries.db");
    }
}
