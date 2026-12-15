package com.library.manager.ui;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import android.text.InputType;
import com.library.manager.R;
import com.library.manager.service.SettingsStore;

public class SettingsActivity extends LocalizedActivity {
    private SettingsStore store;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_settings);
        setTitle(R.string.settings);
        findViewById(R.id.settings_back).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        try {
            store = new SettingsStore(this);
            refresh();
        } catch (Exception e) {
            error();
            return;
        }
        findViewById(R.id.language_row).setEnabled(true);
        findViewById(R.id.rate_row).setEnabled(true);
        findViewById(R.id.language_row).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                chooseLanguage();
            }
        });
        findViewById(R.id.rate_row).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                editRate();
            }
        });
    }
    private void refresh() {
        ((TextView)findViewById(R.id.language_value)).setText("zh_CN".equals(store.language()) ? "简体中文":"English");
        Long n = store.currentRate();
        ((TextView)findViewById(R.id.rate_value)).setText(n == null ? getString(R.string.rate_unset):"1 USD = "+SettingsStore.formatRate(n)+" RMB");
    }
    private void error() {
        Toast.makeText(this, R.string.settings_error, Toast.LENGTH_LONG).show();
    }
    private void chooseLanguage() {
        new AlertDialog.Builder(this).setTitle(R.string.language).setSingleChoiceItems(new String[] {
            "English", "简体中文"
        }, "zh_CN".equals(store.language()) ? 1:0, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int which) {
                try {
                    store.setLanguage(which == 0 ? "en":"zh_CN");
                    d.dismiss();
                    recreate();
                } catch (Exception e) {
                    error();
                }
            }
        }).setNegativeButton(android.R.string.cancel, null).show();
    }
    private void editRate() {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Long n = store.currentRate();
        if (n != null)input.setText(SettingsStore.formatRate(n));
        final AlertDialog d = new AlertDialog.Builder(this).setTitle(R.string.exchange_rate).setMessage(R.string.rate_hint).setView(input).setPositiveButton(R.string.save, null).setNegativeButton(android.R.string.cancel, null).create();
        d.show();
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                long rate;
                try {
                    rate = SettingsStore.parseRate(input.getText().toString());
                } catch (RuntimeException e) {
                    input.setError(getString(R.string.rate_invalid));
                    return;
                }
                try {
                    store.saveRate(rate);
                    refresh();
                    d.dismiss();
                } catch (Exception e) {
                    error();
                }
            }
        });
    }
}
