package com.pixler132.commentary;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/**
 * The updater's settings, in SharedPreferences until user.db exists (chunk 6; ADR-0014):
 * the PC's typed address and which commentaries to download.
 */
final class Settings {
    private static final String FILE = "settings", ADDRESS = "pc_address", COMMENTARIES = "commentaries",
            LAST_GOOD = "pc_last_good";

    private Settings() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** What the person typed, e.g. 192.168.1.8 or 192.168.1.8:8765; "" when nothing. */
    static String address(Context context) {
        return prefs(context).getString(ADDRESS, "");
    }

    static void setAddress(Context context, String address) {
        prefs(context).edit().putString(ADDRESS, address.trim()).apply();
    }

    /** The last address that answered, e.g. http://192.168.1.8:8765; "" when none yet. Not shown: PcFinder
     *  tries it after what it discovers, for when mDNS comes back empty. */
    static String lastGood(Context context) {
        return prefs(context).getString(LAST_GOOD, "");
    }

    static void setLastGood(Context context, String address) {
        prefs(context).edit().putString(LAST_GOOD, address).apply();
    }

    /** The commentary codes to download, or null for all of them (the default). */
    static Set<String> commentaries(Context context) {
        Set<String> codes = prefs(context).getStringSet(COMMENTARIES, null);
        return codes == null ? null : new HashSet<>(codes);
    }

    static void setCommentaries(Context context, Set<String> codes) {
        prefs(context).edit().putStringSet(COMMENTARIES, codes == null ? null : new HashSet<>(codes)).apply();
    }
}
