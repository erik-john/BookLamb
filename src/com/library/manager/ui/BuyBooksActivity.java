package com.library.manager.ui;

import com.library.manager.util.AvatarHelper;
import com.library.manager.util.DateUtils;
import com.library.manager.util.MoneyUtils;
import com.library.manager.util.UiUtils;
import android.app.*;
import android.os.*;
import android.database.Cursor;
import android.view.*;
import android.widget.*;
import android.text.*;
import com.library.manager.R;
import com.library.manager.service.PurchaseStore;
import com.library.manager.service.PurchaseValidation;
import com.library.manager.service.PurchaseValidation.Failure;
import static com.library.manager.service.PurchaseValidation.*;
import java.util.*;

public class BuyBooksActivity extends LocalizedActivity {
    private PurchaseStore store;
    private LinearLayout root, rows;
    private EditText search;
    private TextView count;
    private String from = "0001-01-01", to = "9999-12-31", query = "";
    private int dp(int x) {
        return UiUtils.dp(this, x);
    }
    private String s(int id) {
        return getString(id);
    }
    private LinearLayout column() {
        return UiUtils.column(this);
    }
    private LinearLayout row() {
        return UiUtils.row(this);
    }
    private TextView text(String value, int size) {
        return UiUtils.text(this, value, size);
    }
    private void weight(LinearLayout l, View v) {
        UiUtils.addWeighted(l, v);
    }
    private ImageButton icon(int image, int bg, int label) {
        return UiUtils.icon(this, image, bg, label);
    }
    private void base(String title, boolean list) {
        root = column();
        root.setPadding(dp(6), dp(6), dp(6), dp(6));
        root.setBackgroundColor(UiUtils.BACKGROUND_COLOR);
        setContentView(root);
        LinearLayout h = row();
        ImageButton back = icon(R.drawable.ic_back_arrow, R.drawable.settings_back_circle, R.string.p_back);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (rows == null)showList();
                else finish();
            }
        });
        h.addView(back);
        TextView t = text("  "+title, 20);
        weight(h, t);
        if (list) {
            ImageButton add = icon(R.drawable.ic_purchase_add, R.drawable.supplier_add_circle, R.string.p_new);
            add.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    form(0, 0, "", 1, 0, "RMB");
                }
            });
            h.addView(add);
        }
        root.addView(h);
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            store = new PurchaseStore(this);
            showList();
        } catch (Exception e) {
            error(e);
            finish();
        }
    }
    private void error(Exception e) {
        if (e instanceof Failure) {
            Toast.makeText(this, message((Failure)e), Toast.LENGTH_LONG).show();
            return;
        }
        android.util.Log.e("LibraryManager", "Purchase", e);
        Toast.makeText(this, R.string.p_error, Toast.LENGTH_LONG).show();
    }
    private int message(Failure e) {
        switch (e.reason) {
            case DATE_RANGE:return R.string.p_invalid_dates;
            case SUPPLIER:return R.string.p_supplier_required;
            case TITLE:return R.string.p_title_required;
            case QUANTITY:return R.string.p_qty_invalid;
            case PRICE:return R.string.p_price_invalid;
            case CURRENCY:return R.string.p_currency_invalid;
            case AMOUNT_OVERFLOW:return R.string.p_amount_overflow;
            case MERGE_QUANTITY:return R.string.p_merge_quantity;
            case DUPLICATE:return R.string.p_duplicate_correction;
            case LOCKED:return R.string.p_sold_locked;
            case BELOW_SOLD:return R.string.p_below_sold;
            case NOT_EDITABLE:return R.string.p_not_editable;
            default:return R.string.p_error;
        }
    }
    private void fieldError(EditText field, Failure failure) {
        field.setError(s(message(failure)));
        field.requestFocus();
    }
    private TextWatcher watcher(final Runnable r) {
        return UiUtils.watcher(r);
    }
    private void showList() {
        base(s(R.string.buy_books), true);
        search = new EditText(this);
        search.setSingleLine(true);
        search.setHint(R.string.p_search);
        search.setText(query);
        root.addView(search);
        LinearLayout dates = row();
        Button start = new Button(this), end = new Button(this);
        start.setText(from.equals("0001-01-01") ? s(R.string.p_from):from);
        end.setText(to.equals("9999-12-31") ? s(R.string.p_to):to);
        weight(dates, start);
        weight(dates, end);
        root.addView(dates);
        start.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pick(true);
            }
        });
        end.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                pick(false);
            }
        });
        count = text("", 13);
        root.addView(count);
        ScrollView scroll = new ScrollView(this);
        rows = column();
        scroll.addView(rows);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        search.addTextChangedListener(watcher(new Runnable() {
            public void run() {
                query = search.getText().toString();
                refresh();
            }
        }));
        refresh();
    }
    private void pick(final boolean start) {
        Calendar c = Calendar.getInstance();
        new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            public void onDateSet(DatePicker p, int y, int m, int d) {
                String date = DateUtils.fromDatePicker(y, m, d);
                try {
                    dateRange(start ? date:from, start ? to:date);
                } catch (Failure e) {
                    error(e);
                    return;
                }
                if (start)from = date;
                else to = date;
                showList();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }
    private TextView avatar(long id, String name) {
        return AvatarHelper.create(this, id, name, 26, 14, 0);
    }
    private String money(long p, String c) {
        return MoneyUtils.format(p, c);
    }
    private void refresh() {
        try {
            Cursor c = store.list(query, from, to);
            try {
                rows.removeAllViews();
                count.setText(getString(R.string.p_count, c.getCount()));
                while (c.moveToNext()) {
                    final long id = c.getLong(0), supplier = c.getLong(3), price = c.getLong(5);
                    final String title = c.getString(1), currency = c.getString(6), date = c.getString(7);
                    final int qty = c.getInt(4);
                    LinearLayout card = column();
                    card.setPadding(dp(8), dp(4), dp(8), dp(4));
                    card.setBackgroundColor(-1);
                    LinearLayout top = row();
                    weight(top, text(title, 18));
                    top.addView(text(date, 12));
                    card.addView(top);
                    LinearLayout mid = row();
                    mid.addView(avatar(supplier, c.getString(2)));
                    weight(mid, text("  "+c.getString(2), 14));
                    mid.addView(text(qty+" × "+money(price, currency), 14));
                    card.addView(mid);
                    LinearLayout bottom = row();
                    weight(bottom, text(MoneyUtils.formatTotal(qty, price, currency), 16));
                    ImageButton edit = icon(R.drawable.ic_supplier_edit, android.R.drawable.list_selector_background, R.string.p_edit);
                    edit.setEnabled(date.equals(DateUtils.today()));
                    edit.setAlpha(edit.isEnabled() ? 1f:0.35f);
                    edit.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View v) {
                            form(id, supplier, title, qty, price, currency);
                        }
                    });
                    bottom.addView(edit);
                    card.addView(bottom);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                    lp.bottomMargin = dp(4);
                    rows.addView(card, lp);
                }
            } finally {
                c.close();
            }
        } catch (Exception e) {
            error(e);
        }
    }
    private void space(LinearLayout f) {
        UiUtils.space(this, f, 16);
    }
    private void loadSuppliers(Spinner spinner, ArrayList<Long> ids, long selected) {
        ids.clear();
        ids.add(0L);
        ArrayList<String> names = new ArrayList<String>();
        names.add(s(R.string.p_select_supplier));
        Cursor c = store.suppliers(selected);
        try {
            while (c.moveToNext()) {
                ids.add(c.getLong(0));
                names.add(c.getString(1));
            }
        } finally {
            c.close();
        }
        ArrayAdapter<String> a = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, names);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(a);
        spinner.setSelection(Math.max(0, ids.indexOf(selected)));
    }
    private void addSupplier(final Spinner spinner, final ArrayList<Long> ids) {
        final EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setHint(R.string.p_supplier);
        final AlertDialog dialog = new AlertDialog.Builder(this).setTitle(R.string.p_add_supplier).setView(name).setNegativeButton(android.R.string.cancel, null).setPositiveButton(android.R.string.ok, null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String n = name.getText().toString().trim();
                if (n.length() == 0) {
                    name.setError(s(R.string.p_supplier_name_required));
                    return;
                }
                try {
                    new com.library.manager.service.SupplierStore(BuyBooksActivity.this).save(0, n);
                    loadSuppliers(spinner, ids, 0);
                    spinner.setSelection(ids.size()-1);
                    dialog.dismiss();
                } catch (Exception e) {
                    error(e);
                }
            }
        });
    }
    private void form(final long id, long selected, String title, int quantity, long cost, String curr) {
        final boolean locked;
        final long sold;
        try {
            locked = id != 0 && store.hasSales(id);
            sold = id != 0 ? store.netSold(id):0;
        } catch (Exception e) {
            error(e);
            return;
        }
        final ArrayList<Long> ids = new ArrayList<Long>();
        rows = null;
        base(s(id == 0 ? R.string.p_new:R.string.p_edit), false);
        ScrollView sc = new ScrollView(this);
        LinearLayout f = column();
        f.setPadding(dp(8), dp(12), dp(8), dp(16));
        sc.addView(f);
        root.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1));
        f.addView(text(s(R.string.p_supplier), 14));
        final Spinner supplier = new Spinner(this);
        loadSuppliers(supplier, ids, selected);
        supplier.setMinimumHeight(dp(48));
        LinearLayout sr = row();
        weight(sr, supplier);
        ImageButton addSupplier = icon(R.drawable.ic_purchase_supplier_add, R.drawable.supplier_add_circle, R.string.p_add_supplier);
        addSupplier.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                addSupplier(supplier, ids);
            }
        });
        sr.addView(addSupplier);
        f.addView(sr);
        space(f);
        f.addView(text(s(R.string.p_title), 14));
        final AutoCompleteTextView book = new AutoCompleteTextView(this);
        book.setSingleLine();
        book.setThreshold(1);
        book.setText(title);
        book.setMinHeight(dp(48));
        f.addView(book);
        space(f);
        book.setAdapter(new TitleAdapter(book));
        f.addView(text(s(R.string.p_qty), 14));
        final EditText qty = new EditText(this);
        qty.setInputType(2);
        qty.setText(""+quantity);
        qty.setMinHeight(dp(48));
        f.addView(qty);
        space(f);
        LinearLayout fields = row();
        LinearLayout pcol = column(), ccol = column();
        pcol.setPadding(0, 0, dp(6), 0);
        pcol.addView(text(s(R.string.p_price), 14));
        final EditText price = new EditText(this);
        price.setInputType(8194);
        price.setText(id == 0 && cost == 0 ? "":MoneyUtils.decimal(cost));
        price.setMinHeight(dp(48));
        pcol.addView(price);
        weight(fields, pcol);
        ccol.addView(text(s(R.string.p_currency), 14));
        final RadioGroup rg = new RadioGroup(this);
        rg.setOrientation(0);
        RadioButton usd = new RadioButton(this), rmb = new RadioButton(this);
        usd.setId(101);
        rmb.setId(102);
        usd.setText("USD ($)");
        rmb.setText("RMB (¥)");
        rg.addView(usd);
        rg.addView(rmb);
        rg.check(curr.equals("USD") ? 101:102);
        rg.setMinimumHeight(dp(48));
        ccol.addView(rg);
        fields.addView(ccol, new LinearLayout.LayoutParams(-2, -2));
        f.addView(fields);
        space(f);
        final TextView total = text("", 20);
        total.setTextColor(UiUtils.ACCENT_COLOR);
        f.addView(total);
        final Runnable calc = new Runnable() {
            public void run() {
                try {
                    int n = PurchaseValidation.quantity(qty.getText().toString());
                    long p = PurchaseValidation.price(price.getText().toString());
                    total.setText(s(R.string.p_total)+": "+money(PurchaseValidation.total(n, p), rg.getCheckedRadioButtonId() == 101 ? "USD":"RMB"));
                } catch (Failure e) {
                    total.setText(s(R.string.p_total)+": —");
                }
            }
        };
        qty.addTextChangedListener(watcher(calc));
        price.addTextChangedListener(watcher(calc));
        rg.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            public void onCheckedChanged(RadioGroup g, int i) {
                calc.run();
            }
        });
        calc.run();
        space(f);
        f.addView(text(s(R.string.p_date)+": "+DateUtils.today(), 16));
        Button save = new Button(this);
        save.setText(R.string.p_save);
        space(f);
        save.setMinHeight(dp(48));
        save.setTextColor(-1);
        save.setBackgroundResource(R.drawable.purchase_save_bg);
        f.addView(save);
        if (locked) {
            supplier.setEnabled(false);
            addSupplier.setEnabled(false);
            addSupplier.setAlpha(0.35f);
            book.setEnabled(false);
            price.setEnabled(false);
            usd.setEnabled(false);
            rmb.setEnabled(false);
            TextView note = text(getString(R.string.p_locked_hint, sold), 14);
            f.addView(note, f.getChildCount()-1);
        }
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                int position = supplier.getSelectedItemPosition();
                if (position <= 0 || position >= ids.size()) {
                    error(new Failure(Reason.SUPPLIER));
                    return;
                }
                if (book.getText().toString().trim().length() == 0) {
                    fieldError(book, new Failure(Reason.TITLE));
                    return;
                }
                int n;
                long p;
                try {
                    n = PurchaseValidation.quantity(qty.getText().toString());
                    require(n >= sold, Reason.BELOW_SOLD);
                } catch (Failure e) {
                    fieldError(qty, e);
                    return;
                }
                try {
                    p = PurchaseValidation.price(price.getText().toString());
                    PurchaseValidation.total(n, p);
                } catch (Failure e) {
                    fieldError(price, e);
                    return;
                }
                int currencyId = rg.getCheckedRadioButtonId();
                if (currencyId != 101 && currencyId != 102) {
                    error(new Failure(Reason.CURRENCY));
                    return;
                }
                try {
                    store.save(id, ids.get(position), book.getText().toString(), n, p, currencyId == 101 ? "USD":"RMB");
                    showList();
                } catch (Failure e) {
                    if (e.reason == Reason.BELOW_SOLD || e.reason == Reason.MERGE_QUANTITY || e.reason == Reason.QUANTITY)fieldError(qty, e);
                    else if (e.reason == Reason.AMOUNT_OVERFLOW || e.reason == Reason.PRICE)fieldError(price, e);
                    else if (e.reason == Reason.TITLE)fieldError(book, e);
                    else error(e);
                } catch (Exception e) {
                    error(e);
                }
            }
        });
    }
    /** SQLite supplies all substring matches; no second, prefix-only filter is applied. */
    private final class TitleAdapter extends ArrayAdapter<String> {
        private final AutoCompleteTextView field;
        TitleAdapter(AutoCompleteTextView field) {
            super(BuyBooksActivity.this, android.R.layout.simple_dropdown_item_1line, new ArrayList<String>());
            this.field = field;
        }
        private final Filter titleFilter = new Filter() {
            @Override protected FilterResults performFiltering(CharSequence constraint) {
                String q = constraint == null ? "":constraint.toString();
                ArrayList<String> matches = new ArrayList<String>();
                if (containsHan(q)) {
                    Cursor cursor = null;
                    try {
                        cursor = store.titles(q);
                        while (cursor.moveToNext())matches.add(cursor.getString(0));
                    } catch (Exception e) {
                        android.util.Log.e("LibraryManager", "Book autocomplete", e);
                    } finally {
                        if (cursor != null)cursor.close();
                    }
                }
                if (matches.size() == 1 && matches.get(0).equals(q))matches.clear();
                FilterResults result = new FilterResults();
                result.values = matches;
                result.count = matches.size();
                return result;
            }
            @Override @SuppressWarnings("unchecked") protected void publishResults(CharSequence constraint, FilterResults results) {
                String q = constraint == null ? "":constraint.toString();
                if (!q.equals(field.getText().toString()) || !field.isEnabled()) {
                    results.count = 0;
                    return;
                }
                setNotifyOnChange(false);
                clear();
                if (results.values != null)addAll((ArrayList<String>)results.values);
                notifyDataSetChanged();
            }
        };
        @Override public Filter getFilter() {
            return titleFilter;
        }
    }
    @Override public void onBackPressed() {
        if (rows == null)showList();
        else super.onBackPressed();
    }
}
