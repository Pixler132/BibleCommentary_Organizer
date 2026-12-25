package com.pixler132.commentary;

import android.app.Activity;
import android.content.res.Configuration;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.UnderlineSpan;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * One chapter: a row of checkboxes for the commentaries on it (ADR-0015), then their text stacked below, under the
 * same rules as the desktop app (commentary_app/window.py; ADR-0004, ADR-0008, ADR-0012), and the player
 * along the bottom. The sentence being read is highlighted, and tapping a sentence plays from it.
 *
 * The text is a list of paragraphs, not one TextView: a chapter with every commentary can be 700 KB.
 */
public class ReadingActivity extends Activity {
    static final String CHAPTER_ID = "chapter_id";
    static final String TITLE = "title";
    /** Extra from the chooser's Read: put the chapter's ticked commentaries in the queue and play (ADR-0016). */
    static final String FILL_QUEUE = "fill_queue";

    private static final int LINE_COLOR = 0x55808080;  // visible in light and dark mode
    /** The sentence being read, as "speaking" and "speaking_text" in commentary_app/theme.py (ADR-0007). */
    private static final int[] SPEAKING_LIGHT = {0xffffd9b3, 0xff1b1d21}, SPEAKING_DARK = {0xff5a4500, 0xffffffff};

    /** The ticked commentaries, kept while the app runs so the next chapter opens with the same ones. */
    private static final Set<Integer> ticked = Reading.ticked;

    /** ACTION: a commentary's "Add to queue". */
    private enum Kind { TITLE, VERSES, TEXT, NOTE, LINE, ACTION }

    /**
     * One paragraph. For TEXT, comment is the comment's place in its commentary and begin is where the
     * text starts in the comment's body (Java chars), so a spoken sentence can be found on screen.
     */
    private record Block(Kind kind, String text, int commentaryId, int comment, int begin) {}

    private SQLiteDatabase db;
    private int chapterId;
    private Library.Place place;
    private final List<Block> blocks = new ArrayList<>();
    private BaseAdapter adapter;
    private ListView page;
    private PlayerBar bar;

    private final Map<Integer, Library.Commentary> commentaries = new HashMap<>();
    /** The commentaries with comments on this chapter, in the person's order (ADR-0015). */
    private List<Library.Commentary> here;
    /** Commentary id: its comments' bodies on this chapter, in reading order. */
    private final Map<Integer, List<String>> bodies = new HashMap<>();
    /** Commentary id: its finished audio on this chapter, or null (looked for once per screen). */
    private final Map<Integer, ChapterAudio> audio = new HashMap<>();

