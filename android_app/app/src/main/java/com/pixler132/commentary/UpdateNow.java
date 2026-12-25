package com.pixler132.commentary;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.widget.Toast;

/**
 * The yellow "!" starts the update at once, without the Updates page (owner, 2026-12-25): a short note when it
 * starts and one with the result when it ends. A new app build installs itself at the end (ADR-0017).
 */
final class UpdateNow {
    private static final String LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK";

    private UpdateNow() {}

    static void start(Context context) {
        Context app = context.getApplicationContext();
        if (Build.VERSION.SDK_INT >= 37 && app.checkSelfPermission(LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
            // The permission can only be asked for from a screen: the Updates page asks, then updates.
            context.startActivity(new Intent(context, UpdateActivity.class));
            return;
        }
        Updater updater = Updater.get(app);
        if (updater.running()) {
            Toast.makeText(app, R.string.update_running, Toast.LENGTH_SHORT).show();
            return;
        }
        updater.addListener(new Updater.Listener() {
            private boolean seenRunning;

            @Override
            public void changed() {
                if (updater.running()) {
                    seenRunning = true;
                } else if (seenRunning) {
                    updater.removeListener(this);
                    Toast.makeText(app, updater.status(), Toast.LENGTH_LONG).show();
                }
            }
        });
        updater.start();
        Toast.makeText(app, R.string.update_started, Toast.LENGTH_SHORT).show();
    }
}
