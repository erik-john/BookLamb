package com.library.manager.service;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.library.manager.db.DatabaseHelper;
import java.io.IOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Read-only transaction history, including cancelled and fully returned sales. */
public final class SalesHistoryStore {
    private final SQLiteDatabase db;
    private static final String SELECT = "SELECT h.sale_id,h.title,h.supplier_name,p.supplier_id,"
            + "h.sale_date,p.purchase_date,h.purchase_unit_cost,h.purchase_currency,"
            + "h.quantity,h.unit_price,h.currency,h.rate_scaled,h.net_quantity,"
            + "h.effective_unit_price,h.net_revenue,h.is_cancelled,"
            + "(SELECT COUNT(*) FROM sale_adjustments a WHERE a.sale_id=h.sale_id)"
            + " FROM v_sales_history h JOIN purchases p ON p.purchase_id=h.purchase_id";

    public SalesHistoryStore(Context context) throws IOException {
        db = DatabaseHelper.get(context).getReadableDatabase();
    }

    public static final class Transaction {
        public final long id, supplierId, cost, originalQuantity, originalPrice,
                netQuantity, effectivePrice, revenue, adjustmentCount;
        public final String title, supplier, saleDate, purchaseDate, purchaseCurrency, currency;
        public final Long rateScaled;
        public final boolean cancelled;

        private Transaction(Cursor c) {
            id = c.getLong(0);
            title = c.getString(1);
            supplier = c.getString(2);
            supplierId = c.getLong(3);
            saleDate = c.getString(4);
            purchaseDate = c.getString(5);
            cost = c.getLong(6);
            purchaseCurrency = c.getString(7);
            originalQuantity = c.getLong(8);
            originalPrice = c.getLong(9);
            currency = c.getString(10);
            rateScaled = c.isNull(11) ? null : Long.valueOf(c.getLong(11));
            netQuantity = c.getLong(12);
            effectivePrice = c.getLong(13);
            revenue = c.getLong(14);
            cancelled = c.getInt(15) != 0;
            adjustmentCount = c.getLong(16);
        }
    }

    public List<Transaction> list() {
        List<Transaction> result = new ArrayList<Transaction>();
        Cursor c = db.rawQuery(SELECT + " ORDER BY h.sale_date DESC,h.sale_id DESC", null);
        try {
            while (c.moveToNext()) result.add(new Transaction(c));
        } finally {
            c.close();
        }
        return result;
    }

    public Transaction find(long id) {
        Cursor c = db.rawQuery(SELECT + " WHERE h.sale_id=?", new String[]{Long.toString(id)});
        try {
            return c.moveToFirst() ? new Transaction(c) : null;
        } finally {
            c.close();
        }
    }

    /** Use exact, unbounded sums rather than SQLite SUM of monetary integers. */
    public static final class Summary {
        public final int transactions;
        public final BigInteger books, usd, rmb;

        public Summary(List<Transaction> items) {
            transactions = items.size();
            BigInteger quantity = BigInteger.ZERO, dollars = BigInteger.ZERO, yuan = BigInteger.ZERO;
            for (Transaction t : items) {
                quantity = quantity.add(BigInteger.valueOf(t.netQuantity));
                if ("USD".equals(t.currency)) dollars = dollars.add(BigInteger.valueOf(t.revenue));
                else if ("RMB".equals(t.currency)) yuan = yuan.add(BigInteger.valueOf(t.revenue));
            }
            books = quantity;
            usd = dollars;
            rmb = yuan;
        }
    }
}
