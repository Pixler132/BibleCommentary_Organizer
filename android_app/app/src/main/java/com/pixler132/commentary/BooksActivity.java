package com.pixler132.commentary;

import android.app.Activity;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** The first screen: the 66 books, under Old and New Testament headings. */
public class BooksActivity extends Activity {

    /** A row is a heading (book == null) or a book. */
    private record Row(String heading, Library.Book book) {}

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        SQLiteDatabase db = Library.open(this);
        if (db == null) {
            TextView message = new TextView(this);
            File file = DataPlace.database(this);
            message.setText(file == null ? getString(R.string.no_card)
                    : getString(R.string.no_database, file.getPath()));
            message.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            message.setGravity(Gravity.CENTER);
            setContentView(message);
            return;
        }

        List<Row> rows = new ArrayList<>();
        String testament = null;
        for (Library.Book book : Library.books(db)) {
            if (!book.testament().equals(testament)) {
                testament = book.testament();
                rows.add(new Row(testament.equals("OT") ? "Old Testament" : "New Testament", null));
            }
            rows.add(new Row(null, book));
        }

        ListView list = new ListView(this);
        list.setFitsSystemWindows(true);
        list.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return rows.size(); }
            @Override public Object getItem(int position) { return rows.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public int getViewTypeCount() { return 2; }
            @Override public int getItemViewType(int position) { return rows.get(position).book() == null ? 0 : 1; }
            @Override public boolean isEnabled(int position) { return rows.get(position).book() != null; }

            @Override
            public View getView(int position, View reuse, ViewGroup parent) {
                Row row = rows.get(position);
                TextView text = reuse instanceof TextView ? (TextView) reuse : new TextView(BooksActivity.this);
                int pad = dp(16);
                text.setPadding(pad, dp(row.book() == null ? 20 : 12), pad, dp(row.book() == null ? 6 : 12));
                text.setTextSize(TypedValue.COMPLEX_UNIT_SP, row.book() == null ? 15 : 20);
                text.setAllCaps(row.book() == null);
                text.setText(row.book() == null ? row.heading() : row.book().name());
                return text;
            }
        });
        list.setOnItemClickListener((parent, view, position, id) -> {
            Library.Book book = rows.get(position).book();
            startActivity(new Intent(this, ChaptersActivity.class)
                    .putExtra(ChaptersActivity.BOOK_ID, book.id())
                    .putExtra(ChaptersActivity.BOOK_NAME, book.name()));
        });
        setContentView(list);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(R.string.updates).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        startActivity(new Intent(this, UpdateActivity.class));
        return true;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
