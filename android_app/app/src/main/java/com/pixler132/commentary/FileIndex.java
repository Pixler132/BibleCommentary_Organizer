package com.pixler132.commentary;

import android.content.Context;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

/**
 * The sha256 of each file on the card, so the updater hashes a file once, not on every run (ADR-0014).
 * An entry counts only while the file's size and modification time are the ones recorded with it.
 * Kept in internal storage (card_files.tsv), one line per file: path, size, mtime, sha256.
 */
final class FileIndex {
    private record Stamp(long size, long modified, String sha256) {}

    private final File file;
    private final Map<String, Stamp> stamps = new HashMap<>();
    private boolean changed;

    private FileIndex(File file) {
        this.file = file;
    }

    static FileIndex load(Context context) throws IOException {
        FileIndex index = new FileIndex(new File(context.getFilesDir(), "card_files.tsv"));
        if (index.file.isFile()) {
            String text = new String(Files.readAllBytes(index.file.toPath()), StandardCharsets.UTF_8);
            for (String line : text.split("\n")) {
                String[] field = line.split("\t");
                if (field.length == 4) {
                    index.stamps.put(field[0], new Stamp(Long.parseLong(field[1]), Long.parseLong(field[2]), field[3]));
                }
            }
        }
        return index;
    }

    /** The recorded sha256, or null when there is none or the file changed since. */
    String sha256(String path, File onCard) {
        Stamp stamp = stamps.get(path);
        return stamp != null && stamp.size() == onCard.length() && stamp.modified() == onCard.lastModified()
                ? stamp.sha256() : null;
    }

    void put(String path, File onCard, String sha256) {
        stamps.put(path, new Stamp(onCard.length(), onCard.lastModified(), sha256));
        changed = true;
    }

    /** Written to a temporary file and renamed, so a crash can't leave half an index. */
    void save() throws IOException {
        if (!changed) {
            return;
        }
        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, Stamp> entry : stamps.entrySet()) {
            Stamp s = entry.getValue();
            text.append(entry.getKey()).append('\t').append(s.size()).append('\t').append(s.modified())
                    .append('\t').append(s.sha256()).append('\n');
        }
        File temporary = new File(file.getPath() + ".tmp");
        Files.write(temporary.toPath(), text.toString().getBytes(StandardCharsets.UTF_8));
        if (!temporary.renameTo(file)) {
            throw new IOException("could not save " + file);
        }
        changed = false;
    }
}
