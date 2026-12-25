package com.pixler132.commentary;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionCommand;
import androidx.media3.session.SessionResult;

import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.util.List;

/**
 * The first screen (ADR-0018): "Continue listening" with the last audio and its place, the next items of the
 * queue, the other queues (ADR-0019), and the way into the books. The queues are kept by PlayerService in
 * user.db; this screen switches, starts and deletes them through its custom commands.
 */
public class HomeActivity extends Activity {
    private static final int UP_NEXT = 4;
    private static final int UPDATE_NOW = 1, UPDATES = 2;

    private PlayerBar bar;
    private TextView commentary, chapter, time, empty;
    private LinearLayout card, upNext;
    private TextView upNextHeading;
    private Button go, read, queue, newQueue;
    private ImageButton deleteCurrent;
    private LinearLayout others;
    private TextView othersHeading;
    private final Updater.Listener badge = this::invalidateOptionsMenu;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Library.open(this) == null) {   // no card or no database yet: say so, as the book list did
            TextView message = text(18, false);
            File file = DataPlace.database(this);
            message.setText(file == null ? getString(R.string.no_card)
                    : getString(R.string.no_database, file.getPath()));
            message.setGravity(Gravity.CENTER);
            message.setFitsSystemWindows(true);
            setContentView(message);
            return;
        }

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        column.setPadding(pad, pad, pad, pad);

        column.addView(heading(R.string.home_continue_heading));
        card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(18), dp(20), dp(18));
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(14));
        shape.setColor(0x22808080);   // a faint panel in light and dark mode alike
        card.setBackground(shape);
        commentary = text(17, false);
        chapter = text(30, true);
        time = text(17, false);
        time.setFontFeatureSettings("tnum");
        card.addView(commentary);
        card.addView(chapter);
        card.addView(time);
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(14), 0, 0);
        go = button(R.string.home_continue, 20);
        go.setOnClickListener(v -> continueOrPause());
        buttons.addView(go, new LinearLayout.LayoutParams(0, dp(64), 1));
        read = button(R.string.home_read, 18);
        read.setOnClickListener(v -> readAlong());
        LinearLayout.LayoutParams readSpace = new LinearLayout.LayoutParams(0, dp(64), 1);
        readSpace.setMarginStart(dp(12));
        buttons.addView(read, readSpace);
        card.addView(buttons);
        column.addView(card);
        empty = text(18, false);
        empty.setText(R.string.home_empty);
        empty.setPadding(0, dp(8), 0, dp(8));
        column.addView(empty);

        upNextHeading = heading(R.string.home_up_next);
        column.addView(upNextHeading);
        upNext = new LinearLayout(this);
        upNext.setOrientation(LinearLayout.VERTICAL);
        column.addView(upNext);
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        queue = button(0, 17);
        queue.setOnClickListener(v -> startActivity(new Intent(this, QueueActivity.class)));
        actions.addView(queue);
        newQueue = button(R.string.new_queue, 17);
        newQueue.setOnClickListener(v -> command(PlayerService.NEW_QUEUE, -1));
        LinearLayout.LayoutParams newSpace = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        newSpace.setMarginStart(dp(12));
        actions.addView(newQueue, newSpace);
        deleteCurrent = trash();
        deleteCurrent.setOnClickListener(v -> confirmDeleteCurrent());
        LinearLayout.LayoutParams trashSpace = new LinearLayout.LayoutParams(dp(48), dp(48));
        trashSpace.setMarginStart(dp(12));
        actions.addView(deleteCurrent, trashSpace);
        column.addView(actions);

        othersHeading = heading(R.string.other_queues);
        column.addView(othersHeading);
        others = new LinearLayout(this);
        others.setOrientation(LinearLayout.VERTICAL);
        column.addView(others);

        Button browse = button(R.string.home_browse, 20);
        browse.setOnClickListener(v -> startActivity(new Intent(this, BooksActivity.class)));
        LinearLayout.LayoutParams browseSpace = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64));
        browseSpace.topMargin = dp(28);
        column.addView(browse, browseSpace);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(column);
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setFitsSystemWindows(true);
        screen.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        bar = new PlayerBar(this);
        bar.setFollower(player -> show());   // several times a second: the time and the button follow
        bar.setOnConnected(controller -> {
            show();
            showOthers();
        });
        screen.addView(bar);
        setContentView(screen);
        show();
        if (state == null) {
            Updater.get(this).checkQuietly();   // once as the app opens: the yellow "!" if the PC has something new
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (bar != null) {
            upNext.setTag(null);   // the queue may have been reordered on another screen
            bar.connect();
        }
        Updater updater = Updater.get(this);
        updater.addListener(badge);
        invalidateOptionsMenu();
    }

    @Override
    protected void onStop() {
        Updater.get(this).removeListener(badge);
        if (bar != null) {
            bar.disconnect();
        }
        super.onStop();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // The yellow "!" updates at once (owner, 2026-12-25); "Updates" opens the page with the settings.
        Updater updater = Updater.get(this);
        if (updater.available() != null && !updater.running()) {
            MenuItem now = menu.add(Menu.NONE, UPDATE_NOW, Menu.NONE, R.string.update_check);
            now.setIcon(new UpdateBadge(dp(24)));
            now.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        }
        menu.add(Menu.NONE, UPDATES, Menu.NONE, R.string.updates).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == UPDATE_NOW) {
            UpdateNow.start(this);
        } else {
            startActivity(new Intent(this, UpdateActivity.class));
        }
        return true;
    }

    /** The card, the buttons and "Up next", from the player as it is now. */
    private void show() {
        if (bar == null) {
            return;
        }
        MediaController controller = bar.controller();
        int count = controller == null ? 0 : controller.getMediaItemCount();
        MediaItem item = controller == null ? null : controller.getCurrentMediaItem();
        boolean loaded = item != null;
        card.setVisibility(loaded ? LinearLayout.VISIBLE : LinearLayout.GONE);
        empty.setVisibility(loaded || controller == null ? LinearLayout.GONE : LinearLayout.VISIBLE);
        if (loaded) {
            commentary.setText(item.mediaMetadata.artist);
            chapter.setText(item.mediaMetadata.title);
            long duration = controller.getDuration();
            String at = PlayerBar.clock(controller.getCurrentPosition());
            time.setText(duration > 0 ? getString(R.string.home_time, at, PlayerBar.clock(duration)) : at);
            go.setText(controller.isPlaying() ? R.string.home_pause : R.string.home_continue);
            read.setEnabled(item.mediaId.contains("/"));
        }

        int current = loaded ? controller.getCurrentMediaItemIndex() : -1;
        int next = Math.max(0, count - current - 1);
        upNextHeading.setVisibility(next > 0 ? LinearLayout.VISIBLE : LinearLayout.GONE);
        upNext.setVisibility(next > 0 ? LinearLayout.VISIBLE : LinearLayout.GONE);
        if (upNext.getTag() == null || !upNext.getTag().equals(count + "/" + current)) {
            upNext.setTag(count + "/" + current);   // rebuild only when the queue or the item changes
            upNext.removeAllViews();
            for (int i = current + 1; i < count && i <= current + UP_NEXT; i++) {
                MediaItem later = controller.getMediaItemAt(i);
                TextView row = text(18, false);
                row.setText(later.mediaMetadata.artist + " \u00b7 " + later.mediaMetadata.title);
                row.setPadding(0, dp(8), 0, dp(8));
                int index = i;
                row.setOnClickListener(v -> playAt(index));
                upNext.addView(row);
            }
            if (next > UP_NEXT) {
                TextView more = text(16, false);
                more.setText(getString(R.string.home_more, next - UP_NEXT));
                more.setPadding(0, dp(4), 0, dp(4));
                upNext.addView(more);
            }
        }
        queue.setText(getString(R.string.queue_button, count));
        queue.setVisibility(count > 0 ? LinearLayout.VISIBLE : LinearLayout.GONE);
        newQueue.setVisibility(count > 0 ? LinearLayout.VISIBLE : LinearLayout.GONE);
        deleteCurrent.setVisibility(count > 0 ? LinearLayout.VISIBLE : LinearLayout.GONE);
    }

    /** "Other queues": a row each with its name and place, tap to switch to it, the trash to delete it. */
    private void showOthers() {
        UserDb db = UserDb.get(this);
        List<UserDb.Saved> list = db.otherQueues(db.currentQueueId());
        othersHeading.setVisibility(list.isEmpty() ? LinearLayout.GONE : LinearLayout.VISIBLE);
        others.removeAllViews();
        for (UserDb.Saved saved : list) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout words = new LinearLayout(this);
            words.setOrientation(LinearLayout.VERTICAL);
            words.setPadding(0, dp(8), 0, dp(8));
            TextView name = text(18, false);
            name.setText(UserDb.name(saved.items()));
            words.addView(name);
            TextView where = text(15, false);
            where.setText(placeOf(saved));
            words.addView(where);
            words.setOnClickListener(v -> command(PlayerService.SWITCH_QUEUE, saved.id()));
            row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            ImageButton bin = trash();
            bin.setOnClickListener(v -> confirmDelete(saved.id(), UserDb.name(saved.items()), placeOf(saved)));
            row.addView(bin, new LinearLayout.LayoutParams(dp(48), dp(48)));
            others.addView(row);
        }
    }

    /** "At Adam Clarke, Genesis 1 · 41:42 · 2 items". */
    private String placeOf(UserDb.Saved saved) {
        UserDb.Item at = saved.current();
        String items = getResources().getQuantityString(R.plurals.items, saved.items().size(), saved.items().size());
        return at == null ? items : getString(R.string.queue_place, UserDb.shortName(at.artist()), at.title(),
                PlayerBar.clock(saved.positionMs()), items);
    }

    private void confirmDeleteCurrent() {
        MediaController controller = bar.controller();
        MediaItem item = controller == null ? null : controller.getCurrentMediaItem();
        if (item == null) {
            return;
        }
        UserDb db = UserDb.get(this);
        long id = db.currentQueueId();
        String items = getResources().getQuantityString(R.plurals.items, controller.getMediaItemCount(),
                controller.getMediaItemCount());
        String place = getString(R.string.queue_place, UserDb.shortName(String.valueOf(item.mediaMetadata.artist)),
                String.valueOf(item.mediaMetadata.title), PlayerBar.clock(controller.getCurrentPosition()), items);
        confirmDelete(id, UserDb.name(db.load(id).items()), place);
    }

    /** "Delete this queue?" with what it holds and where it was; nothing is deleted without Delete. */
    private void confirmDelete(long id, String name, String place) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_queue_title)
                .setMessage(getString(R.string.delete_queue, name, place))
                .setPositiveButton(R.string.delete, (dialog, which) -> command(PlayerService.DELETE_QUEUE, id))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Sends a queue command to the player service; the screen follows when it is done. */
    private void command(String action, long queueId) {
        MediaController controller = bar.controller();
        if (controller == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putLong(PlayerService.QUEUE_ID, queueId);
        ListenableFuture<SessionResult> done = controller.sendCustomCommand(new SessionCommand(action, Bundle.EMPTY), args);
        done.addListener(() -> {
            upNext.setTag(null);
            show();
            showOthers();
        }, getMainExecutor());
    }

    private ImageButton trash() {
        ImageButton bin = new ImageButton(this);
        bin.setBackground(null);
        bin.setImageResource(android.R.drawable.ic_menu_delete);
        bin.setContentDescription(getString(R.string.delete_queue_title));
        return bin;
    }

    private void continueOrPause() {
        MediaController controller = bar.controller();
        if (controller == null || controller.getMediaItemCount() == 0) {
            return;
        }
        if (controller.isPlaying()) {
            controller.pause();
            return;
        }
        if (controller.getPlaybackState() == Player.STATE_IDLE) {
            controller.prepare();
        } else if (controller.getPlaybackState() == Player.STATE_ENDED) {
            controller.seekToDefaultPosition();
        }
        controller.play();
    }

    private void playAt(int index) {
        MediaController controller = bar.controller();
        if (controller == null || index >= controller.getMediaItemCount()) {
            return;
        }
        controller.seekTo(index, 0);
        if (controller.getPlaybackState() == Player.STATE_IDLE) {
            controller.prepare();
        }
        controller.play();
    }

    /** The reading screen for the chapter playing, with its commentary ticked so the highlight shows. */
    private void readAlong() {
        MediaController controller = bar.controller();
        MediaItem item = controller == null ? null : controller.getCurrentMediaItem();
        if (item == null || !item.mediaId.contains("/")) {
            return;
        }
        String[] ids = item.mediaId.split("/");
        int commentaryId = Integer.parseInt(ids[0]), chapterId = Integer.parseInt(ids[1]);
        SQLiteDatabase db = Library.open(this);
        if (db == null || Library.place(db, chapterId) == null) {
            return;
        }
        if (!Reading.chosen()) {
            // Since the app started nothing was chosen: read what is queued on this chapter, so the
            // chooser doesn't come up between the front page and the text.
            for (int i = 0; i < controller.getMediaItemCount(); i++) {
                String[] other = controller.getMediaItemAt(i).mediaId.split("/");
                if (other.length == 2 && other[1].equals(ids[1])) {
                    Reading.ticked.add(Integer.parseInt(other[0]));
                }
            }
        }
        Reading.ticked.add(commentaryId);
        startActivity(new Intent(this, ReadingActivity.class)
                .putExtra(ReadingActivity.CHAPTER_ID, chapterId)
                .putExtra(ReadingActivity.TITLE, String.valueOf(item.mediaMetadata.title)));
    }

    private TextView heading(int words) {
        TextView view = text(15, false);
        view.setText(words);
        view.setAllCaps(true);
        view.setPadding(0, dp(20), 0, dp(8));
        return view;
    }

    private TextView text(int sp, boolean bold) {
        TextView view = new TextView(this);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) {
            view.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return view;
    }

    private Button button(int words, int sp) {
        Button view = new Button(this);
        view.setAllCaps(false);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (words != 0) {
            view.setText(words);
        }
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