    /** The sentence highlighted: the commentary and the sentence's index in its audio, or -1. */
    private int litCommentary = -1, litSentence = -1;
    /** Block index: the highlighted part of its text, {start, end} in Java chars. */
    private final TreeMap<Integer, int[]> lit = new TreeMap<>();
    /** Where the last touch on a paragraph went down, to find the sentence tapped. */
    private float touchX, touchY;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        db = Library.open(this);
        if (db == null) {
            finish();
            return;
        }
        chapterId = getIntent().getIntExtra(CHAPTER_ID, 0);
        place = Library.place(db, chapterId);
        setTitle(getIntent().getStringExtra(TITLE));
        here = Reading.sorted(Library.onChapter(db, chapterId));
        for (Library.Group group : Library.groups(db)) {
            for (Library.Commentary commentary : group.commentaries()) {
                commentaries.put(commentary.id(), commentary);
            }
        }

        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setFitsSystemWindows(true);
        screen.addView(checkboxRow());
        screen.addView(rule(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        page = new ListView(this);
        page.setDivider(null);
        page.setSelector(android.R.color.transparent);
        adapter = new BaseAdapter() {
            @Override public int getCount() { return blocks.size(); }
            @Override public Object getItem(int position) { return blocks.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public int getViewTypeCount() { return 3; }
            @Override public boolean isEnabled(int position) { return false; }

            @Override
            public int getItemViewType(int position) {
                return switch (blocks.get(position).kind()) { case LINE -> 1; case ACTION -> 2; default -> 0; };
            }

            @Override
            public View getView(int position, View reuse, ViewGroup parent) {
                return blockView(position, blocks.get(position), reuse);
            }
        };
        page.setAdapter(adapter);
        screen.addView(page, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        screen.addView(rule(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        bar = new PlayerBar(this);
        bar.setFollower(this::follow);
        if (state == null && getIntent().getBooleanExtra(FILL_QUEUE, false)) {
            bar.setOnConnected(controller -> {
                if (getIntent().getBooleanExtra(FILL_QUEUE, false)) {
                    getIntent().removeExtra(FILL_QUEUE);   // once, not at every reconnect
                    if (QueueFill.add(controller, QueueFill.items(this, db, chapterId), true) == 0
                            && controller.getMediaItemCount() == 0) {
                        Toast.makeText(this, R.string.nothing_to_queue, Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }
        screen.addView(bar);
        setContentView(screen);
        refresh();
    }

    @Override
    protected void onStart() {
        super.onStart();
        bar.connect();
    }

    @Override
    protected void onStop() {
        bar.disconnect();  // the service plays on
        super.onStop();
    }

    private View rule() {
        View rule = new View(this);
        rule.setBackgroundColor(LINE_COLOR);
        return rule;
    }

    /**
     * Only the commentaries with comments on this chapter, in the order chosen (ADR-0015), in one row that
     * scrolls sideways. The group headings of ADR-0008 are left out: the person's order can mix the groups.
     */
    private View checkboxRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(12), dp(4), dp(12), dp(4));
        for (Library.Commentary commentary : here) {
            CheckBox box = new CheckBox(this);
            box.setText(commentary.label());
            box.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            box.setPadding(0, 0, dp(12), 0);
            box.setChecked(ticked.contains(commentary.id()));
            // Ticking only chooses what to read: it never changes what plays (ADR-0013).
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

    /** Lay out the ticked commentaries again, in the chosen order, keeping the scroll position. */
    private void refresh() {
        int first = page.getFirstVisiblePosition();
        View top = page.getChildAt(0);
        int offset = top == null ? 0 : top.getTop();

        blocks.clear();
        for (Library.Commentary commentary : here) {
            if (ticked.contains(commentary.id())) {
                addCommentary(commentary, Library.entries(db, chapterId, commentary.id()));
            }
        }
        if (blocks.isEmpty()) {
            blocks.add(new Block(Kind.NOTE, getString(R.string.tick_to_read), 0, 0, 0));
        }
        lightUp();  // the blocks were rebuilt; adapter is told below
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
            return;
        }
        List<String> texts = new ArrayList<>();
        List<Integer> entryIds = new ArrayList<>();
        for (Library.Entry entry : entries) {
            texts.add(entry.body());
            entryIds.add(entry.id());
        }
        bodies.put(id, texts);
        if (!audio.containsKey(id)) {
            audio.put(id, place == null ? null
                    : ChapterAudio.find(this, commentary.code(), place.bookId(), place.bookCode(), place.chapter(), entryIds));
        }
        blocks.add(audio.get(id) != null ? new Block(Kind.ACTION, getString(R.string.add_to_queue), id, 0, 0)
                : new Block(Kind.NOTE, getString(R.string.no_audio), id, 0, 0));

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

    // ---- The player ----

    private String mediaId(int commentaryId) {
        return commentaryId + "/" + chapterId;
    }

    private MediaItem mediaItem(int commentaryId) {
        return QueueFill.item(commentaryId, commentaries.get(commentaryId).title(), chapterId, place, audio.get(commentaryId));
    }

    /** The item's place in the queue, the one playing first if it is there more than once; or -1. */
    private static int indexOf(MediaController controller, String id) {
        int current = controller.getCurrentMediaItemIndex();
        if (current < controller.getMediaItemCount() && controller.getMediaItemAt(current).mediaId.equals(id)) {
            return current;
        }
        for (int i = 0; i < controller.getMediaItemCount(); i++) {
            if (controller.getMediaItemAt(i).mediaId.equals(id)) {
                return i;
            }
        }
        return -1;
    }

    /** "Add to queue": to the end, and what is playing keeps playing (ADR-0013). An empty queue starts. */
    private void addToQueue(int commentaryId) {
        MediaController controller = bar.controller();
        if (controller == null) {
            return;
        }
        if (indexOf(controller, mediaId(commentaryId)) >= 0) {
            Toast.makeText(this, R.string.already_queued, Toast.LENGTH_SHORT).show();
            return;
        }
        boolean empty = controller.getMediaItemCount() == 0;
        controller.addMediaItem(mediaItem(commentaryId));
        if (empty) {
            controller.prepare();
            controller.play();
        } else {
            Toast.makeText(this, R.string.queued, Toast.LENGTH_SHORT).show();
        }
    }

    /** A tap on a sentence: play its commentary from there, adding it to the end of the queue if needed. */
    private void playFrom(Block block, int charInBlock) {
        ChapterAudio sound = audio.get(block.commentaryId());
        MediaController controller = bar.controller();
        if (sound == null || controller == null) {
            return;
        }
        String body = bodies.get(block.commentaryId()).get(block.comment());
        int at = Math.min(block.begin() + Math.max(charInBlock, 0), body.length());
        int sentence = sound.sentenceFor(block.comment(), body.codePointCount(0, at));
        if (sentence < 0) {
            return;
        }
        int index = indexOf(controller, mediaId(block.commentaryId()));
        if (index < 0) {
            index = controller.getMediaItemCount();
            controller.addMediaItem(mediaItem(block.commentaryId()));
        }
        controller.seekTo(index, Math.round(sound.start[sentence] * 1000));
        if (controller.getPlaybackState() == Player.STATE_IDLE) {
            controller.prepare();
        }
        controller.play();
    }

    /** Several times a second: highlight the sentence being read if it is on this screen. */
    private void follow(Player player) {
        int commentaryId = -1, sentence = -1;
        MediaItem item = player.getCurrentMediaItem();
        if (item != null && item.mediaId.endsWith("/" + chapterId)) {
            int id = Integer.parseInt(item.mediaId.substring(0, item.mediaId.indexOf('/')));
            ChapterAudio sound = audio.get(id);
            if (sound != null && ticked.contains(id)) {
                commentaryId = id;
                sentence = sound.sentenceAt(player.getCurrentPosition() / 1000.0);
            }
        }
        if (commentaryId != litCommentary || sentence != litSentence) {
            litCommentary = commentaryId;
            litSentence = sentence;
            lightUp();
            adapter.notifyDataSetChanged();
            if (!lit.isEmpty()) {
                int index = lit.firstKey(), start = lit.firstEntry().getValue()[0];
                page.post(() -> bringIntoView(index, start, 0));
            }
        }
    }

    /**
     * Work out which paragraphs hold the highlighted sentence, as screen_position on the desktop. The
     * .json gives code point offsets into the comment's body; the blocks hold Java char offsets.
     */
    private void lightUp() {
        lit.clear();
        ChapterAudio sound = audio.get(litCommentary);
        List<String> texts = bodies.get(litCommentary);
        if (litSentence < 0 || sound == null || texts == null || litSentence >= sound.start.length
                || sound.comment[litSentence] >= texts.size()) {
            return;
        }
        int comment = sound.comment[litSentence];
        String body = texts.get(comment);
        int codePoints = body.codePointCount(0, body.length());
        int from = body.offsetByCodePoints(0, Math.min(sound.from[litSentence], codePoints));
        int to = body.offsetByCodePoints(0, Math.min(sound.to[litSentence], codePoints));
        for (int i = 0; i < blocks.size(); i++) {
            Block block = blocks.get(i);
            if (block.kind() != Kind.TEXT || block.commentaryId() != litCommentary || block.comment() != comment) {
                continue;
            }
            int start = Math.max(from, block.begin()), end = Math.min(to, block.begin() + block.text().length());
            if (start < end) {
                lit.put(i, new int[] {start - block.begin(), end - block.begin()});
            }
        }
    }

    /**
     * Scroll so the line where the sentence starts is a third of the way down, if it is out of sight.
     * placing > 0: the paragraph was just brought on screen, so place its line, and try again on a later
     * frame while the list hasn't laid out the paragraph yet.
     */
    private void bringIntoView(int index, int start, int placing) {
        int height = page.getHeight();
        int child = index - page.getFirstVisiblePosition();
        View view = child >= 0 && child < page.getChildCount() ? page.getChildAt(child) : null;
        boolean ready = view instanceof TextView text && text.getLayout() != null
                && text.getText().toString().equals(blocks.get(index).text());
        if (!ready && placing > 0 && placing < 4) {
            page.post(() -> bringIntoView(index, start, placing + 1));
        } else if (ready) {
            TextView text = (TextView) view;
            Layout layout = text.getLayout();
            int line = layout.getLineForOffset(Math.min(start, text.length()));
            int inside = text.getTotalPaddingTop() + layout.getLineTop(line);
            int bottom = view.getTop() + text.getTotalPaddingTop() + layout.getLineBottom(line);
            if (placing > 0 || view.getTop() + inside < 0 || bottom > height) {
                page.setSelectionFromTop(index, height / 3 - inside);
            }
        } else if (placing == 0) {  // not on screen: bring the paragraph, then place its line once laid out
            page.setSelectionFromTop(index, height / 3);
            page.post(() -> bringIntoView(index, start, 1));
        }
    }

    // ---- Drawing ----

    private View blockView(int position, Block block, View reuse) {
        if (block.kind() == Kind.LINE) {
            View line = reuse != null ? reuse : new View(this);
            line.setBackgroundColor(LINE_COLOR);
            line.setLayoutParams(new AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
            return line;
        }
        if (block.kind() == Kind.ACTION) {
            LinearLayout row = reuse instanceof LinearLayout ? (LinearLayout) reuse : actionRow();
            Button button = (Button) row.getChildAt(0);
            button.setText(block.text());
            button.setOnClickListener(view -> addToQueue(block.commentaryId()));
            return row;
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
        int[] part = lit.get(position);
        if (part != null) {
            int[] colors = dark() ? SPEAKING_DARK : SPEAKING_LIGHT;
            SpannableString spoken = new SpannableString(block.text());
            spoken.setSpan(new BackgroundColorSpan(colors[0]), part[0], part[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            spoken.setSpan(new ForegroundColorSpan(colors[1]), part[0], part[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            spoken.setSpan(new UnderlineSpan(), part[0], part[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text.setText(spoken);
        } else {
            text.setText(block.text());
        }
        if (block.kind() == Kind.TEXT && audio.get(block.commentaryId()) != null) {
            text.setOnTouchListener((view, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    touchX = event.getX();
                    touchY = event.getY();
                }
                return false;
            });
            text.setOnClickListener(view -> playFrom(block, text.getOffsetForPosition(touchX, touchY)));
        } else {
            text.setOnTouchListener(null);
            text.setOnClickListener(null);
            text.setClickable(false);
        }
        return text;
    }

    private LinearLayout actionRow() {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(dp(20), 0, dp(20), dp(4));
        Button button = new Button(this);
        button.setAllCaps(false);
        row.addView(button);
        return row;
    }

    private boolean dark() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
