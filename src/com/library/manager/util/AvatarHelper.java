package com.library.manager.util;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared, stable supplier avatars for all screens. */
public final class AvatarHelper {
    private static final int[] COLORS = {
        0xff347bb5, 0xff368b69, 0xffb56b20, 0xff8b65ad,
        0xffb34d68, 0xff287d83, 0xff5368a5, 0xff936348
    };

    private AvatarHelper() {}

    public static int color(long supplierId) {
        // Positive supplier IDs retain exactly the original eight-color sequence.
        int index = (int) (supplierId % COLORS.length) - 1;
        if (index < 0) index += COLORS.length;
        return COLORS[index];
    }

    public static String initial(String name) {
        String label = name == null ? "" : name.trim();
        return label.length() == 0 ? "?" : label.substring(0, label.offsetByCodePoints(0, 1));
    }

    public static TextView create(Context context, long supplierId, String name,
            int sizeDp, int textSp, int rightMarginDp) {
        TextView avatar = new TextView(context);
        avatar.setText(initial(name));
        avatar.setTextColor(0xffffffff);
        avatar.setTextSize(textSp);
        avatar.setGravity(Gravity.CENTER);
        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(color(supplierId));
        avatar.setBackground(background);
        avatar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                UiUtils.dp(context, sizeDp), UiUtils.dp(context, sizeDp));
        params.rightMargin = UiUtils.dp(context, rightMarginDp);
        avatar.setLayoutParams(params);
        return avatar;
    }
}
