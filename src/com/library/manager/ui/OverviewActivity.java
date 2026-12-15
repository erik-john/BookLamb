package com.library.manager.ui;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import com.library.manager.R;

public class OverviewActivity extends LocalizedActivity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle(R.string.overview);
        setContentView(R.layout.activity_placeholder);
        findViewById(R.id.back).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
    }
}
