package com.jio.franklin.extras;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class FranklinUiKit {
    public static final int BG_CANVAS = 0xFF121316;
    public static final int BG_SHEET = 0xFF191A1E;
    public static final int BG_CARD = 0xFF202127;
    public static final int BG_ELEVATED = 0xFF272930;
    public static final int STROKE_SUBTLE = 0xFF2E323D;
    public static final int TEXT_PRIMARY = 0xFFF5F6FA;
    public static final int TEXT_SECONDARY = 0xFFA7ACBA;
    public static final int FOCUS_BG = 0xFFF5F6FA;
    public static final int FOCUS_TEXT = 0xFF121316;
    public static final int FOCUS_SUBTEXT = 0xFF3B3F4A;

    private FranklinUiKit() {}

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static StateListDrawable cardBackground(
            Context c,
            int normalColor,
            int focusedColor,
            float tl, float tr, float br, float bl,
            boolean withBorder) {
        float d = c.getResources().getDisplayMetrics().density;
        float[] radii = new float[]{
                tl * d, tl * d, tr * d, tr * d,
                br * d, br * d, bl * d, bl * d
        };

        GradientDrawable normal = new GradientDrawable();
        normal.setColor(normalColor);
        normal.setCornerRadii(radii);
        if (withBorder) normal.setStroke(Math.max(1, Math.round(d)), STROKE_SUBTLE);

        GradientDrawable focused = new GradientDrawable();
        focused.setColor(focusedColor);
        focused.setCornerRadii(radii);

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_focused}, focused);
        sld.addState(new int[]{android.R.attr.state_pressed}, focused);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    public static GradientDrawable roundBox(Context c, int color, float radiusDp, boolean withBorder) {
        float d = c.getResources().getDisplayMetrics().density;
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(radiusDp * d);
        if (withBorder) gd.setStroke(Math.max(1, Math.round(d)), STROKE_SUBTLE);
        return gd;
    }

    public static LinearLayout makeTile(
            Context c,
            String glyph,
            String title,
            String subtitle,
            float tl, float tr, float br, float bl,
            View.OnClickListener clickListener) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setFocusable(true);
        card.setFocusableInTouchMode(true);
        card.setClickable(true);
        card.setBackground(cardBackground(c, BG_CARD, FOCUS_BG, tl, tr, br, bl, false));
        card.setPadding(dp(c, 13), dp(c, 9), dp(c, 13), dp(c, 9));

        TextView iconView = new TextView(c);
        iconView.setText(glyph);
        iconView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        iconView.setTextColor(TEXT_PRIMARY);
        iconView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(c, 26), dp(c, 26));
        iconLp.rightMargin = dp(c, 10);
        card.addView(iconView, iconLp);

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);

        TextView titleView = new TextView(c);
        titleView.setTag("title");
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleView.setTextColor(TEXT_PRIMARY);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        texts.addView(titleView);

        TextView subView = null;
        if (subtitle != null) {
            subView = new TextView(c);
            subView.setTag("sub");
            subView.setText(subtitle);
            subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            subView.setTextColor(TEXT_SECONDARY);
            subView.setSingleLine(true);
            subView.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(subView);
        }

        card.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView finalSub = subView;
        card.setOnFocusChangeListener((v, hasFocus) -> {
            iconView.setTextColor(hasFocus ? FOCUS_TEXT : TEXT_PRIMARY);
            titleView.setTextColor(hasFocus ? FOCUS_TEXT : TEXT_PRIMARY);
            if (finalSub != null) finalSub.setTextColor(hasFocus ? FOCUS_SUBTEXT : TEXT_SECONDARY);
            v.animate().scaleX(hasFocus ? 1.02f : 1f).scaleY(hasFocus ? 1.02f : 1f).setDuration(90).start();
        });
        card.setOnClickListener(clickListener);
        return card;
    }

    public static void updateTileSub(LinearLayout tile, String text) {
        View v = tile.findViewWithTag("sub");
        if (v instanceof TextView) ((TextView) v).setText(text);
    }

    public static void updateTileTitle(LinearLayout tile, String text) {
        View v = tile.findViewWithTag("title");
        if (v instanceof TextView) ((TextView) v).setText(text);
    }
}
