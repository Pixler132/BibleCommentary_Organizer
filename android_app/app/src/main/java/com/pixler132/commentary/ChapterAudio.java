package com.pixler132.commentary;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * One commentary's audio on one chapter, made by audio_render/ (ADR-0010), as commentary_app/audio.py
 * finds it on the desktop.
 *
 * The full test (the text's fingerprint) is done on the PC before a file is served (ADR-0012), so it is not
 * written again in Java. Here a chapter counts as having audio when its .json is there, the .opus has the
 * size the .json records, and the .json's comments are the database's entries in the same order (so the
 * sentences' comment numbers point at the right text). Anything else is treated as no audio.
 */
public final class ChapterAudio {
    public final File sound;
    /** Per sentence: its comment (place in the chapter), from and to (code points in the body), start (s). */
    final int[] comment, from, to;
    final double[] start;

    private ChapterAudio(File sound, int[] comment, int[] from, int[] to, double[] start) {
        this.sound = sound;
        this.comment = comment;
        this.from = from;
        this.to = to;
        this.start = start;
    }

    /** The .opus path, as the renderer and the PC's manifest lay it out: code/01-GEN/GEN-001.opus.
     *  Null when the card is missing. */
    static File soundFile(Context context, String commentaryCode, int bookId, String bookCode, int chapter) {
        File folder = DataPlace.bulkFolder(context);
        if (folder == null) {
            return null;
        }
        return new File(folder, String.format(Locale.ROOT, "audio/%s/%02d-%s/%s-%03d.opus",
                commentaryCode, bookId, bookCode, bookCode, chapter));
    }

    /** The finished audio, or null. entryIds: the chapter's entries for this commentary, in reading order. */
    public static ChapterAudio find(Context context, String commentaryCode, int bookId, String bookCode,
                                    int chapter, List<Integer> entryIds) {
        if (entryIds.isEmpty()) {
            return null;
        }
        File sound = soundFile(context, commentaryCode, bookId, bookCode, chapter);
        if (sound == null) {
            return null;
        }
        String name = sound.getName();
        File record = new File(sound.getParentFile(), name.substring(0, name.length() - 5) + ".json");
        try {
            JSONObject json = new JSONObject(new String(Files.readAllBytes(record.toPath()), StandardCharsets.UTF_8));
            if (sound.length() != json.getLong("audio_bytes")) {
                return null;
            }
            JSONArray comments = json.getJSONArray("comments");
            if (comments.length() != entryIds.size()) {
                return null;
            }
            for (int i = 0; i < comments.length(); i++) {
                if (comments.getJSONObject(i).getInt("entry_id") != entryIds.get(i)) {
                    return null;
                }
            }
            JSONArray sentences = json.getJSONArray("sentences");
            int n = sentences.length();
            int[] comment = new int[n], from = new int[n], to = new int[n];
            double[] start = new double[n];
            for (int i = 0; i < n; i++) {
                JSONObject s = sentences.getJSONObject(i);
                comment[i] = s.getInt("comment");
                from[i] = s.getInt("from");
                to[i] = s.getInt("to");
                start[i] = s.getDouble("start");
            }
            return new ChapterAudio(sound, comment, from, to, start);
        } catch (IOException | JSONException e) {
            return null;
        }
    }

    /** The sentence being spoken, or the last one during the pause after it; -1 before the first. */
    int sentenceAt(double seconds) {
        int index = Arrays.binarySearch(start, seconds);
        // bisect_right - 1, as ChapterAudio.sentence_at on the desktop
        if (index >= 0) {
            while (index + 1 < start.length && start[index + 1] == seconds) index++;
            return index;
        }
        return -index - 2;
    }

    /**
     * The sentence of a comment that holds a place in its body (a code point offset), or, in a gap between
     * sentences, the next one; after the last, the last; -1 when the comment has no sentences.
     */
    int sentenceFor(int commentIndex, int codePoint) {
        int next = -1, before = -1;
        for (int i = 0; i < start.length; i++) {
            if (comment[i] != commentIndex) {
                continue;
            }
            if (from[i] <= codePoint && codePoint <= to[i]) {
                return i;
            }
            if (from[i] > codePoint) {
                next = i;
                break;
            }
            before = i;
        }
        return next >= 0 ? next : before;
    }
}
