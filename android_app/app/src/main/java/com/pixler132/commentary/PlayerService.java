package com.pixler132.commentary;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * The player (ADR-0012): ExoPlayer in a MediaSessionService, so it goes on with the screen off and shows
 * the usual media notification. Its playlist is the queue (ADR-0013). The screens control it through a
 * MediaController (PlayerBar). The queue and the place in it are kept in user.db (ADR-0018): loaded when the
 * service starts, saved as they change and every 5 seconds while playing.
 */
public class PlayerService extends MediaSessionService {
    private static final long SAVE_EVERY_MS = 5000;
    private MediaSession session;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable saveTick = this::saveTick;

    @Override
    public void onCreate() {
        super.onCreate();
        ExoPlayer player = new ExoPlayer.Builder(this)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                        .build(), true)          // pause for calls and other apps' sound
                .setHandleAudioBecomingNoisy(true)  // pause when headphones come out
                .setWakeMode(C.WAKE_MODE_LOCAL)     // the files are local: keep the CPU awake, not Wi-Fi
                .build();
        session = new MediaSession.Builder(this, player).setCallback(new MediaSession.Callback() {
            /** The screens send each file in requestMetadata.mediaUri: put it back as the item's URI. */
            @Override
            public ListenableFuture<List<MediaItem>> onAddMediaItems(MediaSession mediaSession,
                    MediaSession.ControllerInfo controller, List<MediaItem> items) {
                List<MediaItem> playable = new ArrayList<>();
                for (MediaItem item : items) {
                    playable.add(item.localConfiguration != null || item.requestMetadata.mediaUri == null ? item
                            : item.buildUpon().setUri(item.requestMetadata.mediaUri).build());
                }
                return Futures.immediateFuture(playable);
            }
        }).build();
        restore(player);
        player.addListener(new Player.Listener() {
            @Override
            public void onEvents(Player p, Player.Events events) {
                if (events.contains(Player.EVENT_TIMELINE_CHANGED)) {
                    saveQueue(p);
                }
                if (events.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_POSITION_DISCONTINUITY)) {
                    savePlace(p);
                }
                if (events.contains(Player.EVENT_IS_PLAYING_CHANGED)) {
                    handler.removeCallbacks(saveTick);
                    if (p.isPlaying()) {
                        handler.postDelayed(saveTick, SAVE_EVERY_MS);
                    }
                }
            }
        });
    }

    /** The kept queue, paused at the kept place; items whose file is gone from the card are left out. */
    private void restore(Player player) {
        UserDb.Saved saved = UserDb.get(this).load();
        List<MediaItem> items = new ArrayList<>();
        int index = 0;
        long position = 0;
        for (int i = 0; i < saved.items().size(); i++) {
            UserDb.Item kept = saved.items().get(i);
            File file = new File(kept.file());
            if (!file.isFile()) {
                continue;
            }
            if (i == saved.index()) {
                index = items.size();
                position = saved.positionMs();
            } else if (i < saved.index()) {
                index = items.size() + 1;   // the saved one was dropped: start at the next that is left
            }
            Uri uri = Uri.fromFile(file);
            items.add(new MediaItem.Builder()
                    .setMediaId(kept.mediaId())
                    .setUri(uri)
                    .setRequestMetadata(new MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
                    .setMediaMetadata(new MediaMetadata.Builder()
                            .setTitle(kept.title()).setArtist(kept.artist()).build())
                    .build());
        }
        if (items.isEmpty()) {
            return;
        }
        if (index >= items.size()) {
            index = items.size() - 1;
            position = 0;
        }
        player.setMediaItems(items, index, position);
        player.prepare();   // paused, but the duration is known and Continue starts at once
    }

    private void saveQueue(Player player) {
        List<UserDb.Item> items = new ArrayList<>();
        for (int i = 0; i < player.getMediaItemCount(); i++) {
            MediaItem item = player.getMediaItemAt(i);
            Uri uri = item.localConfiguration != null ? item.localConfiguration.uri : item.requestMetadata.mediaUri;
            if (uri == null || uri.getPath() == null) {
                continue;
            }
            items.add(new UserDb.Item(item.mediaId, uri.getPath(),
                    String.valueOf(item.mediaMetadata.title), String.valueOf(item.mediaMetadata.artist)));
        }
        UserDb.get(this).saveQueue(items);
    }

    private void savePlace(Player player) {
        if (player.getMediaItemCount() > 0) {
            UserDb.get(this).savePlace(player.getCurrentMediaItemIndex(), player.getCurrentPosition());
        }
    }

    private void saveTick() {
        if (session != null) {
            Player player = session.getPlayer();
            savePlace(player);
            if (player.isPlaying()) {
                handler.postDelayed(saveTick, SAVE_EVERY_MS);
            }
        }
    }

    @Override
    public MediaSession onGetSession(MediaSession.ControllerInfo controller) {
        return session;
    }

    /** Swiping the app away while nothing plays ends the service; while playing it goes on. */
    @Override
    public void onTaskRemoved(android.content.Intent rootIntent) {
        Player player = session.getPlayer();
        if (!player.getPlayWhenReady() || player.getMediaItemCount() == 0) {
            stopSelf();
        }
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(saveTick);
        savePlace(session.getPlayer());
        session.getPlayer().release();
        session.release();
        session = null;
        super.onDestroy();
    }
}
