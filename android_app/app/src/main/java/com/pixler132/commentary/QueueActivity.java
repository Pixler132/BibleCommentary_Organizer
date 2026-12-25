package com.pixler132.commentary;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The queue (ADR-0013): everything added, from any chapter, in the order it will play. Drag an item by
 * its handle to move it, tap it to play it, remove it with the cross. Removing the item playing asks first.
 * The queue is PlayerService's playlist, so this screen only shows and changes that.
 */
public class QueueActivity extends Activity {
    /** Extra from "Add more": a chapter id whose ticked commentaries go on the end of the queue (ADR-0016). */
    static final String ADD_CHAPTER = "add_chapter";
    private static final int LINE_COLOR = 0x55808080;

    private PlayerBar bar;
    private final List<MediaItem> items = new ArrayList<>();
    private RecyclerView list;
    private RecyclerView.Adapter<Row> adapter;
    private ItemTouchHelper dragger;
    private int dragFrom = -1, dragTo = -1;
    /** A chapter waiting to be added once the controller is connected, or 0. */
    private int pendingChapter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle(R.string.queue);
        if (state == null) {
            pendingChapter = getIntent().getIntExtra(ADD_CHAPTER, 0);
        }

        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setFitsSystemWindows(true);

        list = new RecyclerView(this);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RecyclerView.Adapter<>() {
            @NonNull
            @Override
            public Row onCreateViewHolder(@NonNull ViewGroup parent, int type) {
                return new Row();
            }

            @Override
            public void onBindViewHolder(@NonNull Row row, int position) {
                row.show(position);
            }

            @Override
            public int getItemCount() {
                return items.size();
            }
        };
        list.setAdapter(adapter);
        dragger = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean isLongPressDragEnabled() {
                return false;  // only the handle starts a drag, so the list still scrolls
            }

            @Override
            public boolean onMove(@NonNull RecyclerView view, @NonNull RecyclerView.ViewHolder from,
                                  @NonNull RecyclerView.ViewHolder to) {
                int a = from.getBindingAdapterPosition(), b = to.getBindingAdapterPosition();
                if (dragFrom < 0) {
                    dragFrom = a;
                }
                dragTo = b;
                Collections.swap(items, a, b);
                adapter.notifyItemMoved(a, b);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder row, int direction) {}

