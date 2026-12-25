package com.pixler132.commentary;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Downloads from the PC (ADR-0012 chunk 5): the status, Update / Stop, which commentaries, the PC's address. */
public class UpdateActivity extends Activity implements Updater.Listener {
    /** Manifest.permission.ACCESS_LOCAL_NETWORK: from API 37 the app needs it to reach the PC (ADR-0012). */
    private static final String LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK";
    private Updater updater;
    private TextView status;
    private Button button;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        updater = Updater.get(this);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        column.setPadding(pad, pad, pad, pad);

        status = text(18);
        column.addView(status);
        button = new Button(this);
        button.setOnClickListener(v -> {
            if (updater.running()) {
                updater.stop();
            } else if (Build.VERSION.SDK_INT >= 37
                    && checkSelfPermission(LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[] {LOCAL_NETWORK}, 1);  // Update starts once it is granted
            } else {
                updater.start();
            }
        });
        column.addView(button);

        column.addView(heading(getString(R.string.update_commentaries)));
        Map<String, String> titles = commentaryTitles();
        if (titles.isEmpty()) {
            column.addView(text(15, getString(R.string.update_all_until_database)));
        }
        Set<String> chosen = Settings.commentaries(this);
        List<CheckBox> boxes = new ArrayList<>();
        for (Map.Entry<String, String> commentary : titles.entrySet()) {
            CheckBox box = new CheckBox(this);
            box.setText(commentary.getValue());
            box.setTag(commentary.getKey());
            box.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
            box.setChecked(chosen == null || chosen.contains(commentary.getKey()));
            box.setOnCheckedChangeListener((view, checked) -> {
                Set<String> codes = new HashSet<>();
                for (CheckBox b : boxes) {
                    if (b.isChecked()) {
                        codes.add((String) b.getTag());
                    }
                }
                // All ticked means "all", so commentaries added to the database later come too.
                Settings.setCommentaries(this, codes.size() == boxes.size() ? null : codes);
            });
            boxes.add(box);
            column.addView(box);
        }
        column.addView(text(14, getString(R.string.update_commentaries_note)));

        column.addView(heading(getString(R.string.update_address)));
        column.addView(text(15, getString(R.string.update_address_note)));
        EditText address = new EditText(this);
        address.setSingleLine(true);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setHint("192.168.1.8");
        address.setText(Settings.address(this));
        address.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { Settings.setAddress(UpdateActivity.this, s.toString()); }
        });
        column.addView(address);

        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(column);
        setContentView(scroll);
    }

    @Override
    protected void onStart() {
        super.onStart();
        updater.addListener(this);
        changed();
    }

    @Override
    protected void onStop() {
        updater.removeListener(this);
        super.onStop();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            updater.start();
        }
    }

    @Override
    public void changed() {
        String ready = updater.running() ? null : updater.available();
        status.setText(ready != null ? ready + "\n\n" + updater.status() : updater.status());
        button.setText(updater.running() ? R.string.update_stop : R.string.update_check);
    }

    /** code -> title, from the database on the card; empty when there is none yet. */
    private Map<String, String> commentaryTitles() {
        Map<String, String> titles = new LinkedHashMap<>();
        SQLiteDatabase db = Library.open(this);
        if (db != null) {
            try (Cursor c = db.rawQuery("SELECT code, title FROM commentary ORDER BY title", null)) {
                while (c.moveToNext()) {
                    titles.put(c.getString(0), c.getString(1));
                }
            }
        }
        return titles;
    }

    private TextView heading(String words) {
        TextView view = text(15, words);
        view.setAllCaps(true);
        view.setPadding(0, dp(24), 0, dp(6));
        return view;
    }

    private TextView text(int sp, String words) {
        TextView view = text(sp);
        view.setText(words);
        return view;
    }

    private TextView text(int sp) {
        TextView view = new TextView(this);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
