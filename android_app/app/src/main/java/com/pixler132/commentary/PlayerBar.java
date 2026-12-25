package com.pixler132.commentary;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * The player along the bottom of the screen (ADR-0012): what is playing, play/pause, a seek bar and the
 * time, as the desktop's player row (commentary_app/window.py). It talks to PlayerService through a
 * MediaController, connected while the screen is started.
 */
public class PlayerBar extends LinearLayout {
    /** Told about the position several times a second while connected, so the screen can follow it. */
    public interface Follower {
        void follow(Player player);
    }

    private static final int TICK_MS = 200;

    private final TextView title, time;
    private final ImageButton play;
    private final Button queue;
    private final ImageButton badge;
    private final Updater.Listener updates = this::showBadge;
    private final SeekBar seek;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::tick;
    private ListenableFuture<MediaController> future;
    private MediaController controller;
    private Follower follower;
    private Consumer<MediaController> onConnected;
    private boolean dragging;

    public PlayerBar(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setPadding(dp(12), dp(4), dp(12), dp(4));

        title = new TextView(context);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setPadding(dp(4), 0, dp(4), 0);
        addView(title);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        play = new ImageButton(context);
        play.setBackground(null);
        play.setContentDescription(context.getString(R.string.play));
        play.setOnClickListener(view -> playOrPause());
        row.addView(play, new LayoutParams(dp(48), dp(48)));
        seek = new SeekBar(context);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                if (fromUser && controller != null) {
                    time.setText(clock(value) + " / " + clock(controller.getDuration()));
                }
            }

            @Override public void onStartTrackingTouch(SeekBar bar) { dragging = true; }

            // A tap on the bar moves the sound; a drag moves it when let go, as on the desktop.
            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                dragging = false;
                if (controller != null) {
                    controller.seekTo(bar.getProgress());
                }
            }
        });
        row.addView(seek, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        time = new TextView(context);
        time.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        time.setFontFeatureSettings("tnum");  // the digits keep their width as they change
        row.addView(time);
        badge = new ImageButton(context);   // the yellow "!": an update is ready (ADR-0017)
        badge.setBackground(null);
        badge.setImageDrawable(new UpdateBadge(dp(28)));
        badge.setContentDescription(context.getString(R.string.updates));
        badge.setOnClickListener(view -> UpdateNow.start(context));   // updates at once (owner)
        badge.setVisibility(GONE);
        row.addView(badge, new LayoutParams(dp(44), dp(44)));
        Button more = new Button(context);   // "Add more": book, then chapter (ADR-0016)
        more.setAllCaps(false);
        more.setText(R.string.add_more);
        more.setOnClickListener(view -> context.startActivity(new Intent(context, BooksActivity.class)
                .putExtra(BooksActivity.PICK, true)));
        LayoutParams moreSpace = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        moreSpace.setMarginStart(dp(8));
        row.addView(more, moreSpace);
        queue = new Button(context);
        queue.setAllCaps(false);
        queue.setOnClickListener(view -> context.startActivity(new Intent(context, QueueActivity.class)));
        LayoutParams queueSpace = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        queueSpace.setMarginStart(dp(8));
        row.addView(queue, queueSpace);
        addView(row);
        show();
    }

    private void showBadge() {
        Updater updater = Updater.get(getContext());
        badge.setVisibility(updater.available() != null && !updater.running() ? VISIBLE : GONE);
    }

    public void setFollower(Follower follower) {
        this.follower = follower;
    }

    /** The queue screen hides the bar's own button that opens it. */
    public void setQueueButton(boolean shown) {
        queue.setVisibility(shown ? VISIBLE : GONE);
    }

    /** Run once each time the controller connects. */
    public void setOnConnected(Consumer<MediaController> onConnected) {
        this.onConnected = onConnected;
    }

    /** The controller, or null until it has connected. */
    public MediaController controller() {
        return controller;
    }

    /** Call from the activity's onStart. */
    public void connect() {
        Context context = getContext();
        Updater.get(context).addListener(updates);
        showBadge();
        future = new MediaController.Builder(context,
                new SessionToken(context, new ComponentName(context, PlayerService.class))).buildAsync();
        future.addListener(() -> {
            try {
                controller = future.get();
            } catch (Exception e) {  // the service couldn't be reached: the bar stays empty
                return;
            }
            controller.addListener(new Player.Listener() {
                @Override
                public void onEvents(Player player, Player.Events events) {
                    show();
                }
            });
            show();
            if (onConnected != null) {
                onConnected.accept(controller);
            }
            tick();
        }, MoreExecutors.directExecutor());
    }

    /** Call from the activity's onStop: playback goes on in the service. */
    public void disconnect() {
        Updater.get(getContext()).removeListener(updates);
        handler.removeCallbacks(tick);
        MediaController.releaseFuture(future);
        future = null;
        controller = null;
    }

    private void playOrPause() {
        if (controller == null || controller.getMediaItemCount() == 0) {
            return;
        }
        if (controller.isPlaying()) {
            controller.pause();
        } else {
            if (controller.getPlaybackState() == Player.STATE_IDLE) {
                controller.prepare();
            } else if (controller.getPlaybackState() == Player.STATE_ENDED) {
                controller.seekToDefaultPosition();
            }
            controller.play();
        }
    }

    private void tick() {
        handler.removeCallbacks(tick);
        if (controller == null) {
            return;
        }
        showTime();
        if (follower != null) {
            follower.follow(controller);
        }
        handler.postDelayed(tick, TICK_MS);
    }

    /** Title, button and enabled state, after anything about the player changed. */
    private void show() {
        boolean playing = controller != null && controller.isPlaying();
        play.setImageResource(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);
        play.setContentDescription(getContext().getString(playing ? R.string.pause : R.string.play));
        int count = controller == null ? 0 : controller.getMediaItemCount();
        queue.setText(getContext().getString(R.string.queue_button, count));
        MediaItem item = controller == null ? null : controller.getCurrentMediaItem();
        boolean loaded = item != null;
        play.setEnabled(loaded);
        seek.setEnabled(loaded);
        if (loaded) {
            MediaMetadata about = item.mediaMetadata;
            title.setText(about.artist + " \u00b7 " + about.title);
        } else {
            title.setText(R.string.nothing_playing);
        }
        showTime();
    }

    private void showTime() {
        if (controller == null || controller.getCurrentMediaItem() == null) {
            seek.setProgress(0);
            time.setText("");
            return;
        }
        long duration = controller.getDuration();
        if (duration <= 0) {  // not known until the file is opened
            time.setText(clock(controller.getCurrentPosition()));
            return;
        }
        if (!dragging) {
            seek.setMax((int) duration);
            seek.setProgress((int) controller.getCurrentPosition());
            time.setText(clock(controller.getCurrentPosition()) + " / " + clock(duration));
        }
    }

    /** As clock() on the desktop: 12:34, or 1:02:03 past an hour. */
    static String clock(long milliseconds) {
        long seconds = Math.max(milliseconds, 0) / 1000;
        long hours = seconds / 3600, minutes = seconds / 60 % 60;
        return hours > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds % 60)
                : String.format(Locale.ROOT, "%d:%02d", minutes, seconds % 60);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
