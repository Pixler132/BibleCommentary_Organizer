package com.pixler132.commentary;

import android.app.Activity;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * One chapter: a row of checkboxes to choose the commentaries, then their text stacked below, under the
 * same rules as the desktop app (commentary_app/window.py; ADR-0004, ADR-0008, ADR-0012).
 *
 * The text is a list of paragraphs, not one TextView: a chapter with every commentary can be 700 KB.
 */
public class ReadingActivity extends Activity {
    static final String CHAPTER_ID = "chapter_id";
    static final String TITLE = "title";

    private static final int LINE_COLOR = 0x55808080;  // visible in light and dark mode

    /** The ticked commentaries, kept while the app runs so the next chapter opens with the same ones. */
    private static final Set<Integer> ticked = new LinkedHashSet<>();

    private enum Kind { TITLE, VERSES, TEXT, NOTE, LINE }

    /**
     * One paragraph. For TEXT, comment is the comment's place in its commentary and begin is where the
     * text starts in the comment's body (Java chars), so a spoken sentence can be found later (chunk 4).
     */
    private record Block(Kind kind, String text, int commentaryId, int comment, int begin) {}

    private SQLiteDatabase db;
    private int chapterId;
    private final List<Block> blocks = new ArrayList<>();
    private BaseAdapter adapter;
    private ListView page;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        db = Library.open(this);
        if (db == null) {
            finish();
            return;
        }
        chapterId = getIntent().getIntExtra(CHAPTER_ID, 0);
        setTitle(getIntent().getStringExtra(TITLE));

        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setFitsSystemWindows(true);
        screen.addView(checkboxRow());
        View rule = new View(this);
        rule.setBackgroundColor(LINE_COLOR);
        screen.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        page = new ListView(this);
        page.setDivider(null);
        page.setSelector(android.R.color.transparent);
        adapter = new BaseAdapter() {
            @Override public int getCount() { return blocks.size(); }
            @Override public Object getItem(int position) { return blocks.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public int getViewTypeCount() { return 2; }
            @Override public int getItemViewType(int position) { return blocks.get(position).kind() == Kind.LINE ? 1 : 0; }
            @Override public boolean isEnabled(int position) { return false; }

            @Override
            public View getView(int position, View reuse, ViewGroup parent) {
                return blockView(blocks.get(position), reuse);
            }
        };
        page.setAdapter(adapter);
        screen.addView(page, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(screen);
        refresh();
    }

    /** The commentaries in their groups, each group's heading first, in one row that scrolls sideways. */
    private View checkboxRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(12), dp(4), dp(12), dp(4));
        for (Library.Group group : Library.groups(db)) {
            TextView heading = new TextView(this);
            heading.setText(group.heading());
            heading.setTypeface(Typeface.DEFAULT_BOLD);
            heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            heading.setPadding(row.getChildCount() == 0 ? 0 : dp(24), 0, dp(8), 0);
            row.addView(heading, centered());
            for (Library.Commentary commentary : group.commentaries()) {
                CheckBox box = new CheckBox(this);
                box.setText(commentary.label());
                box.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
                box.setPadding(0, 0, dp(12), 0);
                box.setChecked(ticked.contains(commentary.id()));
                box.setOnCheckedChangeListener((view, checked) -> {
                    if (checked) {
                        ticked.add(commentary.id());
                    } else {
                        ticked.remove(commentary.id());
                    }
                    refresh();
                });
                row.addView(box, centered());
            }
        }
        HorizontalScrollView scroller = new HorizontalScrollView(this);
        scroller.addView(row);
        return scroller;
    }

    private LinearLayout.LayoutParams centered() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = android.view.Gravity.CENTER_VERTICAL;
        return params;
    }

    /** Lay out the ticked commentaries again, in the checkbox row's order, keeping the scroll position. */
    private void refresh() {
        int first = page.getFirstVisiblePosition();
        View top = page.getChildAt(0);
        int offset = top == null ? 0 : top.getTop();

        blocks.clear();
        for (Library.Group group : Library.groups(db)) {
            for (Library.Commentary commentary : group.commentaries()) {
                if (ticked.contains(commentary.id())) {
                    addCommentary(commentary, Library.entries(db, chapterId, commentary.id()));
                }
            }
        }
        if (blocks.isEmpty()) {
            blocks.add(new Block(Kind.NOTE, getString(R.string.tick_to_read), 0, 0, 0));
        }
        adapter.notifyDataSetChanged();
        page.setSelectionFromTop(Math.min(first, blocks.size() - 1), offset);
    }

    /** As Page.add_commentary on the desktop: the title, then each comment's verses and its lines. */
    private void addCommentary(Library.Commentary commentary, List<Library.Entry> entries) {
        int id = commentary.id();
        if (!blocks.isEmpty()) {
            blocks.add(new Block(Kind.LINE, "", id, 0, 0));
        }
        blocks.add(new Block(Kind.TITLE, commentary.title(), id, 0, 0));
        if (entries.isEmpty()) {
            blocks.add(new Block(Kind.NOTE, getString(R.string.nothing_on_chapter), id, 0, 0));
        }
        for (int comment = 0; comment < entries.size(); comment++) {
            Library.Entry entry = entries.get(comment);
            blocks.add(new Block(Kind.VERSES,
                    verseLabel(entry.verseStart(), entry.verseEnd(), commentary.style()), id, comment, 0));
            String body = entry.body();
            int offset = 0;
            while (offset <= body.length()) {
                int end = body.indexOf('\n', offset);
                if (end < 0) {
                    end = body.length();
                }
                int begin = offset, stop = end;
                while (begin < stop && isSpace(body.charAt(begin))) begin++;
                while (stop > begin && isSpace(body.charAt(stop - 1))) stop--;
                if (begin < stop) {
                    blocks.add(new Block(Kind.TEXT, body.substring(begin, stop), id, comment, begin));
                }
                offset = end + 1;
            }
        }
    }

    /** What Python's str.strip() removes: it also counts the no-break space, which Java's strip() doesn't. */
    private static boolean isSpace(char c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c);
    }

    /** As verse_label on the desktop (ADR-0004). */
    static String verseLabel(Integer start, Integer end, String style) {
        if (start == null) {
            return "Whole chapter";
        }
        if (end != null && !end.equals(start)) {
            return "Verses " + start + "\u2013" + end;
        }
        // A section's end is often not recorded, so don't present it as one verse.
        if (style.equals("section") && end == null) {
            return "From verse " + start;
        }
        return "Verse " + start;
    }

    private View blockView(Block block, View reuse) {
        if (block.kind() == Kind.LINE) {
            View line = reuse != null ? reuse : new View(this);
            line.setBackgroundColor(LINE_COLOR);
            line.setLayoutParams(new AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
            return line;
        }
        TextView text = reuse instanceof TextView ? (TextView) reuse : new TextView(this);
        // size against the text's, and the space above and below, as the desktop's Page formats
        float size = block.kind() == Kind.TITLE ? 1.5f : 1f;
        int above = switch (block.kind()) { case TITLE -> 14; case VERSES -> 10; default -> 0; };
        int below = switch (block.kind()) { case TITLE -> 8; case VERSES -> 4; default -> 8; };
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18 * size);
        text.setTypeface(Typeface.DEFAULT, switch (block.kind()) {
            case TITLE, VERSES -> Typeface.BOLD;
            case NOTE -> Typeface.ITALIC;
            default -> Typeface.NORMAL;
        });
        text.setPadding(dp(20), dp(above + (block.kind() == Kind.TITLE ? 8 : 0)), dp(20), dp(below));
        text.setText(block.text());
        return text;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
