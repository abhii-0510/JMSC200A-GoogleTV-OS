package com.jio.franklin.extras;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class DisplayResolutionActivity extends Activity {
    private static final String CONF_PATH = "/data/adb/modules/jio_stb_optimize/resolution.conf";

    private static class ModeSpec {
        final String key;
        final String label;
        final String detail;
        final String size;
        final String density;

        ModeSpec(String key, String label, String detail, String size, String density) {
            this.key = key;
            this.label = label;
            this.detail = detail;
            this.size = size;
            this.density = density;
        }
    }

    private static final ModeSpec[] MODES = new ModeSpec[]{
            new ModeSpec("2160p", "2160p (4K UHD)", "3840 x 2160 \u00B7 Crisp ultra high-def", "3840x2160", "480"),
            new ModeSpec("1440p", "1440p (QHD)", "2560 x 1440 \u00B7 High clarity", "2560x1440", "360"),
            new ModeSpec("1080p", "1080p (Full HD)", "1920 x 1080 \u00B7 Balanced & buttery 60fps", "1920x1080", "320"),
            new ModeSpec("720p", "720p (HD)", "1280 x 720 \u00B7 Lowest GPU load", "1280x720", "213"),
            new ModeSpec("auto", "Auto (Reset Default)", "Restore native display size & DPI", "reset", "reset")
    };

    private final List<LinearLayout> cards = new ArrayList<>();
    private TextView currentStatusView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        refreshActive();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(FranklinUiKit.BG_CANVAS);
        root.setPadding(FranklinUiKit.dp(this, 48), FranklinUiKit.dp(this, 38),
                FranklinUiKit.dp(this, 48), FranklinUiKit.dp(this, 38));

        // Left Description Pane (Matches Franklin Nuvio Settings two-pane style)
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setBackground(FranklinUiKit.roundBox(this, FranklinUiKit.BG_SHEET, 24, true));
        left.setPadding(FranklinUiKit.dp(this, 24), FranklinUiKit.dp(this, 24),
                FranklinUiKit.dp(this, 24), FranklinUiKit.dp(this, 24));

        TextView cat = new TextView(this);
        cat.setText("FIRMWARE DISPLAY");
        cat.setTextColor(FranklinUiKit.TEXT_SECONDARY);
        cat.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        cat.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        left.addView(cat);

        TextView title = new TextView(this);
        title.setText("Display Resolution");
        title.setTextColor(FranklinUiKit.TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(-2, -2);
        tLp.topMargin = FranklinUiKit.dp(this, 8);
        left.addView(title, tLp);

        TextView desc = new TextView(this);
        desc.setText("Set HDMI output size & UI scaling across the OS. Persists automatically across reboots.");
        desc.setTextColor(FranklinUiKit.TEXT_SECONDARY);
        desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(-2, -2);
        dLp.topMargin = FranklinUiKit.dp(this, 10);
        left.addView(desc, dLp);

        currentStatusView = new TextView(this);
        currentStatusView.setText("Current: reading...");
        currentStatusView.setTextColor(FranklinUiKit.TEXT_PRIMARY);
        currentStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        currentStatusView.setBackground(FranklinUiKit.roundBox(this, FranklinUiKit.BG_ELEVATED, 14, false));
        currentStatusView.setPadding(FranklinUiKit.dp(this, 14), FranklinUiKit.dp(this, 10),
                FranklinUiKit.dp(this, 14), FranklinUiKit.dp(this, 10));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(-1, -2);
        sLp.topMargin = FranklinUiKit.dp(this, 22);
        left.addView(currentStatusView, sLp);

        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, -1, 0.85f);
        leftLp.rightMargin = FranklinUiKit.dp(this, 28);
        root.addView(left, leftLp);

        // Right Options List
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.CENTER_VERTICAL);

        cards.clear();
        for (int i = 0; i < MODES.length; i++) {
            final ModeSpec m = MODES[i];
            LinearLayout card = FranklinUiKit.makeTile(
                    this, "\uD83D\uDDA5", m.label, m.detail, 18, 18, 18, 18,
                    v -> applyMode(m));
            card.setPadding(FranklinUiKit.dp(this, 18), FranklinUiKit.dp(this, 14),
                    FranklinUiKit.dp(this, 18), FranklinUiKit.dp(this, 14));
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(-1, -2);
            cLp.bottomMargin = FranklinUiKit.dp(this, 10);
            cards.add(card);
            right.addView(card, cLp);
        }

        root.addView(right, new LinearLayout.LayoutParams(0, -1, 1.15f));
        setContentView(root);
        if (!cards.isEmpty()) cards.get(0).requestFocus();
    }

    private void refreshActive() {
        new Thread(() -> {
            String wmSize = SysExec.runRootOutput("wm size");
            String wmDens = SysExec.runRootOutput("wm density");
            android.graphics.Point pt = new android.graphics.Point();
            int rate = 60;
            try {
                getWindowManager().getDefaultDisplay().getRealSize(pt);
                rate = Math.round(getWindowManager().getDefaultDisplay().getRefreshRate());
            } catch (Throwable ignored) {}
            final String curRes = pt.x + "x" + pt.y;
            final int fps = rate;
            runOnUiThread(() -> {
                String cleanSize = (wmSize != null && !wmSize.isEmpty())
                        ? wmSize.replace("Physical size:", "Physical").replace("Override size:", "Override").replace("\n", " | ")
                        : ("Active: " + curRes + " \u00B7 " + fps + "Hz");
                String cleanDens = (wmDens != null && !wmDens.isEmpty())
                        ? wmDens.replace("Physical density:", "Physical").replace("Override density:", "Override").replace("\n", " | ")
                        : ("DPI: " + getResources().getDisplayMetrics().densityDpi);
                currentStatusView.setText(cleanSize + "\n" + cleanDens);
                for (int i = 0; i < MODES.length; i++) {
                    ModeSpec m = MODES[i];
                    boolean active = !"reset".equals(m.size)
                            && ((wmSize != null && wmSize.contains("Override size: " + m.size))
                            || (!wmSize.contains("Override size:") && curRes.equals(m.size)));
                    FranklinUiKit.updateTileSub(cards.get(i), active ? m.detail + "  \u2022  Active" : m.detail);
                }
            });
        }).start();
    }

    private void applyMode(ModeSpec m) {
        new Thread(() -> {
            boolean ok;
            if ("reset".equals(m.size)) {
                ok = SysExec.sendIpcCommand("res|reset");
                if (!ok) SysExec.runRoot("rm -f " + CONF_PATH + " && wm size reset && wm density reset");
            } else {
                ok = SysExec.sendIpcCommand("res|" + m.size + "|" + m.density);
                if (!ok) SysExec.runRoot("echo \"" + m.size + " " + m.density + "\" > " + CONF_PATH
                        + " && wm size " + m.size + " && wm density " + m.density);
            }
            try { Thread.sleep(250); } catch (InterruptedException ignored) {}
            runOnUiThread(() -> {
                Toast.makeText(this, "Applied " + m.label, Toast.LENGTH_SHORT).show();
                refreshActive();
            });
        }).start();
    }
}
