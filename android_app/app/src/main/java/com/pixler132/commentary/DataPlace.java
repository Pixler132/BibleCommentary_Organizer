package com.pixler132.commentary;

import android.content.Context;
import android.os.Environment;

import java.io.File;

/**
 * The one place that decides where the app's data lives (ADR-0012).
 *
 * The audio and commentaries.db are in the app's own folder on the SD card: the removable entry of
 * getExternalFilesDirs (/storage/<card id>/Android/data/com.pixler132.commentary/files). Asking for it is
 * what makes Android create that folder. No storage permission is needed. When no card is mounted there
 * is no bulk folder, and the app says the card is missing.
 * The user's own data (queue, bookmarks) stays in internal storage, in getFilesDir().
 */
public final class DataPlace {
    private DataPlace() {}

    /** The audio and commentaries.db, on the SD card; null when no card is mounted. */
    public static File bulkFolder(Context context) {
        for (File folder : context.getExternalFilesDirs(null)) {
            // An entry is null while its volume is unavailable.
            if (folder != null && Environment.isExternalStorageRemovable(folder)
                    && Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState(folder))) {
                return folder;
            }
        }
        return null;
    }

    /** commentaries.db, or null when no card is mounted. */
    public static File database(Context context) {
        File folder = bulkFolder(context);
        return folder == null ? null : new File(folder, "commentaries.db");
    }
}
