package com.pixler132.commentary;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * What the updater remembers, in SharedPreferences: the last address of the PC that answered. The typed address
 * and the choice of commentaries were dropped (owner, 2026-12-25): everything downloads, and the PC is found
 * by itself.
 */
final class Settings {
    private static final String FILE = "settings", LAST_GOOD = "pc_last_good";

    private Settings() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** The last address that answered, e.g. http://192.168.1.8:8765; "" when none yet. Not shown: PcFinder
     *  tries it after what it discovers, for when mDNS comes back empty. */
    static String lastGood(Context context) {
        return prefs(context).getString(LAST_GOOD, "");
    }

    static void setLastGood(Context context, String address) {
        prefs(context).edit().putString(LAST_GOOD, address).apply();
    }

}
