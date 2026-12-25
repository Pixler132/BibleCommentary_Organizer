package com.pixler132.commentary;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Brings the SD card up to date with what the PC's sync server lists (ADR-0012 chunk 5, ADR-0014).
 *
 * The person presses Update. One run: find the PC, read its manifest, see which chapters the card lacks
 * (size, then sha256 through {@link FileIndex}), and fetch them one chapter at a time, the database first.
 * A chapter is all or nothing, as the renderer makes chapters on the PC (owner, 2026-12-25): whatever is
 * left of a chapter that isn't complete is deleted, and the chapter is downloaded again from the start
 * until both files' sha256 match. Each file is written as .part and renamed once it checks out; the .opus
 * comes before the .json, so the app sees the chapter only when both are in.
 * A new commentaries.db is saved as commentaries.db.new and used from the next start ({@link Library#open}).
 */
public final class Updater {
    public interface Listener {
        void changed();
    }

    /** One file the manifest lists. */
    private record Item(String path, long size, String sha256) {}

    /** What is fetched as a whole: the database, or one chapter's .opus and .json. */
    private record Unit(String name, List<Item> files) {
        long bytes() {
            long total = 0;
            for (Item item : files) {
                total += item.size();
            }
            return total;
        }
    }

    static final String DATABASE_PATH = "database/commentaries.db";  // as the manifest names it
    static final String NEW_DATABASE = "commentaries.db.new";
    private static final int BLOCK = 1 << 16;
    private static final int TRIES = 3;
    private static Updater instance;

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private volatile boolean running, cancelled;
    private volatile String status = "Press Update to fetch new chapters from the PC.";
    private long lastShown;

    private Updater(Context context) {
        this.context = context;
    }

    public static synchronized Updater get(Context context) {
        if (instance == null) {
            instance = new Updater(context.getApplicationContext());
        }
        return instance;
    }

    public boolean running() {
        return running;
    }

    public String status() {
        return status;
    }

    public void addListener(Listener listener) {
        listeners.add(listener);
    }

    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        cancelled = false;
        show("Starting...", true);
        worker.execute(this::run);
    }

    public void stop() {
        cancelled = true;
    }

    private void run() {
        PowerManager.WakeLock wake = context.getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "commentary:updater");
        wake.acquire(4 * 60 * 60 * 1000L);
        try {
            show(work(), true);
        } catch (Stopped e) {
            show("Stopped. The chapter that was coming in was removed; press Update to go on.", true);
        } catch (Exception e) {
            show("Stopped by an error: " + e.getMessage() + "\nThe chapter that was coming in was removed; "
                    + "press Update to try again.", true);
        } finally {
            wake.release();
            running = false;
            show(status, true);
        }
    }

    private String work() throws Exception {
        File folder = DataPlace.bulkFolder(context);
        if (folder == null) {
            return "The SD card is missing.";
        }
        show("Looking for the PC on the home Wi-Fi, then reading its list of chapters.\n"
                + "Just after the PC's server starts, the list takes some minutes.", true);
        PcFinder.Found pc = PcFinder.find(context, Settings.address(context));
        if (pc == null) {
            return "The PC was not found. Is the sync server running? If it is, type its address below.";
        }
        JSONObject manifest = new JSONObject(new String(pc.manifest(), StandardCharsets.UTF_8));
        Set<String> chosen = Settings.commentaries(context);

        List<Unit> units = new ArrayList<>();
        JSONObject database = manifest.getJSONObject("database");
        units.add(new Unit("the database",
                List.of(new Item(DATABASE_PATH, database.getLong("size"), database.getString("sha256")))));
        JSONArray chapters = manifest.getJSONArray("chapters");
        for (int i = 0; i < chapters.length(); i++) {
            JSONObject chapter = chapters.getJSONObject(i);
            if (chosen != null && !chosen.contains(chapter.getString("commentary"))) {
                continue;
            }
            List<Item> files = new ArrayList<>();
            for (String kind : new String[] {"audio", "sentences"}) {   // .opus first, then .json
                JSONObject file = chapter.getJSONObject(kind);
                files.add(new Item(file.getString("path"), file.getLong("size"), file.getString("sha256")));
            }
            units.add(new Unit(String.format(Locale.ROOT, "%s %s %d", chapter.getString("commentary"),
                    chapter.getString("book"), chapter.getInt("chapter")), files));
        }

        FileIndex index = FileIndex.load(context);
        try {
            List<Unit> missing = new ArrayList<>();
            long missingBytes = 0;
            for (int i = 0; i < units.size(); i++) {
                checkCancelled();
                show(String.format(Locale.ROOT, "Comparing the card with the PC (%s): %d of %d",
                        pc.address(), i + 1, units.size()), false);
                Unit unit = units.get(i);
                if (!complete(folder, index, unit)) {
                    missing.add(unit);
                    missingBytes += unit.bytes();
                }
                if (i % 100 == 0) {
                    index.save();
                }
            }
            long done = 0;
            boolean newDatabase = false;
            for (int i = 0; i < missing.size(); i++) {
                Unit unit = missing.get(i);
                newDatabase |= unit.files().get(0).path().equals(DATABASE_PATH)
                        && target(folder, unit.files().get(0)).getName().equals(NEW_DATABASE);
                fetch(pc.address(), folder, index, unit, i + 1, missing.size(), done, missingBytes);
                done += unit.bytes();
                index.save();
            }
            String when = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new java.util.Date());
            int chapterCount = units.size() - 1;
            String all = chapterCount == 0 ? "The PC has no audio yet for the commentaries chosen."
                    : chapterCount == 1 ? "The one chapter the PC has for the commentaries chosen is on the card."
                    : "All " + chapterCount + " chapters the PC has for the commentaries chosen are on the card.";
            String result = missing.isEmpty()
                    ? String.format(Locale.ROOT, "Up to date at %s. %s", when, all)
                    : String.format(Locale.ROOT, "Done at %s: %d fetched (%s). %s",
                            when, missing.size(), megabytes(missingBytes), all);
            return newDatabase ? result + "\n\nA new database was downloaded. It is used the next time the app starts."
                    : result;
        } finally {
            index.save();
        }
    }

    /** Where an item goes on the card. A new database waits beside the open one until the next start. */
    private static File target(File folder, Item item) {
        if (item.path().equals(DATABASE_PATH)) {
            File current = new File(folder, "commentaries.db");
            return current.isFile() ? new File(folder, NEW_DATABASE) : current;
        }
        return new File(folder, item.path());
    }

    /** True when every file of the unit is on the card with the manifest's size and sha256. */
    private boolean complete(File folder, FileIndex index, Unit unit) throws IOException, Stopped {
        for (Item item : unit.files()) {
            if (!have(folder, index, item)) {
                return false;
            }
        }
        return true;
    }

    private boolean have(File folder, FileIndex index, Item item) throws IOException, Stopped {
        List<File> candidates = new ArrayList<>();
        if (item.path().equals(DATABASE_PATH)) {   // the open database, or the one waiting for the next start
            candidates.add(new File(folder, NEW_DATABASE));
            candidates.add(new File(folder, "commentaries.db"));
        } else {
            candidates.add(new File(folder, item.path()));
        }
        for (File file : candidates) {
            if (!file.isFile() || file.length() != item.size()) {
                continue;
            }
            String key = relative(folder, file);
            String sha = index.sha256(key, file);
            if (sha == null) {
                sha = hash(file);
                index.put(key, file, sha);
            }
            if (sha.equals(item.sha256())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Fetches a unit whole. Before each try, and when stopped or failing, what is there of the unit is
     * deleted, so a chapter is never left half in. Tries again after a bad download, up to TRIES times.
     */
    private void fetch(String address, File folder, FileIndex index, Unit unit, int number, int count,
                       long doneBefore, long totalBytes) throws IOException, Stopped {
        for (int attempt = 1; ; attempt++) {
            clear(folder, unit);
            try {
                long done = doneBefore;
                for (Item item : unit.files()) {
                    download(address, folder, index, item, unit, number, count, done, totalBytes, attempt);
                    done += item.size();
                }
                return;
            } catch (IOException e) {
                clear(folder, unit);
                if (attempt == TRIES) {
                    throw new IOException(unit.name() + ": " + e.getMessage() + " (tried " + TRIES + " times)");
                }
            } catch (Stopped e) {
                clear(folder, unit);
                throw e;
            }
        }
    }

    /** Deletes a unit's files and .part files. The open database is left alone: only a waiting one goes. */
    private static void clear(File folder, Unit unit) {
        for (Item item : unit.files()) {
            File target = target(folder, item);
            new File(target.getPath() + ".part").delete();
            if (!target.getName().equals("commentaries.db")) {
                target.delete();
            }
        }
    }

    private void download(String address, File folder, FileIndex index, Item item, Unit unit, int number,
                          int count, long doneBefore, long totalBytes, int attempt) throws IOException, Stopped {
        File target = target(folder, item);
        File part = new File(target.getPath() + ".part");
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("could not make " + parent);
        }
        MessageDigest digest = sha256();
        HttpURLConnection http = (HttpURLConnection) new URL(address + "/files/" + item.path()).openConnection();
        http.setConnectTimeout(5000);
        http.setReadTimeout(30000);
        long have = 0;
        try {
            if (http.getResponseCode() != 200) {
                throw new IOException("HTTP " + http.getResponseCode() + " for " + item.path());
            }
            byte[] buffer = new byte[BLOCK];
            try (InputStream in = http.getInputStream(); OutputStream out = new FileOutputStream(part)) {
                int n;
                while ((n = in.read(buffer)) > 0) {
                    checkCancelled();
                    out.write(buffer, 0, n);
                    digest.update(buffer, 0, n);
                    have += n;
                    show(String.format(Locale.ROOT, "Fetching %d of %d (%s of %s):\n%s%s", number, count,
                            megabytes(doneBefore + have), megabytes(totalBytes), unit.name(),
                            attempt > 1 ? " (try " + attempt + ")" : ""), false);
                }
            }
        } finally {
            http.disconnect();
        }
        if (part.length() != item.size()) {
            throw new IOException("wrong size for " + item.path() + ": " + part.length() + " bytes, not " + item.size());
        }
        String sha = hex(digest.digest());
        if (!sha.equals(item.sha256())) {
            throw new IOException("sha256 does not match for " + item.path());
        }
        if (!part.renameTo(target) && !(target.delete() && part.renameTo(target))) {
            throw new IOException("could not rename " + part);
        }
        index.put(relative(folder, target), target, sha);
    }

    private String hash(File file) throws IOException, Stopped {
        MessageDigest digest = sha256();
        byte[] buffer = new byte[BLOCK];
        try (InputStream in = new FileInputStream(file)) {
            int n;
            while ((n = in.read(buffer)) > 0) {
                checkCancelled();
                digest.update(buffer, 0, n);
            }
        }
        return hex(digest.digest());
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder text = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            text.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
        }
        return text.toString();
    }

    private static String relative(File folder, File file) {
        return file.getPath().substring(folder.getPath().length() + 1);
    }

    static String megabytes(long bytes) {
        return bytes >= 1_000_000_000 ? String.format(Locale.ROOT, "%.2f GB", bytes / 1e9)
                : String.format(Locale.ROOT, "%.1f MB", bytes / 1e6);
    }

    private void checkCancelled() throws Stopped {
        if (cancelled) {
            throw new Stopped();
        }
    }

    /** Sets the status line; listeners hear of it at most every 250 ms unless now is true. */
    private void show(String text, boolean now) {
        status = text;
        long time = System.currentTimeMillis();
        synchronized (this) {
            if (!now && time - lastShown < 250) {
                return;
            }
            lastShown = time;
        }
        main.post(() -> {
            for (Listener listener : listeners) {
                listener.changed();
            }
        });
    }

    private static final class Stopped extends Exception {}
}
