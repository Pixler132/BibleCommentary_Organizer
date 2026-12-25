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

/** The 66 books, under Old and New Testament headings; reached from the front page (ADR-0018). */
public class BooksActivity extends Activity {
    /** Extra: the book and chapter screens pick a chapter for the queue ("Add more", ADR-0016). */
    static final String PICK = "pick";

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
            Intent chapters = new Intent(this, ChaptersActivity.class)
                    .putExtra(ChaptersActivity.BOOK_ID, book.id())
                    .putExtra(ChaptersActivity.BOOK_NAME, book.name());
            if (pick()) {
                startActivityForResult(chapters.putExtra(PICK, true), 1);
            } else {
                startActivity(chapters);
            }
        });
        setTitle(pick() ? R.string.pick_book : R.string.books_title);
        setContentView(list);
    }

    private boolean pick() {
        return getIntent().getBooleanExtra(PICK, false);
    }

    /** A chapter was picked: this picking screen is done too. */
    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result == RESULT_OK) {
            finish();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        Updater updater = Updater.get(this);
        updater.addListener(badge);
        updater.checkQuietly();   // the yellow "!" when the PC has something new (ADR-0017)
        invalidateOptionsMenu();
    }

    @Override
    protected void onStop() {
        Updater.get(this).removeListener(badge);
        super.onStop();
    }

    private static final int UPDATE_NOW = 1, UPDATES = 2;
    private final Updater.Listener badge = this::invalidateOptionsMenu;

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        if (pick()) {
            return false;
        }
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

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
