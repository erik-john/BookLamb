package com.library.manager.util;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Native Android UI helpers, compatible with API 17. */
public final class UiUtils {
    public static final int TEXT_COLOR = 0xff263b50;
    public static final int BACKGROUND_COLOR = 0xfff1f3f5;
    public static final int ACCENT_COLOR = 0xff368b69;

    private UiUtils() {}

    public static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static LinearLayout column(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    public static LinearLayout row(Context context) {
        LinearLayout layout = new LinearLayout(context);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    public static TextView text(Context context, String value, int sizeSp) {
        TextView text = new TextView(context);
        text.setText(value);
        text.setTextSize(sizeSp);
        text.setTextColor(TEXT_COLOR);
        return text;
    }

    public static void addWeighted(LinearLayout layout, View child) {
        layout.addView(child, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
    }

    public static ImageButton icon(Context context, int image, int background, int label) {
        ImageButton button = new ImageButton(context);
        button.setImageResource(image);
        button.setScaleType(ImageView.ScaleType.CENTER);
        button.setBackgroundResource(background);
        button.setContentDescription(context.getString(label));
        button.setLayoutParams(new LinearLayout.LayoutParams(dp(context, 48), dp(context, 48)));
        return button;
    }

    public static void space(Context context, LinearLayout layout, int heightDp) {
        layout.addView(new View(context), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(context, heightDp)));
    }

    public static TextWatcher watcher(final Runnable action) {
        return new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                action.run();
            }
            public void afterTextChanged(Editable text) {}
        };
    }
}
