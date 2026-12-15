package com.library.manager.ui;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import com.library.manager.R;
import com.library.manager.db.DatabaseHelper;
import com.library.manager.util.DateUtils;

public class MainActivity extends LocalizedActivity {
    private static final long SPLASH_DURATION_MS = 1200L;
    private static final String STATE_DASHBOARD_SHOWN = "dashboard_shown";
    private final Handler handler = new Handler();
    private boolean dashboardShown;
    private long splashUntil;
    private final Runnable openDashboard = new Runnable() {
        @Override public void run() {
            if (!isFinishing() && !dashboardShown) {
                showDashboard();
            }
        }
    };

    @Override public void onCreate(Bundle state) {
        // The manifest supplies the branded starting window. Use the normal
        // no-action-bar theme for the actual splash and Dashboard layouts.
        setTheme(android.R.style.Theme_Holo_Light_NoActionBar);
        super.onCreate(state);
        if (state != null && state.getBoolean(STATE_DASHBOARD_SHOWN)) {
            showDashboard();
        } else {
            setContentView(R.layout.activity_splash);
            splashUntil = SystemClock.uptimeMillis() + SPLASH_DURATION_MS;
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (dashboardShown) {
            refreshDate();
        } else {
            handler.removeCallbacks(openDashboard);
            handler.postAtTime(openDashboard, Math.max(splashUntil, SystemClock.uptimeMillis()));
        }
    }

    @Override protected void onPause() {
        handler.removeCallbacks(openDashboard);
        super.onPause();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(openDashboard);
        super.onDestroy();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean(STATE_DASHBOARD_SHOWN, dashboardShown);
        super.onSaveInstanceState(state);
    }

    private void showDashboard() {
        if (dashboardShown) return;
        setContentView(R.layout.activity_main);
        dashboardShown = true;
        refreshDate();
        boolean ready = false;
        try {
            DatabaseHelper.get(this).getWritableDatabase();
            ready = true;
        } catch (Exception e) {
            Log.e("LibraryManager", "Database initialization failed", e);
        }
        TextView status = (TextView) findViewById(R.id.db_status);
        status.setText(ready ? R.string.db_ready : R.string.db_error);
        status.setTextColor(Color.parseColor(ready ? "#368B69" : "#B3261E"));
        bind(R.id.overview, OverviewActivity.class, ready);
        bind(R.id.suppliers, SuppliersActivity.class, ready);
        bind(R.id.buy_books, BuyBooksActivity.class, ready);
        bind(R.id.sales, SalesActivity.class, ready);
        bind(R.id.settings, SettingsActivity.class, ready);
    }

    private void refreshDate() {
        ((TextView) findViewById(R.id.current_date)).setText(DateUtils.today());
    }

    private void bind(int id, final Class<?> screen, boolean ready) {
        View v = findViewById(id);
        v.setEnabled(ready);
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                startActivity(new Intent(MainActivity.this, screen));
            }
        });
    }
}
