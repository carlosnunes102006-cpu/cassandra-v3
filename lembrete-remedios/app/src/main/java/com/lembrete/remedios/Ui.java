package com.lembrete.remedios;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Date;
import java.util.Locale;

final class Ui {
    static final int BACKGROUND = Color.rgb(244, 246, 246);
    static final int GREEN = Color.rgb(0, 121, 107);
    static final int RED = Color.rgb(198, 40, 40);
    static final int GRAY = Color.rgb(96, 108, 112);

    static int dp(Activity a, int value) {
        return Math.round(value * a.getResources().getDisplayMetrics().density);
    }

    /** Scrollable vertical page that stays clear of the system bars. Returns the content column. */
    static LinearLayout page(Activity a) {
        ScrollView scroll = new ScrollView(a);
        scroll.setBackgroundColor(BACKGROUND);
        scroll.setFillViewport(true);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        LinearLayout column = new LinearLayout(a);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(a, 16);
        column.setPadding(pad, pad, pad, pad);
        scroll.addView(column);
        a.setContentView(scroll);
        return column;
    }

    static LinearLayout card(Activity a, LinearLayout parent) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.WHITE);
        shape.setCornerRadius(dp(a, 14));
        card.setBackground(shape);
        int pad = dp(a, 14);
        card.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(a, 12);
        parent.addView(card, lp);
        return card;
    }

    static TextView text(Activity a, LinearLayout parent, String value, int sp, int color) {
        TextView t = new TextView(a);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setPadding(0, dp(a, 2), 0, dp(a, 2));
        parent.addView(t);
        return t;
    }

    static Button button(Activity a, LinearLayout parent, String label, View.OnClickListener click) {
        Button b = new Button(a);
        b.setText(label);
        b.setAllCaps(false);
        b.setOnClickListener(click);
        parent.addView(b, new LinearLayout.LayoutParams(-1, -2));
        return b;
    }

    static void primary(Button b, int color) {
        b.setTextColor(Color.WHITE);
        b.setTextSize(18);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
    }

    static String when(Activity a, long at) {
        String pattern = DateFormat.is24HourFormat(a) ? "HH:mm" : "h:mm a";
        CharSequence clock = DateFormat.format(pattern, at);
        CharSequence day = DateFormat.format("dd/MM", at);
        boolean today = day.toString().contentEquals(DateFormat.format("dd/MM", new Date()));
        return today ? "hoje às " + clock : day + " às " + clock;
    }

    static String interval(int minutes) {
        int h = minutes / 60;
        int m = minutes % 60;
        if (h == 0) {
            return m + " min";
        }
        return m == 0 ? h + " h" : String.format(Locale.ROOT, "%d h %02d min", h, m);
    }

    static String remaining(long ms) {
        long minutes = (Math.max(ms, 0) + Medicine.MINUTE - 1) / Medicine.MINUTE;
        return interval((int) Math.min(minutes, Integer.MAX_VALUE));
    }
}
