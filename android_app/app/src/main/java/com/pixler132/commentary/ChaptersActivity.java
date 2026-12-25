package com.pixler132.commentary;

import android.app.Activity;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.TextView;

import java.util.List;

/** One book's chapters, as a grid of numbers. Tapping one opens it to read, or with PICK adds it to the queue. */
public class ChaptersActivity extends Activity {
    static final String BOOK_ID = "book_id";
    static final String BOOK_NAME = "book_name";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        SQLiteDatabase db = Library.open(this);
        if (db == null) {
            finish();
            return;
        }
        setTitle(getString(R.string.chapter_title, getIntent().getStringExtra(BOOK_NAME)));
        List<Library.Chapter> chapters = Library.chapters(db, getIntent().getIntExtra(BOOK_ID, 0));

        GridView grid = new GridView(this);
        grid.setFitsSystemWindows(true);
        grid.setColumnWidth(dp(72));
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        int pad = dp(12);
        grid.setPadding(pad, pad, pad, pad);
        grid.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return chapters.size(); }
            @Override public Object getItem(int position) { return chapters.get(position); }
            @Override public long getItemId(int position) { return chapters.get(position).id(); }

            @Override
            public View getView(int position, View reuse, ViewGroup parent) {
                TextView text = reuse instanceof TextView ? (TextView) reuse : new TextView(ChaptersActivity.this);
                text.setGravity(Gravity.CENTER);
                text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
                text.setMinHeight(dp(64));
                text.setText(String.valueOf(chapters.get(position).number()));
                return text;
            }
        });
        boolean pick = getIntent().getBooleanExtra(BooksActivity.PICK, false);
        if (pick) {
            setTitle(getString(R.string.pick_chapter, getIntent().getStringExtra(BOOK_NAME)));
        }
        grid.setOnItemClickListener((parent, view, position, id) -> {
            int chapterId = chapters.get(position).id();
            String title = getIntent().getStringExtra(BOOK_NAME) + " " + chapters.get(position).number();
            if (pick && Reading.chosen()) {
                // "Add more" (ADR-0016): the chapter goes in the queue with the same choice and order.
                startActivity(new Intent(this, QueueActivity.class)
                        .putExtra(QueueActivity.ADD_CHAPTER, chapterId)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
                setResult(RESULT_OK);
                finish();
                return;
            }
            // The first chapter after the app starts asks which commentaries, in what order (ADR-0015).
            startActivity(new Intent(this, Reading.chosen() ? ReadingActivity.class : ChooseActivity.class)
                    .putExtra(ReadingActivity.CHAPTER_ID, chapterId)
                    .putExtra(ReadingActivity.TITLE, title)
                    .putExtra(BooksActivity.PICK, pick));
            if (pick) {
                setResult(RESULT_OK);
                finish();
            }
        });
        setContentView(grid);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
