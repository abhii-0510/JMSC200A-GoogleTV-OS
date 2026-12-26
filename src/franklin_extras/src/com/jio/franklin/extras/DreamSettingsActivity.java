package com.jio.franklin.extras;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

public class DreamSettingsActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        float d = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF121316);
        int pad = (int) (48 * d);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Franklin Screensaver");
        title.setTextColor(0xFFF5F6FA);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Material 3 Expressive scalloped clock with artwork & rotating quotes.");
        sub.setTextColor(0xFFA7ACBA);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-2, -2);
        subLp.topMargin = (int) (6 * d);
        subLp.bottomMargin = (int) (24 * d);
        root.addView(sub, subLp);

        LinearLayout btn = new LinearLayout(this);
        btn.setFocusable(true);
        btn.setClickable(true);
        btn.setGravity(Gravity.CENTER_VERTICAL);
        btn.setPadding((int) (22 * d), (int) (18 * d), (int) (22 * d), (int) (18 * d));

        GradientDrawable normal = new GradientDrawable();
        normal.setColor(0xFF202127);
        normal.setCornerRadius(18 * d);
        normal.setStroke((int) d, 0xFF2E323D);

        GradientDrawable focused = new GradientDrawable();
        focused.setColor(0xFFF5F6FA);
        focused.setCornerRadius(18 * d);

        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused}, focused);
        bg.addState(new int[]{}, normal);
        btn.setBackground(bg);

        TextView label = new TextView(this);
        label.setText("Start Screensaver Now");
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        label.setTextColor(0xFFF5F6FA);
        btn.addView(label);
        btn.setOnFocusChangeListener((v, hasFocus) -> label.setTextColor(hasFocus ? 0xFF121316 : 0xFFF5F6FA));
        btn.setOnClickListener(v -> {
            SysExec.runRoot("am start -a android.intent.action.MAIN -n com.android.systemui/.Somnambulator");
            finish();
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (420 * d), -2);
        root.addView(btn, lp);
        btn.requestFocus();
        setContentView(root);
    }
}
