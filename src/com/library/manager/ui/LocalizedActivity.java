package com.library.manager.ui;

import android.app.Activity;
import android.os.Bundle;
import android.content.res.Configuration;
import android.util.Log;
import java.util.Locale;
import com.library.manager.service.SettingsStore;

public class LocalizedActivity extends Activity {
    private String applied;
    private String selected() {
        try {
            return new SettingsStore(this).language();
        } catch (Exception e) {
            Log.e("LibraryManager", "Language read failed", e);
            return "en";
        }
    }
    @Override protected void onCreate(Bundle state) {
        applied = selected();
        Locale locale = "zh_CN".equals(applied) ? Locale.SIMPLIFIED_CHINESE:Locale.ENGLISH;
        Configuration config = new Configuration(getResources().getConfiguration());
        config.setLocale(locale);
        getResources().updateConfiguration(config, getResources().getDisplayMetrics());
        super.onCreate(state);
    }
    @Override protected void onResume() {
        super.onResume();
        if (!selected().equals(applied))recreate();
    }
}
