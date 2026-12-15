package com.library.manager.ui;

import com.library.manager.util.AvatarHelper;
import com.library.manager.util.UiUtils;
import android.app.AlertDialog;
import android.os.Bundle;
import android.database.Cursor;
import android.view.View;
import android.view.ViewGroup;
import android.view.Gravity;
import android.widget.*;
import android.text.InputType;
import android.util.Log;
import com.library.manager.R;
import com.library.manager.service.SupplierStore;

public class SuppliersActivity extends LocalizedActivity {
    private SupplierStore store;
    private LinearLayout rows;
    private TextView count;
    private int dp(int n) {
        return UiUtils.dp(this, n);
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle(R.string.suppliers);
        setContentView(R.layout.activity_suppliers);
        rows = (LinearLayout)findViewById(R.id.supplier_rows);
        count = (TextView)findViewById(R.id.supplier_count);
        findViewById(R.id.supplier_back).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        final View add = findViewById(R.id.supplier_add);
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                edit(0, "");
            }
        });
        try {
            store = new SupplierStore(this);
            refresh();
        } catch (Exception e) {
            add.setEnabled(false);
            error(e);
        }
    }
    private void error(Exception e) {
        Log.e("LibraryManager", "Supplier operation failed", e);
        Toast.makeText(this, R.string.supplier_error, Toast.LENGTH_LONG).show();
    }
    private ImageButton action(int icon, int label) {
        return UiUtils.icon(this, icon, android.R.drawable.list_selector_background, label);
    }
    private TextView avatar(long id, String name) {
        return AvatarHelper.create(this, id, name, 36, 18, 8);
    }
    private void refresh() {
        Cursor c = store.list();
        try {
            rows.removeAllViews();
            count.setText(getString(R.string.supplier_count, c.getCount()));
            int i = 0;
            while (c.moveToNext()) {
                final long id = c.getLong(0);
                final String name = c.getString(1);
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(8), 0, 0, 0);
                row.setBackgroundColor(0xffffffff);
                TextView t = new TextView(this);
                i++;
                row.addView(avatar(id, name));
                t.setText(name);
                t.setTextSize(16);
                t.setTextColor(UiUtils.TEXT_COLOR);
                row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                ImageButton edit = action(R.drawable.ic_supplier_edit, R.string.supplier_edit);
                edit.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        edit(id, name);
                    }
                });
                row.addView(edit);
                ImageButton del = action(R.drawable.ic_supplier_delete, R.string.supplier_delete);
                del.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        confirm(id, name);
                    }
                });
                row.addView(del);
                rows.addView(row);
                View line = new View(this);
                line.setBackgroundColor(0xffd5d9de);
                rows.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
            }
            if (i == 0) {
                TextView empty = new TextView(this);
                empty.setText(R.string.supplier_empty);
                empty.setPadding(dp(12), dp(12), dp(12), dp(12));
                rows.addView(empty);
            }
        } finally {
            c.close();
        }
    }
    private void edit(final long id, String name) {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint(R.string.supplier_name);
        input.setText(name);
        input.setSelection(input.length());
        final AlertDialog d = new AlertDialog.Builder(this).setTitle(id == 0 ? R.string.supplier_add:R.string.supplier_edit).setView(input).setNegativeButton(android.R.string.cancel, null).setPositiveButton(R.string.save, null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String s = input.getText().toString().trim();
                if (s.length() == 0) {
                    input.setError(getString(R.string.supplier_required));
                    return;
                }
                try {
                    store.save(id, s);
                    d.dismiss();
                    refresh();
                } catch (Exception e) {
                    error(e);
                }
            }
        });
    }
    private void confirm(final long id, String name) {
        new AlertDialog.Builder(this).setTitle(R.string.supplier_delete).setMessage(getString(R.string.supplier_confirm, name)).setNegativeButton(android.R.string.cancel, null).setPositiveButton(R.string.supplier_delete, new android.content.DialogInterface.OnClickListener() {
            public void onClick(android.content.DialogInterface d, int which) {
                try {
                    if (!store.remove(id)) {
                        new AlertDialog.Builder(SuppliersActivity.this).setMessage(R.string.supplier_has_stock).setPositiveButton(android.R.string.ok, null).show();
                    } else refresh();
                } catch (Exception e) {
                    error(e);
                }
            }
        }).show();
    }
}
