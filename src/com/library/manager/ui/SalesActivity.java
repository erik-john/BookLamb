package com.library.manager.ui;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.text.InputType;
import android.content.Context;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.KeyEvent;
import android.widget.*;
import com.library.manager.R;
import com.library.manager.service.SalesHistoryStore;
import com.library.manager.service.SalesHistoryFilter;
import com.library.manager.service.SalesReport;
import com.library.manager.service.SalesHistoryStore.Transaction;
import com.library.manager.service.SalesHistoryStore.Summary;
import com.library.manager.util.AvatarHelper;
import com.library.manager.util.DateUtils;
import com.library.manager.util.MoneyUtils;
import com.library.manager.util.UiUtils;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.HashMap;
import java.text.DateFormatSymbols;
import java.util.Calendar;
import java.util.List;
import java.util.Map;

/** Read-only sales history and event-date financial reports. */
public class SalesActivity extends LocalizedActivity {
    private SalesHistoryStore store;
    private LinearLayout root;
    private ListView list;
    private boolean detail, reports;
    private long selectedId;
    private LinearLayout results;
    private int period = SalesHistoryFilter.DAILY, currency = SalesHistoryFilter.ALL;
    private String day, rangeFrom, rangeTo, search = "";
    private int monthYear, monthIndex;
    private int listPosition, listOffset;
    private static final int BLUE = 0xff347bb5, GREEN = 0xff27694f, RED = 0xffb33434;
    private static final int MUTED = 0xff667085, WHITE = 0xffffffff;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            store = new SalesHistoryStore(this);
            Calendar now = Calendar.getInstance();
            day = DateUtils.fromDatePicker(now.get(Calendar.YEAR), now.get(Calendar.MONTH),
                    now.get(Calendar.DAY_OF_MONTH));
            monthYear = now.get(Calendar.YEAR);
            monthIndex = now.get(Calendar.MONTH);
            Calendar start = (Calendar) now.clone();
            start.add(Calendar.DAY_OF_MONTH, -30);
            rangeFrom = DateUtils.fromDatePicker(start.get(Calendar.YEAR), start.get(Calendar.MONTH),
                    start.get(Calendar.DAY_OF_MONTH));
            rangeTo = day;
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            if (state != null) {
                period = state.getInt("filter_period", period);
                currency = state.getInt("filter_currency", currency);
                day = state.getString("filter_day", day);
                rangeFrom = state.getString("filter_from", rangeFrom);
                rangeTo = state.getString("filter_to", rangeTo);
                search = state.getString("filter_search", search);
                monthYear = state.getInt("filter_year", monthYear);
                monthIndex = state.getInt("filter_month", monthIndex);
                listPosition = state.getInt("sales_position", 0);
                listOffset = state.getInt("sales_offset", 0);
                selectedId = state.getLong("sales_selected", 0);
                reports = state.getBoolean("sales_reports", false);
            }
            if (selectedId != 0 && showDetail(selectedId)) return;
            showPage(reports);
        } catch (Exception e) {
            showError(e);
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        rememberPosition();
        state.putInt("sales_position", listPosition);
        state.putInt("sales_offset", listOffset);
        state.putLong("sales_selected", selectedId);
        state.putBoolean("sales_reports", reports);
        state.putInt("filter_period", period);
        state.putInt("filter_currency", currency);
        state.putString("filter_day", day);
        state.putString("filter_from", rangeFrom);
        state.putString("filter_to", rangeTo);
        state.putString("filter_search", search);
        state.putInt("filter_year", monthYear);
        state.putInt("filter_month", monthIndex);
        super.onSaveInstanceState(state);
    }

    @Override public void onBackPressed() {
        if (detail) showPage(false);
        else if (reports) { resetPosition(); showPage(false); }
        else super.onBackPressed();
    }

    private void rememberPosition() {
        if (list != null && list.getChildCount() > 0) {
            listPosition = list.getFirstVisiblePosition();
            listOffset = list.getChildAt(0).getTop();
        }
    }

    private int dp(int n) { return UiUtils.dp(this, n); }
    private TextView text(String s, int sp) { return UiUtils.text(this, s, sp); }
    private LinearLayout row() { return UiUtils.row(this); }
    private LinearLayout column() { return UiUtils.column(this); }
    private void weight(LinearLayout r, View v) { UiUtils.addWeighted(r, v); }
    private void space(LinearLayout r, int n) { UiUtils.space(this, r, n); }
    private TextView bold(String s, int sp, int color) {
        TextView v = text(s, sp);
        v.setTypeface(null, Typeface.BOLD);
        v.setTextColor(color);
        return v;
    }
    private TextView muted(String s, int sp) {
        TextView v = text(s, sp);
        v.setTextColor(MUTED);
        return v;
    }
    private String amount(BigInteger minor, String currency) {
        return MoneyUtils.symbol(currency) + new BigDecimal(minor, 2).toPlainString();
    }

    private void base(int title) {
        list = null;
        results = null;
        setTitle(title);
        root = column();
        root.setBackgroundColor(UiUtils.BACKGROUND_COLOR);
        root.setPadding(dp(6), dp(6), dp(6), dp(6));
        root.setFocusableInTouchMode(true);
        setContentView(root);
        root.requestFocus();
        LinearLayout header = row();
        ImageButton back = UiUtils.icon(this, R.drawable.ic_back_arrow,
                R.drawable.settings_back_circle, R.string.back);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onBackPressed(); }
        });
        header.addView(back);
        weight(header, text("  " + getString(title), 20));
        root.addView(header);
        space(root, 8);
    }

    private Button tab(int label, final boolean isReports) {
        Button b = new Button(this);
        b.setText(label);
        b.setMinHeight(dp(48));
        b.setTextColor(reports == isReports ? WHITE : UiUtils.TEXT_COLOR);
        b.setBackgroundColor(reports == isReports ? BLUE : 0xffdfe5eb);
        b.setSelected(reports == isReports);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (reports != isReports) {
                    resetPosition();
                    showPage(isReports);
                }
            }
        });
        return b;
    }

    private void showPage(boolean showReports) {
        try {
            detail = false;
            selectedId = 0;
            reports = showReports;
            base(R.string.sales);
            LinearLayout tabs = row();
            weight(tabs, tab(R.string.sh_history, false));
            weight(tabs, tab(R.string.sh_reports, true));
            root.addView(tabs);
            space(root, 8);
            addFilters();
            results = column();
            root.addView(results, new LinearLayout.LayoutParams(-1, 0, 1));
            refreshResults();
        } catch (Exception e) { showError(e); }
    }

    private SalesHistoryFilter currentFilter() {
        String from = day, to = day;
        if (period == SalesHistoryFilter.MONTHLY) {
            from = SalesHistoryFilter.monthStart(monthYear, monthIndex);
            to = SalesHistoryFilter.monthEnd(monthYear, monthIndex);
        } else if (period == SalesHistoryFilter.RANGE) {
            from = rangeFrom;
            to = rangeTo;
        }
        return new SalesHistoryFilter(from, to, search, currency);
    }

    private void resetPosition() {
        listPosition = 0;
        listOffset = 0;
    }

    private Button filterButton(String label, boolean selected) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(13);
        b.setMinHeight(dp(44));
        b.setMinimumHeight(dp(44));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(3), 0, dp(3), 0);
        b.setTextColor(selected ? WHITE : UiUtils.TEXT_COLOR);
        b.setBackgroundColor(selected ? BLUE : 0xffdfe5eb);
        b.setSelected(selected);
        return b;
    }

    private void addFilters() {
        LinearLayout dates = row();
        Spinner modes = new Spinner(this);
        String[] labels = {getString(R.string.sf_daily), getString(R.string.sf_monthly), getString(R.string.sf_range)};
        ArrayAdapter<String> modeAdapter = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, labels);
        modeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        modes.setAdapter(modeAdapter);
        modes.setSelection(period);
        modes.setContentDescription(getString(R.string.sf_period));
        modes.setMinimumHeight(dp(44));
        weight(dates, modes);
        modes.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position != period) {
                    period = position;
                    resetPosition();
                    showPage(reports);
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        if (period == SalesHistoryFilter.DAILY) {
            Button b = filterButton(getString(R.string.sf_date, day), false);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { pickDate(0); }
            });
            weight(dates, b);
        } else if (period == SalesHistoryFilter.MONTHLY) {
            Button b = filterButton(getString(R.string.sf_month, SalesHistoryFilter.monthStart(monthYear, monthIndex).substring(0, 7)), false);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { pickMonth(); }
            });
            weight(dates, b);
        } else {
            root.addView(dates);
            dates = row();
            Button from = filterButton(getString(R.string.sf_from, rangeFrom), false);
            Button to = filterButton(getString(R.string.sf_to, rangeTo), false);
            from.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { pickDate(1); }
            });
            to.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { pickDate(2); }
            });
            weight(dates, from);
            weight(dates, to);
        }
        root.addView(dates);
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setTextSize(15);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView view, int actionId, KeyEvent event) {
                if (actionId != EditorInfo.IME_ACTION_SEARCH) return false;
                InputMethodManager keyboard = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (keyboard != null) keyboard.hideSoftInputFromWindow(view.getWindowToken(), 0);
                root.requestFocus();
                return true;
            }
        });
        input.setHint(R.string.sf_search);
        input.setText(search);
        root.addView(input);
        LinearLayout currencies = row();
        int[] currencyLabels = {R.string.sf_all, R.string.sf_usd_usd, R.string.sf_rmb_rmb, R.string.sf_merged};
        for (int i = 0; i < currencyLabels.length; i++) {
            final int index = i;
            Button b = filterButton(getString(currencyLabels[i]), currency == i);
            b.setContentDescription(getString(currencyLabels[i]));
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (currency != index) {
                        currency = index;
                        resetPosition();
                        showPage(reports);
                    }
                }
            });
            weight(currencies, b);
        }
        root.addView(currencies);
        space(root, 4);
        input.addTextChangedListener(UiUtils.watcher(new Runnable() {
            @Override public void run() {
                search = input.getText().toString();
                resetPosition();
                refreshResults();
            }
        }));
    }

    /** Which: 0 = daily date, 1 = range start, 2 = range end. */
    private void pickDate(final int which) {
        String value = which == 0 ? day : which == 1 ? rangeFrom : rangeTo;
        String[] parts = value.split("-");
        final DatePicker picker = new DatePicker(this);
        picker.init(Integer.parseInt(parts[0]), Integer.parseInt(parts[1])-1,
                Integer.parseInt(parts[2]), null);
        // Explicit positive button avoids old Android DatePickerDialog callbacks on cancel.
        ScrollView scroll = new ScrollView(this);
        scroll.addView(picker);
        new AlertDialog.Builder(this).setTitle(R.string.sf_choose_date).setView(scroll)
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int button) {
                        picker.clearFocus();
                        String chosen = DateUtils.fromDatePicker(picker.getYear(), picker.getMonth(), picker.getDayOfMonth());
                        if ((which == 1 && !DateUtils.isOrderedRange(chosen, rangeTo))
                                || (which == 2 && !DateUtils.isOrderedRange(rangeFrom, chosen))) {
                            Toast.makeText(SalesActivity.this, R.string.sf_invalid_range, Toast.LENGTH_LONG).show();
                            return;
                        }
                        if (which == 0) day = chosen;
                        else if (which == 1) rangeFrom = chosen;
                        else rangeTo = chosen;
                        resetPosition();
                        showPage(reports);
                    }
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void pickMonth() {
        LinearLayout panel = row();
        panel.setPadding(dp(12), dp(8), dp(12), dp(8));
        final NumberPicker year = new NumberPicker(this);
        year.setMinValue(Math.min(1900, monthYear));
        year.setMaxValue(Math.max(2100, monthYear));
        year.setValue(monthYear);
        year.setWrapSelectorWheel(false);
        final NumberPicker month = new NumberPicker(this);
        month.setMinValue(1);
        month.setMaxValue(12);
        String[] names = new DateFormatSymbols(getResources().getConfiguration().locale).getShortMonths();
        String[] months = new String[12];
        System.arraycopy(names, 0, months, 0, 12);
        month.setDisplayedValues(months);
        month.setValue(monthIndex + 1);
        month.setWrapSelectorWheel(false);
        LinearLayout years = column();
        years.addView(muted(getString(R.string.sf_year_label), 14));
        years.addView(year);
        LinearLayout monthColumn = column();
        monthColumn.addView(muted(getString(R.string.sf_month_label), 14));
        monthColumn.addView(month);
        weight(panel, years);
        weight(panel, monthColumn);
        new AlertDialog.Builder(this).setTitle(R.string.sf_choose_month).setView(panel)
                .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        year.clearFocus();
                        month.clearFocus();
                        monthYear = year.getValue();
                        monthIndex = month.getValue()-1;
                        resetPosition();
                        showPage(reports);
                    }
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void refreshResults() {
        if (results == null) return;
        try {
            list = null;
            results.removeAllViews();
            if (reports) {
                showReport(store.report(currentFilter()));
                return;
            }
            final List<Transaction> items = store.list(currentFilter());
            results.addView(summary(new Summary(items)));
            space(results, 4);
            if (items.isEmpty()) {
                TextView message = muted(getString(R.string.sf_empty), 16);
                message.setPadding(dp(8), dp(16), dp(8), dp(8));
                results.addView(message);
                return;
            }
            list = new ListView(this);
            list.setDivider(null);
            list.setItemsCanFocus(false);
            list.setDrawSelectorOnTop(false);
            list.setAdapter(new HistoryAdapter(items));
            list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                    rememberPosition();
                    try {
                        if (!showDetail(items.get(position).id)) showPage(false);
                    } catch (Exception e) { showError(e); }
                }
            });
            results.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
            list.setSelectionFromTop(Math.min(listPosition, items.size()-1), listOffset);
        } catch (Exception e) { showError(e); }
    }

    private LinearLayout metric(int label, String value, int color) {
        LinearLayout result = column();
        result.addView(muted(getString(label), 13));
        result.addView(bold(value, 20, color));
        return result;
    }

    private LinearLayout summary(Summary s) {
        LinearLayout panel = column();
        panel.setBackgroundColor(0xffe1e8ef);
        panel.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout counts = row();
        weight(counts, metric(R.string.sh_transactions, Integer.toString(s.transactions), UiUtils.TEXT_COLOR));
        weight(counts, metric(R.string.sh_books, s.books.toString(), UiUtils.TEXT_COLOR));
        panel.addView(counts);
        space(panel, 5);
        panel.addView(bold(getString(R.string.sh_revenue), 14, UiUtils.TEXT_COLOR));
        LinearLayout totals = row();
        weight(totals, bold("USD  " + amount(s.usd, "USD"), 18, GREEN));
        weight(totals, bold("RMB  " + amount(s.rmb, "RMB"), 18, GREEN));
        panel.addView(totals);
        return panel;
    }

    private int profitColor(BigInteger value) {
        return value.signum() < 0 ? RED : GREEN;
    }

    private String moneyValue(SalesReport.Money m, String currency, int field) {
        switch (field) {
            case 0: return amount(m.revenue, currency);
            case 1: return amount(m.cost, currency);
            case 2: return amount(m.profit(), currency);
            default: return m.margin();
        }
    }

    private void financialRow(LinearLayout panel, String label, String usd, String rmb,
            int usdColor, int rmbColor, boolean emphasis) {
        LinearLayout r = row();
        r.setPadding(0, dp(5), 0, dp(5));
        TextView name = emphasis ? bold(label, 14, UiUtils.TEXT_COLOR) : text(label, 14);
        r.addView(name, new LinearLayout.LayoutParams(0, -2, 1.25f));
        TextView dollars = emphasis ? bold(usd, 14, usdColor) : text(usd, 14);
        TextView yuan = emphasis ? bold(rmb, 14, rmbColor) : text(rmb, 14);
        dollars.setTextColor(usdColor);
        yuan.setTextColor(rmbColor);
        dollars.setGravity(Gravity.RIGHT);
        yuan.setGravity(Gravity.RIGHT);
        dollars.setPadding(dp(3), 0, 0, 0);
        yuan.setPadding(dp(3), 0, 0, 0);
        weight(r, dollars);
        weight(r, yuan);
        panel.addView(r);
    }

    private void rule(LinearLayout parent) {
        View divider = new View(this);
        divider.setBackgroundColor(0xffd5dfe8);
        parent.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
    }

    private LinearLayout financialSummary(SalesReport.Totals totals) {
        LinearLayout body = column();
        LinearLayout countsPanel = column();
        countsPanel.setBackgroundColor(0xffe1e8ef);
        countsPanel.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout counts = row();
        weight(counts, metric(R.string.sh_transactions, totals.transactions.toString(), UiUtils.TEXT_COLOR));
        weight(counts, metric(R.string.sr_net_books, totals.books.toString(), UiUtils.TEXT_COLOR));
        countsPanel.addView(counts);
        body.addView(countsPanel);
        LinearLayout panel = section(body, R.string.sr_financial_summary);
        financialRow(panel, getString(R.string.sr_item), "USD", "RMB",
                UiUtils.TEXT_COLOR, UiUtils.TEXT_COLOR, true);
        rule(panel);
        int[] labels = {R.string.sr_revenue, R.string.sr_cost, R.string.sr_gross_profit, R.string.sr_margin};
        for (int i = 0; i < labels.length; i++) {
            if (i == 2) rule(panel);
            financialRow(panel, getString(labels[i]), moneyValue(totals.usd, "USD", i),
                    moneyValue(totals.rmb, "RMB", i),
                    i >= 2 ? profitColor(totals.usd.profit()) : UiUtils.TEXT_COLOR,
                    i >= 2 ? profitColor(totals.rmb.profit()) : UiUtils.TEXT_COLOR, i == 2);
        }
        space(body, 5);
        body.addView(muted(getString(R.string.sr_event_note), 12));
        space(body, 8);
        body.addView(bold(getString(R.string.sr_daily_reports), 16, UiUtils.TEXT_COLOR));
        space(body, 4);
        return body;
    }

    private void showReport(SalesReport report) {
        final List<SalesReport.Day> days = report.daily();
        list = new ListView(this);
        list.setDivider(null);
        list.setItemsCanFocus(false);
        list.addHeaderView(financialSummary(report.totals), null, false);
        if (days.isEmpty()) {
            TextView empty = muted(getString(R.string.sr_empty), 15);
            empty.setPadding(dp(8), dp(12), dp(8), dp(12));
            list.addFooterView(empty, null, false);
        }
        list.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return days.size(); }
            @Override public SalesReport.Day getItem(int position) { return days.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public boolean areAllItemsEnabled() { return false; }
            @Override public boolean isEnabled(int position) { return false; }
            @Override public View getView(int position, View convertView, ViewGroup parent) {
                SalesReport.Day day = getItem(position);
                LinearLayout item = convertView instanceof LinearLayout
                        ? (LinearLayout) convertView : column();
                item.removeAllViews();
                LinearLayout card = column();
                card.setBackgroundColor(WHITE);
                card.setPadding(dp(10), dp(8), dp(10), dp(8));
                LinearLayout header = row();
                weight(header, bold(day.date, 16, UiUtils.TEXT_COLOR));
                header.addView(muted(getString(R.string.sr_day_books, day.totals.books.toString()), 13));
                card.addView(header);
                card.addView(muted(getString(R.string.sr_day_transactions, day.totals.transactions.toString()), 12));
                space(card, 4);
                rule(card);
                LinearLayout profits = row();
                weight(profits, metric(R.string.sr_usd_profit, amount(day.totals.usd.profit(), "USD"),
                        profitColor(day.totals.usd.profit())));
                weight(profits, metric(R.string.sr_rmb_profit, amount(day.totals.rmb.profit(), "RMB"),
                        profitColor(day.totals.rmb.profit())));
                card.addView(profits);
                item.addView(card);
                space(item, 4);
                return item;
            }
        });
        results.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        list.setSelectionFromTop(Math.min(listPosition, list.getCount()-1), listOffset);
    }

    private LinearLayout supplier(Transaction t) {
        LinearLayout r = row();
        r.addView(AvatarHelper.create(this, t.supplierId, t.supplier, 24, 13, 6));
        weight(r, text(t.supplier, 14));
        return r;
    }

    private String status(Transaction t) {
        if (t.cancelled) return getString(R.string.sh_cancelled);
        if (t.netQuantity == 0) return getString(R.string.sh_zero_quantity);
        if (t.adjustmentCount > 0) return getString(R.string.sh_adjusted);
        return "";
    }

    /** A row uses the native ListView click handler; its card mirrors the row state. */
    private StateListDrawable historyCardBackground() {
        StateListDrawable background = new StateListDrawable();
        background.addState(new int[] { android.R.attr.state_pressed },
                new ColorDrawable(0xffdceaf6));
        background.addState(new int[] { android.R.attr.state_focused },
                new ColorDrawable(0xffe1e8ef));
        background.addState(new int[] {}, new ColorDrawable(WHITE));
        return background;
    }

    private final class HistoryAdapter extends BaseAdapter {
        private final List<Transaction> items;
        private final Map<String, Integer> counts = new HashMap<String, Integer>();
        HistoryAdapter(List<Transaction> items) {
            this.items = items;
            for (Transaction t : items) {
                Integer n = counts.get(t.saleDate);
                counts.put(t.saleDate, n == null ? 1 : n + 1);
            }
        }
        @Override public int getCount() { return items.size(); }
        @Override public Transaction getItem(int position) { return items.get(position); }
        @Override public long getItemId(int position) { return getItem(position).id; }
        @Override public boolean hasStableIds() { return true; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            Transaction t = getItem(position);
            LinearLayout item = convertView instanceof LinearLayout
                    ? (LinearLayout) convertView : column();
            item.removeAllViews();
            if (position == 0 || !t.saleDate.equals(getItem(position-1).saleDate)) {
                LinearLayout date = row();
                date.setPadding(dp(5), dp(8), dp(5), dp(4));
                weight(date, bold(t.saleDate, 14, UiUtils.TEXT_COLOR));
                date.addView(muted(getString(R.string.sh_day_count, counts.get(t.saleDate)), 13));
                item.addView(date);
            }
            LinearLayout card = column();
            card.setDuplicateParentStateEnabled(true);
            card.setBackgroundDrawable(historyCardBackground());
            card.setPadding(dp(8), dp(7), dp(8), dp(7));
            LinearLayout top = row();
            weight(top, bold(t.title, 17, UiUtils.TEXT_COLOR));
            TextView arrow = bold("›", 32, BLUE);
            arrow.setGravity(Gravity.CENTER);
            arrow.setIncludeFontPadding(false);
            arrow.setMinWidth(dp(36));
            top.addView(arrow);
            card.addView(top);
            LinearLayout middle = supplier(t);
            TextView quantityPrice = text(t.netQuantity + " × "
                    + MoneyUtils.format(t.effectivePrice, t.currency), 14);
            quantityPrice.setGravity(Gravity.RIGHT);
            middle.addView(quantityPrice);
            card.addView(middle);
            LinearLayout bottom = row();
            String note = t.purchaseCurrency + " → " + t.currency;
            if (status(t).length() > 0) note += " · " + status(t);
            weight(bottom, muted(note, 13));
            bottom.addView(bold(MoneyUtils.format(t.revenue, t.currency), 16, GREEN));
            card.addView(bottom);
            item.addView(card);
            space(item, 3);
            return item;
        }
    }

    private LinearLayout section(LinearLayout parent, int title) {
        if (title != 0) {
            space(parent, 12);
            parent.addView(bold(getString(title), 15, UiUtils.TEXT_COLOR));
            space(parent, 4);
        }
        LinearLayout panel = column();
        panel.setBackgroundColor(WHITE);
        panel.setPadding(dp(10), dp(8), dp(10), dp(8));
        parent.addView(panel);
        return panel;
    }

    private TextView line(LinearLayout panel, int label, String value, boolean emphasize) {
        LinearLayout r = row();
        r.setPadding(0, dp(4), 0, dp(4));
        weight(r, muted(getString(label), 14));
        TextView v = emphasize ? bold(value, 18, GREEN) : text(value, 15);
        v.setGravity(Gravity.RIGHT);
        weight(r, v);
        panel.addView(r);
        return v;
    }

    private boolean showDetail(long id) {
        Transaction t = store.find(id);
        if (t == null) {
            Toast.makeText(this, R.string.sh_not_found, Toast.LENGTH_SHORT).show();
            return false;
        }
        detail = true;
        reports = false;
        selectedId = id;
        base(R.string.sh_details);
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = column();
        LinearLayout identity = section(body, 0);
        identity.addView(bold(t.title, 22, UiUtils.TEXT_COLOR));
        identity.addView(supplier(t));
        line(identity, R.string.sh_sale_id, Long.toString(t.id), false);
        line(identity, R.string.sh_sale_date, t.saleDate, false);
        if (status(t).length() > 0) line(identity, R.string.sh_status, status(t), false);
        LinearLayout purchase = section(body, R.string.sh_purchase_info);
        line(purchase, R.string.p_date, t.purchaseDate, false);
        line(purchase, R.string.inv_purchase_price, MoneyUtils.format(t.cost, t.purchaseCurrency), false);
        line(purchase, R.string.sh_purchase_currency, t.purchaseCurrency, false);
        LinearLayout sale = section(body, R.string.sh_sale_info);
        line(sale, R.string.sh_books, Long.toString(t.netQuantity), false);
        line(sale, R.string.inv_sale_price, MoneyUtils.format(t.effectivePrice, t.currency), false);
        line(sale, R.string.sh_sale_currency, t.currency, false);
        line(sale, R.string.sh_recorded_rate, t.rateScaled == null
                ? getString(R.string.sh_no_rate) : getString(R.string.sh_rate_value, MoneyUtils.formatRate(t.rateScaled)), false);
        line(sale, R.string.sh_revenue, MoneyUtils.format(t.revenue, t.currency), true);
        if (t.adjustmentCount > 0) {
            LinearLayout original = section(body, R.string.sh_original_info);
            line(original, R.string.sh_original_qty, Long.toString(t.originalQuantity), false);
            line(original, R.string.sh_original_price, MoneyUtils.format(t.originalPrice, t.currency), false);
            line(original, R.string.sh_original_revenue, amount(BigInteger.valueOf(t.originalPrice)
                    .multiply(BigInteger.valueOf(t.originalQuantity)), t.currency), false);
            line(original, R.string.sh_adjustments, Long.toString(t.adjustmentCount), false);
        }
        LinearLayout profit = section(body, R.string.sr_profit_info);
        BigInteger quantity = BigInteger.valueOf(t.netQuantity);
        BigInteger originalCost = SalesReport.originalCost(quantity, t.cost);
        BigInteger convertedCost = SalesReport.convertedCost(quantity, t.cost,
                t.purchaseCurrency, t.currency, t.rateScaled);
        BigInteger revenue = BigInteger.valueOf(t.revenue);
        BigInteger gross = revenue.subtract(convertedCost);
        line(profit, R.string.sr_original_cost, amount(originalCost, t.purchaseCurrency), false);
        if (!t.purchaseCurrency.equals(t.currency)) {
            line(profit, R.string.sr_converted_cost, amount(convertedCost, t.currency), false);
        }
        line(profit, R.string.sh_revenue, amount(revenue, t.currency), false);
        rule(profit);
        line(profit, R.string.sr_gross_profit, amount(gross, t.currency), true)
                .setTextColor(profitColor(gross));
        line(profit, R.string.sr_margin, SalesReport.margin(gross, revenue), false)
                .setTextColor(revenue.signum() > 0 ? profitColor(gross) : MUTED);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        return true;
    }

    private void showError(Exception e) {
        Log.e("LibraryManager", "Sales history could not be loaded", e);
        detail = false;
        selectedId = 0;
        reports = false;
        base(R.string.sales);
        TextView error = text(getString(R.string.sh_error), 16);
        error.setPadding(dp(8), dp(16), dp(8), dp(8));
        root.addView(error);
    }
}
