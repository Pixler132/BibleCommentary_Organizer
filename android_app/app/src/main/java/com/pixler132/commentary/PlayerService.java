package com.pixler132.commentary;

import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.List;

/**
 * The player (ADR-0012): ExoPlayer in a MediaSessionService, so it goes on with the screen off and shows
 * the usual media notification. Its playlist is the queue (ADR-0013). The screens control it through a
 * MediaController (PlayerBar).
 */
public class PlayerService extends MediaSessionService {
    private MediaSession session;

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
        session.getPlayer().release();
        session.release();
        session = null;
        super.onDestroy();
    }
}
