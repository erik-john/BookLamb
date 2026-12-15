package com.library.manager.ui;

import android.os.Bundle;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import com.library.manager.R;
import com.library.manager.service.PurchaseValidation;
import com.library.manager.service.SaleStore;
import com.library.manager.service.SaleStore.Batch;
import com.library.manager.service.SaleStore.Rate;
import com.library.manager.service.SaleStore.Sort;
import com.library.manager.util.AvatarHelper;
import com.library.manager.util.DateUtils;
import com.library.manager.util.MoneyUtils;
import com.library.manager.util.UiUtils;
import java.math.BigInteger;
import java.math.BigDecimal;
import java.util.List;

/** Stock list with search and sorting, and sale form for a selected batch. */
public class OverviewActivity extends LocalizedActivity {
    private SaleStore store;
    private LinearLayout root, results;
    private String searchQuery = "";
    private Sort sort = Sort.DATE;
    private boolean soldTab;
    private Button remainingTab, soldTabButton;
    private static final int SORT_DATE = 211, SORT_SUPPLIER = 212;
    private Batch selected;
    private Rate displayedRate;
    private EditText quantity, price;
    private RadioGroup currencies;
    private String saleDate;
    private boolean saving;
    private static final int USD = 201, RMB = 202;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            store = new SaleStore(this);
            if (state != null) {
                soldTab = state.getBoolean("inventory_sold", false);
                searchQuery = state.getString("inventory_query", "");
                sort = state.getBoolean("inventory_sort_supplier", false) ? Sort.SUPPLIER : Sort.DATE;
            }
            if (state != null && state.getLong("batch", 0) != 0) {
                Batch b = store.batch(state.getLong("batch"));
                if (b != null && b.stock > 0) {
                    showSale(b, state.getString("quantity"), state.getString("price"),
                            state.getString("currency"));
                    return;
                }
            }
            showList();
        } catch (Exception e) {
            error(e);
            finish();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (store != null && selected == null && results != null && !isFinishing()) refreshList();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("inventory_sold", soldTab);
        state.putString("inventory_query", searchQuery);
        state.putBoolean("inventory_sort_supplier", sort == Sort.SUPPLIER);
        if (selected != null) {
            state.putLong("batch", selected.id);
            state.putString("quantity", quantity.getText().toString());
            state.putString("price", price.getText().toString());
            state.putString("currency", currency());
        }
        super.onSaveInstanceState(state);
    }

    @Override public void onBackPressed() {
        if (saving) return;
        if (selected != null) showList();
        else super.onBackPressed();
    }

    private int dp(int n) { return UiUtils.dp(this, n); }
    private TextView text(String s, int size) { return UiUtils.text(this, s, size); }
    private LinearLayout row() { return UiUtils.row(this); }
    private LinearLayout column() { return UiUtils.column(this); }
    private void weight(LinearLayout row, View view) { UiUtils.addWeighted(row, view); }
    private void space(LinearLayout group, int n) { UiUtils.space(this, group, n); }

    private void base(int title) {
        setTitle(title);
        root = column();
        root.setPadding(dp(6), dp(6), dp(6), dp(6));
        root.setBackgroundColor(UiUtils.BACKGROUND_COLOR);
        root.setFocusableInTouchMode(true);
        setContentView(root);
        LinearLayout header = row();
        ImageButton back = UiUtils.icon(this, R.drawable.ic_back_arrow,
                R.drawable.settings_back_circle, R.string.back);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onBackPressed(); }
        });
        header.addView(back);
        weight(header, text("  " + getString(title), 20));
        root.addView(header);
    }

    private void showList() {
        selected = null;
        base(R.string.overview);
        space(root, 8);

        LinearLayout tabs = row();
        remainingTab = tabButton(R.string.inv_tab_remaining, false);
        soldTabButton = tabButton(R.string.inv_tab_sold, true);
        weight(tabs, remainingTab);
        weight(tabs, soldTabButton);
        root.addView(tabs);
        updateTabs();

        final EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(16);
        search.setInputType(InputType.TYPE_CLASS_TEXT);
        search.setHint(R.string.inv_search_hint);
        search.setContentDescription(getString(R.string.inv_search_hint));
        search.setMinHeight(dp(48));
        search.setText(searchQuery);
        root.addView(search, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout sortRow = row();
        sortRow.addView(text(getString(R.string.inv_sort_by), 14));
        RadioGroup choices = new RadioGroup(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        RadioButton date = new RadioButton(this), supplier = new RadioButton(this);
        date.setId(SORT_DATE);
        supplier.setId(SORT_SUPPLIER);
        date.setText(R.string.inv_sort_date);
        supplier.setText(R.string.inv_sort_supplier);
        date.setTextSize(14);
        supplier.setTextSize(14);
        date.setMinHeight(dp(48));
        supplier.setMinHeight(dp(48));
        choices.addView(date);
        choices.addView(supplier);
        choices.check(sort == Sort.SUPPLIER ? SORT_SUPPLIER : SORT_DATE);
        weight(sortRow, choices);
        root.addView(sortRow);
        space(root, 4);

        results = column();
        root.addView(results, new LinearLayout.LayoutParams(-1, 0, 1));
        search.addTextChangedListener(UiUtils.watcher(new Runnable() {
            @Override public void run() {
                searchQuery = search.getText().toString();
                refreshList();
            }
        }));
        choices.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup group, int id) {
                sort = id == SORT_SUPPLIER ? Sort.SUPPLIER : Sort.DATE;
                refreshList();
            }
        });
        refreshList();
        root.requestFocus();
    }

    private Button tabButton(int label, final boolean sold) {
        Button button = new Button(this);
        button.setText(label);
        button.setMinHeight(dp(48));
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                soldTab = sold;
                updateTabs();
                refreshList();
            }
        });
        return button;
    }

    private void updateTabs() {
        remainingTab.setBackgroundColor(soldTab ? 0xffdfe5eb : 0xff347bb5);
        remainingTab.setTextColor(soldTab ? UiUtils.TEXT_COLOR : 0xffffffff);
        remainingTab.setSelected(!soldTab);
        soldTabButton.setBackgroundColor(soldTab ? 0xff347bb5 : 0xffdfe5eb);
        soldTabButton.setTextColor(soldTab ? 0xffffffff : UiUtils.TEXT_COLOR);
        soldTabButton.setSelected(soldTab);
    }

    private String amount(BigInteger minor, String currency) {
        return MoneyUtils.symbol(currency) + new BigDecimal(minor, 2).toPlainString();
    }

    /** Refresh only the result area so typing does not lose focus. */
    private void refreshList() {
        if (selected != null || results == null) return;
        results.removeAllViews();
        try {
            final boolean showSold = soldTab;
            final List<Batch> items = store.overview(searchQuery, sort, showSold);
            BigInteger count = BigInteger.ZERO, usd = BigInteger.ZERO, rmb = BigInteger.ZERO;
            for (Batch b : items) {
                count = count.add(BigInteger.valueOf(showSold ? b.sold : b.stock));
                if (showSold) {
                    usd = usd.add(b.revenueUsd());
                    rmb = rmb.add(b.revenueRmb());
                } else {
                    BigInteger value = BigInteger.valueOf(b.cost).multiply(BigInteger.valueOf(b.stock));
                    if ("USD".equals(b.currency)) usd = usd.add(value);
                    else rmb = rmb.add(value);
                }
            }
            LinearLayout summary = column();
            summary.setBackgroundColor(0xffe1e8ef);
            summary.setPadding(dp(12), dp(8), dp(12), dp(8));
            LinearLayout counts = row();
            weight(counts, metric(R.string.inv_batches, Integer.toString(items.size())));
            weight(counts, metric(showSold ? R.string.inv_sold_books : R.string.inv_remaining, count.toString()));
            summary.addView(counts);
            space(summary, 4);
            summary.addView(text(getString(showSold ? R.string.inv_sales_value : R.string.inv_inventory_value), 14));
            LinearLayout amounts = row();
            weight(amounts, moneyMetric("USD", amount(usd, "USD")));
            weight(amounts, moneyMetric("RMB", amount(rmb, "RMB")));
            summary.addView(amounts);
            results.addView(summary);
            space(results, 6);
            if (items.isEmpty()) {
                TextView empty = text(getString(searchQuery.trim().length() == 0
                        ? (showSold ? R.string.inv_sold_empty : R.string.inv_empty)
                        : R.string.inv_tab_no_matches), 16);
                empty.setPadding(dp(8), dp(16), dp(8), dp(8));
                results.addView(empty);
                return;
            }
            ListView list = new ListView(this);
            list.setDivider(new android.graphics.drawable.ColorDrawable(UiUtils.BACKGROUND_COLOR));
            list.setDividerHeight(dp(4));
            list.setAdapter(new BaseAdapter() {
                @Override public int getCount() { return items.size(); }
                @Override public Object getItem(int p) { return items.get(p); }
                @Override public long getItemId(int p) { return items.get(p).id; }
                @Override public boolean hasStableIds() { return true; }
                @Override public View getView(int p, View old, ViewGroup parent) {
                    return batchRow(items.get(p), showSold);
                }
            });
            results.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        } catch (Exception e) {
            error(e);
        }
    }

    private LinearLayout metric(int label, String value) {
        LinearLayout box = column();
        box.addView(text(getString(label), 13));
        TextView n = text(value, 23);
        n.setTypeface(null, Typeface.BOLD);
        box.addView(n);
        return box;
    }

    private LinearLayout moneyMetric(String currency, String value) {
        LinearLayout box = column();
        box.addView(text(currency, 13));
        TextView n = text(value, 17);
        n.setTextColor(UiUtils.ACCENT_COLOR);
        n.setTypeface(null, Typeface.BOLD);
        box.addView(n);
        return box;
    }

    private View batchRow(final Batch b, boolean showSold) {
        LinearLayout card = column();
        card.setBackgroundColor(0xffffffff);
        card.setPadding(dp(8), dp(4), dp(8), dp(4));
        LinearLayout top = row();
        TextView title = text(b.title, 17);
        title.setTypeface(null, Typeface.BOLD);
        weight(top, title);
        top.addView(text(b.date, 12));
        card.addView(top);
        LinearLayout mid = row();
        mid.addView(AvatarHelper.create(this, b.supplierId, b.supplier, 24, 13, 6));
        weight(mid, text(b.supplier, 14));
        mid.addView(text(MoneyUtils.format(b.cost, b.currency), 14));
        card.addView(mid);
        LinearLayout bottom = row();
        TextView count = text(getString(showSold ? R.string.inv_sold_count : R.string.inv_stock, showSold ? b.sold : b.stock), 17);
        count.setTextColor(UiUtils.ACCENT_COLOR);
        count.setTypeface(null, Typeface.BOLD);
        weight(bottom, count);
        if (showSold) {
            LinearLayout revenue = column();
            if (b.revenueUsd().signum() != 0 || b.revenueRmb().signum() == 0)
                revenue.addView(text(amount(b.revenueUsd(), "USD"), 14));
            if (b.revenueRmb().signum() != 0)
                revenue.addView(text(amount(b.revenueRmb(), "RMB"), 14));
            bottom.addView(revenue);
            card.addView(bottom);
            return card;
        }
        Button sell = new Button(this);
        sell.setText(R.string.inv_sell);
        sell.setContentDescription(getString(R.string.inv_sell_book, b.title, b.supplier));
        sell.setTextColor(0xffffffff);
        sell.setTextSize(14);
        sell.setMinHeight(dp(48));
        sell.setMinWidth(dp(80));
        sell.setBackgroundResource(R.drawable.tile_overview);
        sell.setFocusable(false);
        sell.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    Batch current = store.batch(b.id);
                    if (current == null || current.stock <= 0) {
                        toast(R.string.inv_insufficient);
                        showList();
                    } else {
                        android.view.inputmethod.InputMethodManager keyboard =
                                (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                        if (keyboard != null) keyboard.hideSoftInputFromWindow(v.getWindowToken(), 0);
                        showSale(current, "1", "", current.currency);
                    }
                } catch (Exception e) { error(e); }
            }
        });
        bottom.addView(sell, new LinearLayout.LayoutParams(-2, dp(48)));
        card.addView(bottom);
        return card;
    }

    private void showSale(Batch batch, String qty, String unitPrice, String initialCurrency) {
        displayedRate = store.currentRate();
        selected = batch;
        results = null;
        saleDate = DateUtils.today();
        base(R.string.inv_new_sale);
        ScrollView scroll = new ScrollView(this);
        LinearLayout form = column();
        form.setPadding(dp(8), dp(12), dp(8), dp(16));
        scroll.addView(form);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        form.addView(text(getString(R.string.p_title), 14));
        TextView name = text(batch.title, 20);
        name.setTypeface(null, Typeface.BOLD);
        form.addView(name);
        space(form, 12);
        LinearLayout details = column();
        details.setBackgroundColor(0xffe1e8ef);
        details.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout supplier = row();
        weight(supplier, text(getString(R.string.p_supplier), 14));
        supplier.addView(AvatarHelper.create(this, batch.supplierId, batch.supplier, 24, 13, 6));
        TextView supplierName = text(batch.supplier, 14);
        supplierName.setMaxWidth(dp(180));
        supplier.addView(supplierName);
        details.addView(supplier);
        detail(details, R.string.inv_purchase_price, MoneyUtils.format(batch.cost, batch.currency));
        detail(details, R.string.p_date, batch.date);
        TextView stock = text(getString(R.string.inv_available, batch.stock), 18);
        stock.setTextColor(UiUtils.ACCENT_COLOR);
        details.addView(stock);
        form.addView(details);
        space(form, 16);
        form.addView(text(getString(R.string.inv_sale_qty), 14));
        quantity = input(qty, InputType.TYPE_CLASS_NUMBER);
        form.addView(quantity);
        space(form, 16);
        LinearLayout fields = row(), pcol = column(), ccol = column();
        pcol.setPadding(0, 0, dp(6), 0);
        pcol.addView(text(getString(R.string.inv_sale_price), 14));
        price = input(unitPrice, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        pcol.addView(price);
        weight(fields, pcol);
        ccol.addView(text(getString(R.string.currency), 14));
        currencies = new RadioGroup(this);
        currencies.setOrientation(LinearLayout.HORIZONTAL);
        RadioButton usd = new RadioButton(this), rmb = new RadioButton(this);
        usd.setId(USD); rmb.setId(RMB);
        usd.setText("USD ($)"); rmb.setText("RMB (¥)");
        currencies.addView(usd); currencies.addView(rmb);
        currencies.check("USD".equals(initialCurrency) ? USD : RMB);
        currencies.setMinimumHeight(dp(48));
        ccol.addView(currencies);
        fields.addView(ccol, new LinearLayout.LayoutParams(-2, -2));
        form.addView(fields);
        space(form, 12);
        final TextView rate = text("", 14);
        final TextView total = text("", 20);
        total.setTextColor(UiUtils.ACCENT_COLOR);
        final TextView remaining = text("", 14);
        form.addView(rate);
        space(form, 10);
        form.addView(total);
        form.addView(remaining);
        space(form, 12);
        form.addView(text(getString(R.string.inv_sale_date, saleDate), 16));
        space(form, 16);
        final Button save = new Button(this);
        save.setText(R.string.inv_save);
        save.setTextColor(0xffffffff);
        save.setMinHeight(dp(48));
        save.setBackgroundResource(R.drawable.purchase_save_bg);
        form.addView(save);
        final Runnable calc = new Runnable() {
            @Override public void run() {
                rate.setText(displayedRate != null ? getString(R.string.inv_rate,
                        MoneyUtils.formatRate(displayedRate.scaled)) : getString(
                        currency().equals(selected.currency) ? R.string.inv_rate_optional : R.string.inv_rate_required));
                rate.setTextColor(displayedRate == null && !currency().equals(selected.currency)
                        ? 0xffb3261e : UiUtils.TEXT_COLOR);
                try {
                    int n = PurchaseValidation.quantity(quantity.getText().toString());
                    boolean fits = n <= selected.stock;
                    remaining.setText(fits ? getString(R.string.inv_after, selected.stock - n)
                            : getString(R.string.inv_insufficient));
                    remaining.setTextColor(fits ? UiUtils.TEXT_COLOR : 0xffb3261e);
                    long p = PurchaseValidation.price(price.getText().toString());
                    total.setText(getString(R.string.p_total) + ": " + MoneyUtils.format(
                            PurchaseValidation.total(n, p), currency()));
                } catch (PurchaseValidation.Failure e) {
                    total.setText(getString(R.string.p_total) + ": —");
                    if (e.reason == PurchaseValidation.Reason.QUANTITY) remaining.setText("");
                }
            }
        };
        quantity.addTextChangedListener(UiUtils.watcher(calc));
        price.addTextChangedListener(UiUtils.watcher(calc));
        currencies.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup g, int id) { calc.run(); }
        });
        calc.run();
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { register(save); }
        });
        root.requestFocus();
    }

    private EditText input(String value, int type) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setInputType(type);
        edit.setText(value == null ? "" : value);
        edit.setMinHeight(dp(48));
        return edit;
    }

    private void detail(LinearLayout parent, int label, String value) {
        LinearLayout line = row();
        weight(line, text(getString(label), 14));
        line.addView(text(value, 14));
        parent.addView(line);
    }

    private String currency() { return currencies.getCheckedRadioButtonId() == USD ? "USD" : "RMB"; }

    private void register(Button save) {
        if (saving || selected == null) return;
        int n;
        long p;
        try {
            n = PurchaseValidation.quantity(quantity.getText().toString());
            if (n > selected.stock) {
                fieldError(quantity, R.string.inv_insufficient);
                return;
            }
        } catch (PurchaseValidation.Failure e) {
            fieldError(quantity, R.string.p_qty_invalid);
            return;
        }
        try {
            p = PurchaseValidation.price(price.getText().toString());
            PurchaseValidation.total(n, p);
        } catch (PurchaseValidation.Failure e) {
            fieldError(price, e.reason == PurchaseValidation.Reason.AMOUNT_OVERFLOW
                    ? R.string.inv_amount_overflow : R.string.p_price_invalid);
            return;
        }
        saving = true;
        save.setEnabled(false);
        try {
            store.save(selected, n, p, currency(), saleDate, displayedRate);
        } catch (SaleStore.Failure e) {
            switch (e.reason) {
                case STOCK: toast(R.string.inv_insufficient); refreshForm(); break;
                case RATE_REQUIRED: toast(R.string.inv_rate_required); break;
                case CHANGED: toast(R.string.inv_changed); refreshForm(); break;
                case DATE: toast(R.string.inv_date_changed); refreshForm(); break;
            }
            return;
        } catch (Exception e) {
            error(e);
            return;
        } finally {
            saving = false;
            save.setEnabled(true);
        }
        // Clear the form only after a successful transaction; a second tap cannot resave it.
        android.view.inputmethod.InputMethodManager keyboard =
                (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (keyboard != null) keyboard.hideSoftInputFromWindow(save.getWindowToken(), 0);
        toast(R.string.inv_saved);
        showList();
    }

    private void refreshForm() {
        try {
            Batch current = store.batch(selected.id);
            if (current == null || current.stock <= 0) showList();
            else showSale(current, quantity.getText().toString(), price.getText().toString(), currency());
        } catch (Exception e) { error(e); }
    }

    private void fieldError(EditText field, int message) {
        field.setError(getString(message));
        field.requestFocus();
    }
    private void toast(int message) { Toast.makeText(this, message, Toast.LENGTH_LONG).show(); }
    private void error(Exception e) {
        android.util.Log.e("LibraryManager", "Inventory or sale operation failed", e);
        toast(R.string.inv_error);
    }
}
