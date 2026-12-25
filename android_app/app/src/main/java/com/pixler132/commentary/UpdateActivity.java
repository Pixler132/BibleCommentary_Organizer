package com.pixler132.commentary;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Downloads from the PC (ADR-0012 chunk 5): the status and Update / Stop. Everything downloads; no choices. */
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

        // No choices here (owner, 2026-12-25): every commentary downloads, and the PC is found by itself.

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
