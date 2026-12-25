package com.pixler132.commentary;

import android.net.Uri;
import android.os.Bundle;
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
import androidx.media3.session.SessionCommand;
import androidx.media3.session.SessionCommands;
import androidx.media3.session.SessionResult;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * The player (ADR-0012): ExoPlayer in a MediaSessionService, so it goes on with the screen off and shows
 * the usual media notification. Its playlist is the queue (ADR-0013). The screens control it through a
 * MediaController (PlayerBar). The queue and the place in it are kept in user.db (ADR-0018): loaded when the
 * service starts, saved as they change and every 5 seconds while playing. There can be several queues
 * (ADR-0019); the screens switch, start and delete them with the custom commands below, so the service saves
 * the place of the queue it is leaving before it loads another.
 */
public class PlayerService extends MediaSessionService {
    /** Custom commands; the queue's id goes in the extra QUEUE_ID (switch and delete). */
    static final String SWITCH_QUEUE = "com.pixler132.commentary.SWITCH_QUEUE";
    static final String NEW_QUEUE = "com.pixler132.commentary.NEW_QUEUE";
    static final String DELETE_QUEUE = "com.pixler132.commentary.DELETE_QUEUE";
    static final String QUEUE_ID = "queue_id";
    private static final long SAVE_EVERY_MS = 5000;
    private MediaSession session;
    /** The queue the player holds; -1 while one is being deleted (nothing is saved then). */
    private long queueId = -1;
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

            @Override
            public MediaSession.ConnectionResult onConnect(MediaSession mediaSession,
                    MediaSession.ControllerInfo controller) {
                SessionCommands commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                        .add(new SessionCommand(SWITCH_QUEUE, Bundle.EMPTY))
                        .add(new SessionCommand(NEW_QUEUE, Bundle.EMPTY))
                        .add(new SessionCommand(DELETE_QUEUE, Bundle.EMPTY))
                        .build();
                return new MediaSession.ConnectionResult.AcceptedResultBuilder(mediaSession)
                        .setAvailableSessionCommands(commands).build();
            }

            @Override
            public ListenableFuture<SessionResult> onCustomCommand(MediaSession mediaSession,
                    MediaSession.ControllerInfo controller, SessionCommand command, Bundle args) {
                Player p = mediaSession.getPlayer();
                switch (command.customAction) {
                    case SWITCH_QUEUE -> switchTo(p, args.getLong(QUEUE_ID));
                    case NEW_QUEUE -> newQueue(p);
                    case DELETE_QUEUE -> delete(p, args.getLong(QUEUE_ID));
                    default -> {
                        return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED));
                    }
                }
                return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
            }
        }).build();
        UserDb db = UserDb.get(this);
        queueId = db.currentQueueId();
        db.deleteEmptyQueues(queueId);
        load(player, db.load(queueId));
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

    /** Leaves the current queue (its place saved) for another, paused at that one's place. */
    private void switchTo(Player player, long id) {
        if (id == queueId) {
            return;
        }
        player.pause();
        savePlace(player);
        UserDb db = UserDb.get(this);
        queueId = id;
        db.setCurrent(id);
        load(player, db.load(id));
        db.deleteEmptyQueues(id);
    }

    /** Keeps the current queue with its place and starts an empty one, unless the current one is empty. */
    private void newQueue(Player player) {
        if (player.getMediaItemCount() == 0) {
            return;
        }
        player.pause();
        savePlace(player);
        UserDb db = UserDb.get(this);
        queueId = db.newQueue();
        db.setCurrent(queueId);
        player.clearMediaItems();
    }

    /** Deletes a queue (the screens ask first). Deleting the current one stops it and loads the newest other. */
    private void delete(Player player, long id) {
        UserDb db = UserDb.get(this);
        if (id != queueId) {
            db.deleteQueue(id);
            return;
        }
        queueId = -1;   // nothing is saved into the queue being deleted
        player.stop();
        db.deleteQueue(id);
        long next = db.newestQueue();
        queueId = next >= 0 ? next : db.newQueue();
        db.setCurrent(queueId);
        load(player, db.load(queueId));
    }

    /** A kept queue into the player, paused at its place; items whose file is gone from the card are left out. */
    private void load(Player player, UserDb.Saved saved) {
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
            player.clearMediaItems();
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
        if (queueId < 0) {
            return;
        }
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
        UserDb.get(this).saveQueue(queueId, items);
    }

    private void savePlace(Player player) {
        if (queueId >= 0 && player.getMediaItemCount() > 0) {
            UserDb.get(this).savePlace(queueId, player.getCurrentMediaItemIndex(), player.getCurrentPosition());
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