            /** Dropped: move the item in the player once, from where it was picked up to where it landed. */
            @Override
            public void clearView(@NonNull RecyclerView view, @NonNull RecyclerView.ViewHolder row) {
                super.clearView(view, row);
                MediaController controller = bar.controller();
                if (dragFrom >= 0 && dragFrom != dragTo && controller != null) {
                    controller.moveMediaItem(dragFrom, dragTo);
                }
                dragFrom = dragTo = -1;
                reload();
            }
        });
        dragger.attachToRecyclerView(list);
        screen.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        android.view.View rule = new android.view.View(this);
        rule.setBackgroundColor(LINE_COLOR);
        screen.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        bar = new PlayerBar(this);
        bar.setQueueButton(false);
        bar.setFollower(player -> showPlace());
        bar.setOnConnected(controller -> {
            controller.addListener(new Player.Listener() {
                @Override
                public void onEvents(@NonNull Player player, @NonNull Player.Events events) {
                    if (events.contains(Player.EVENT_TIMELINE_CHANGED)
                            || events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
                        reload();
                    }
                }
            });
            addPending();
            reload();
        });
        screen.addView(bar);
        setContentView(screen);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        pendingChapter = intent.getIntExtra(ADD_CHAPTER, 0);
        addPending();
    }

    /** "Add more": the picked chapter's ticked commentaries go on the end; what is playing plays on. */
    private void addPending() {
        MediaController controller = bar.controller();
        SQLiteDatabase db = Library.open(this);
        if (pendingChapter == 0 || controller == null || db == null) {
            return;
        }
        List<MediaItem> items = QueueFill.items(this, db, pendingChapter);
        pendingChapter = 0;
        int added = QueueFill.add(controller, items, false);
        Toast.makeText(this, items.isEmpty() ? getString(R.string.nothing_to_queue)
                : getResources().getQuantityString(R.plurals.added_to_queue, added, added), Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onStart() {
        super.onStart();
        bar.connect();
    }

    @Override
    protected void onStop() {
        bar.disconnect();
        super.onStop();
    }

    /** Read the playlist again, unless an item is being dragged. */
    @SuppressLint("NotifyDataSetChanged")
    private void reload() {
        MediaController controller = bar.controller();
        if (dragFrom >= 0 || controller == null) {
            return;
        }
        items.clear();
        for (int i = 0; i < controller.getMediaItemCount(); i++) {
            items.add(controller.getMediaItemAt(i));
        }
        adapter.notifyDataSetChanged();
        if (items.isEmpty()) {
            setTitle(R.string.queue_empty);
        } else {
            setTitle(getString(R.string.queue_count, items.size()));
        }
    }

    /** Keep the time shown on the item playing up to date. */
    private void showPlace() {
        MediaController controller = bar.controller();
        if (controller == null || dragFrom >= 0) {
            return;
        }
        int current = controller.getCurrentMediaItemIndex();
        if (current < items.size()) {
            adapter.notifyItemChanged(current, "time");
        }
    }

    private void play(int index) {
        MediaController controller = bar.controller();
        if (controller == null || index >= controller.getMediaItemCount()) {
            return;
        }
        if (index != controller.getCurrentMediaItemIndex()) {
            controller.seekTo(index, C.TIME_UNSET);
        }
        if (controller.getPlaybackState() == Player.STATE_IDLE) {
            controller.prepare();
        }
        controller.play();
    }

    /** Removing keeps the others and their places; removing the one playing asks first (ADR-0013). */
    private void remove(int index) {
        MediaController controller = bar.controller();
        if (controller == null || index >= controller.getMediaItemCount()) {
            return;
        }
        if (index != controller.getCurrentMediaItemIndex()) {
            controller.removeMediaItem(index);
            return;
        }
        String place = PlayerBar.clock(controller.getCurrentPosition());
        new AlertDialog.Builder(this)
                .setTitle(R.string.remove_playing_title)
                .setMessage(getString(R.string.remove_playing, place))
                .setPositiveButton(R.string.remove, (dialog, which) -> {
                    MediaController now = bar.controller();
                    if (now != null && index < now.getMediaItemCount()) {
                        now.pause();
                        now.removeMediaItem(index);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** One item: the drag handle, what it is (and the time on the one playing), the remove cross. */
    private class Row extends RecyclerView.ViewHolder {
        final TextView handle, title, detail;
        final ImageButton cross;

        @SuppressLint("ClickableViewAccessibility")
        Row() {
            super(new LinearLayout(QueueActivity.this));
            LinearLayout line = (LinearLayout) itemView;
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            line.setMinimumHeight(dp(64));

            handle = new TextView(QueueActivity.this);
            handle.setText("\u2261");
            handle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
            handle.setGravity(Gravity.CENTER);
            handle.setContentDescription(getString(R.string.drag_to_move));
            handle.setOnTouchListener((view, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    dragger.startDrag(this);
                }
                return false;
            });
            line.addView(handle, new LinearLayout.LayoutParams(dp(56), dp(64)));

            LinearLayout words = new LinearLayout(QueueActivity.this);
            words.setOrientation(LinearLayout.VERTICAL);
            title = new TextView(QueueActivity.this);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            detail = new TextView(QueueActivity.this);
            detail.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            words.addView(title);
            words.addView(detail);
            line.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

            cross = new ImageButton(QueueActivity.this);
            cross.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
            cross.setBackground(null);
            cross.setContentDescription(getString(R.string.remove));
            line.addView(cross, new LinearLayout.LayoutParams(dp(56), dp(56)));

            line.setOnClickListener(view -> play(getBindingAdapterPosition()));
            cross.setOnClickListener(view -> remove(getBindingAdapterPosition()));
        }

        void show(int position) {
            MediaItem item = items.get(position);
            MediaController controller = bar.controller();
            boolean current = controller != null && position == controller.getCurrentMediaItemIndex()
                    && dragFrom < 0;
            title.setText(item.mediaMetadata.artist);
            title.setTypeface(current ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            String where = String.valueOf(item.mediaMetadata.title);
            if (current) {
                where = getString(controller.isPlaying() ? R.string.queue_playing : R.string.queue_paused,
                        where, PlayerBar.clock(controller.getCurrentPosition()));
            }
            detail.setText(where);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
