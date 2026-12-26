package com.jio.franklin.extras;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public class RecentsActivity extends Activity {
    private LinearLayout listBox;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        buildUi();
        populate();
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x00000000);
        root.setOnClickListener(v -> finish());

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(FranklinUiKit.roundBox(this, FranklinUiKit.BG_SHEET, 28, true));
        panel.setPadding(FranklinUiKit.dp(this, 22), FranklinUiKit.dp(this, 18),
                FranklinUiKit.dp(this, 22), FranklinUiKit.dp(this, 18));
        panel.setClickable(true);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FranklinUiKit.dp(this, 560), FranklinUiKit.dp(this, 420));
        lp.gravity = Gravity.CENTER;
        root.addView(panel, lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(0, 0, 0, FranklinUiKit.dp(this, 12));

        TextView title = new TextView(this);
        title.setText("Recent Apps");
        title.setTextColor(FranklinUiKit.TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        LinearLayout clearAllBtn = FranklinUiKit.makeTile(this, "\u26A1", "Clear RAM", null, 18, 18, 18, 18, v -> {
            new Thread(() -> {
                if (!SysExec.sendIpcCommand("ram_clear")) {
                    SysExec.runRoot("/data/adb/modules/jio_stb_optimize/clear_ram_now.sh quiet");
                }
                runOnUiThread(() -> {
                    Toast.makeText(this, "Background apps cleared", Toast.LENGTH_SHORT).show();
                    populate();
                });
            }).start();
        });
        top.addView(clearAllBtn, new LinearLayout.LayoutParams(FranklinUiKit.dp(this, 150), -2));
        panel.addView(top);

        ScrollView sc = new ScrollView(this);
        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        sc.addView(listBox);
        panel.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));

        setContentView(root);
    }

    @SuppressWarnings("deprecation")
    private void populate() {
        listBox.removeAllViews();
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        PackageManager pm = getPackageManager();
        if (am == null) return;
        List<ActivityManager.RecentTaskInfo> tasks = am.getRecentTasks(14, ActivityManager.RECENT_IGNORE_UNAVAILABLE);
        int added = 0;
        if (tasks != null) {
            for (ActivityManager.RecentTaskInfo t : tasks) {
                if (t.baseIntent == null || t.baseIntent.getComponent() == null) continue;
                String pkg = t.baseIntent.getComponent().getPackageName();
                if (getPackageName().equals(pkg) || "com.gathin.tvhome".equals(pkg)) continue;
                String label = pkg;
                try {
                    ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                    CharSequence cs = pm.getApplicationLabel(ai);
                    if (cs != null) label = cs.toString();
                } catch (Throwable ignored) {}

                LinearLayout row = FranklinUiKit.makeTile(this, "\u25A3", label, "Open  \u00B7  " + pkg,
                        18, 18, 18, 18, v -> {
                            Intent launch = pm.getLeanbackLaunchIntentForPackage(pkg);
                            if (launch == null) launch = pm.getLaunchIntentForPackage(pkg);
                            if (launch != null) {
                                startActivity(launch);
                                finish();
                            }
                        });
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(-1, -2);
                rLp.bottomMargin = FranklinUiKit.dp(this, 8);
                listBox.addView(row, rLp);
                if (added == 0) row.requestFocus();
                added++;
            }
        }
        if (added == 0) {
            TextView empty = new TextView(this);
            empty.setText("No background tasks running");
            empty.setTextColor(FranklinUiKit.TEXT_SECONDARY);
            empty.setPadding(8, 20, 8, 8);
            listBox.addView(empty);
        }
    }
}
