package com.pixler132.commentary;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;

import java.util.ArrayList;
import java.util.List;

/**
 * Puts a whole chapter in the queue: the ticked commentaries that have finished audio on it, in the order
 * chosen (ADR-0016). Used by the chooser's Read and by "Add more" (book, then chapter).
 */
final class QueueFill {
    private QueueFill() {}

    /** The queue item for one commentary's audio on a chapter. Its id is "commentary id/chapter id". */
    static MediaItem item(int commentaryId, String commentaryTitle, int chapterId, Library.Place place, ChapterAudio sound) {
        Uri file = Uri.fromFile(sound.sound);
        return new MediaItem.Builder()
                .setMediaId(commentaryId + "/" + chapterId)
                .setUri(file)
                .setRequestMetadata(new MediaItem.RequestMetadata.Builder().setMediaUri(file).build())
                .setMediaMetadata(new MediaMetadata.Builder()
                        .setTitle(place.bookName() + " " + place.chapter())
                        .setArtist(commentaryTitle)
                        .build())
                .build();
    }

    /** The chapter's items for the ticked commentaries, in the chosen order; those without audio are left out. */
    static List<MediaItem> items(Context context, SQLiteDatabase db, int chapterId) {
        Library.Place place = Library.place(db, chapterId);
        List<MediaItem> items = new ArrayList<>();
        if (place == null) {
            return items;
        }
        for (Library.Commentary commentary : Reading.sorted(Library.onChapter(db, chapterId))) {
            if (!Reading.ticked.contains(commentary.id())) {
                continue;
            }
            List<Integer> entryIds = new ArrayList<>();
            for (Library.Entry entry : Library.entries(db, chapterId, commentary.id())) {
                entryIds.add(entry.id());
            }
            ChapterAudio sound = ChapterAudio.find(context, commentary.code(), place.bookId(), place.bookCode(),
                    place.chapter(), entryIds);
            if (sound != null) {
                items.add(item(commentary.id(), commentary.title(), chapterId, place, sound));
            }
        }
        return items;
    }

    /**
     * Adds the items to the end of the queue, skipping any already in it. With play, playback moves to the
     * first of them and starts; without, what is playing keeps playing (ADR-0013). Returns how many were added.
     */
    static int add(MediaController controller, List<MediaItem> items, boolean play) {
        int first = -1, added = 0;
        for (MediaItem item : items) {
            int at = indexOf(controller, item.mediaId);
            if (at < 0) {
                at = controller.getMediaItemCount();
                controller.addMediaItem(item);
                added++;
            }
            if (first < 0) {
                first = at;
            }
        }
        boolean wasEmpty = controller.getMediaItemCount() == added;
        if (first >= 0 && (play || wasEmpty)) {
            controller.seekTo(first, 0);
            if (controller.getPlaybackState() == Player.STATE_IDLE) {
                controller.prepare();
            }
            controller.play();
        }
        return added;
    }

    static int indexOf(MediaController controller, String id) {
        for (int i = 0; i < controller.getMediaItemCount(); i++) {
            if (controller.getMediaItemAt(i).mediaId.equals(id)) {
                return i;
            }
        }
        return -1;
    }
}
