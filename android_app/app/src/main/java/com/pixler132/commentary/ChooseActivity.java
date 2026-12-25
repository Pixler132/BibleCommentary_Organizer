package com.pixler132.commentary;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Before the first chapter is read (ADR-0015): the commentaries that have comments on it, to tick with a
 * round bubble and drag into the order to read them in. A ticked bubble shows its place in that order.
 * Read opens the chapter; later chapters open straight away with the same choice.
 */
public class ChooseActivity extends Activity {
    private static final int LINE_COLOR = 0x55808080;

    private final List<Library.Commentary> rows = new ArrayList<>();
    private final Set<Integer> tickedHere = new LinkedHashSet<>();
    private RecyclerView.Adapter<Row> adapter;
    private ItemTouchHelper dragger;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        SQLiteDatabase db = Library.open(this);
        if (db == null) {
            finish();
            return;
        }
        int chapterId = getIntent().getIntExtra(ReadingActivity.CHAPTER_ID, 0);
        setTitle(getIntent().getStringExtra(ReadingActivity.TITLE));
        rows.addAll(Reading.sorted(Library.onChapter(db, chapterId)));
        for (Library.Commentary commentary : rows) {
            if (Reading.ticked.contains(commentary.id())) {
                tickedHere.add(commentary.id());
            }
        }

        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setFitsSystemWindows(true);

        TextView help = new TextView(this);
        help.setText(rows.isEmpty() ? R.string.choose_none : R.string.choose_help);
        help.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        help.setPadding(dp(16), dp(12), dp(16), dp(12));
        screen.addView(help);

        RecyclerView list = new RecyclerView(this);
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
                return rows.size();
            }
        };
        list.setAdapter(adapter);
        dragger = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean isLongPressDragEnabled() {
                return false;  // only the handle starts a drag, as on the queue screen
            }

            @Override
            public boolean onMove(@NonNull RecyclerView view, @NonNull RecyclerView.ViewHolder from,
                                  @NonNull RecyclerView.ViewHolder to) {
                int a = from.getBindingAdapterPosition(), b = to.getBindingAdapterPosition();
                Collections.swap(rows, a, b);
                adapter.notifyItemMoved(a, b);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder row, int direction) {}

            /** Dropped: the numbers in the bubbles follow the new order. */
            @SuppressLint("NotifyDataSetChanged")
            @Override
            public void clearView(@NonNull RecyclerView view, @NonNull RecyclerView.ViewHolder row) {
                super.clearView(view, row);
                view.post(adapter::notifyDataSetChanged);
            }
        });
        dragger.attachToRecyclerView(list);
        screen.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        android.view.View rule = new android.view.View(this);
        rule.setBackgroundColor(LINE_COLOR);
        screen.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        Button read = new Button(this);
        read.setText(R.string.choose_read);
        read.setOnClickListener(v -> {
            Reading.choose(rows, tickedHere);
            if (getIntent().getBooleanExtra(BooksActivity.PICK, false)) {   // from "Add more"
                startActivity(new Intent(this, QueueActivity.class)
                        .putExtra(QueueActivity.ADD_CHAPTER, chapterId)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            } else {   // the ticked ones go in the queue and start playing (ADR-0016)
                startActivity(new Intent(this, ReadingActivity.class).putExtras(getIntent())
                        .putExtra(ReadingActivity.FILL_QUEUE, true));
            }
            finish();
        });
        LinearLayout.LayoutParams readPlace = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        readPlace.setMargins(dp(12), dp(8), dp(12), dp(8));
        screen.addView(read, readPlace);
        setContentView(screen);
    }

    /** The place of a ticked commentary among the ticked ones, from 1; 0 when it isn't ticked. */
    private int place(int position) {
        if (!tickedHere.contains(rows.get(position).id())) {
            return 0;
        }
        int number = 0;
        for (int i = 0; i <= position; i++) {
            if (tickedHere.contains(rows.get(i).id())) {
                number++;
            }
        }
        return number;
    }

    /** One commentary: its bubble, its title, and the handle to drag it by. Tapping the row ticks it. */
    private class Row extends RecyclerView.ViewHolder {
        final TextView bubble, title, handle;

        @SuppressLint("ClickableViewAccessibility")
        Row() {
            super(new LinearLayout(ChooseActivity.this));
            LinearLayout line = (LinearLayout) itemView;
            line.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(dp(16), dp(10), dp(4), dp(10));
            line.setMinimumHeight(dp(64));

            bubble = new TextView(ChooseActivity.this);
            bubble.setGravity(Gravity.CENTER);
            bubble.setTypeface(Typeface.DEFAULT_BOLD);
            bubble.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            line.addView(bubble, new LinearLayout.LayoutParams(dp(36), dp(36)));

            title = new TextView(ChooseActivity.this);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            title.setPadding(dp(16), 0, dp(8), 0);
            line.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

            handle = new TextView(ChooseActivity.this);
            handle.setText("\u2261");   // ≡
            handle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
            handle.setGravity(Gravity.CENTER);
            handle.setContentDescription(getString(R.string.choose_drag));
            handle.setOnTouchListener((view, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    dragger.startDrag(this);
                }
                return true;
            });
            line.addView(handle, new LinearLayout.LayoutParams(dp(56), dp(56)));

            line.setOnClickListener(view -> {
                int id = rows.get(getBindingAdapterPosition()).id();
                if (!tickedHere.remove(id)) {
                    tickedHere.add(id);
                }
                adapter.notifyItemRangeChanged(0, rows.size());   // the numbers after it change too
            });
        }

        void show(int position) {
            Library.Commentary commentary = rows.get(position);
            title.setText(commentary.label());
            int number = place(position);
            TypedValue accent = new TypedValue();
            getTheme().resolveAttribute(android.R.attr.colorAccent, accent, true);
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            if (number > 0) {
                circle.setColor(accent.data);
                bubble.setText(String.valueOf(number));
                bubble.setTextColor(0xffffffff);
            } else {
                circle.setColor(0x00000000);
                circle.setStroke(dp(2), 0xff808080);
                bubble.setText("");
            }
            bubble.setBackground(circle);
            itemView.setContentDescription(commentary.title() + (number > 0 ? ", " + number : ""));
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
