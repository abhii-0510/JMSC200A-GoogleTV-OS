package com.jio.franklin.extras;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class FranklinDreamService extends DreamService {
    private static final String[] QUOTES = new String[]{
            "You Can See Everything",
            "Peace Finds Those Who Command Silence",
            "Cinema Begins When The Lights Fade",
            "Built Calm, Sharp, And Effortless",
            "Even Legends Pause Between Battles",
            "Dark Graphite, Clear Focus"
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private ScallopedClockView clockView;
    private TextView dateView;
    private TextView quoteView;
    private ImageView artImg;
    private LinearLayout overlayCol;
    private int quoteIdx = 0;
    private int shiftStep = 0;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (clockView != null) clockView.invalidate();
            if (dateView != null) {
                dateView.setText(new SimpleDateFormat("EEE, MMM d", Locale.US).format(new Date()));
            }
            shiftStep++;
            if (shiftStep % 25 == 0 && quoteView != null) {
                quoteIdx = (quoteIdx + 1) % QUOTES.length;
                quoteView.animate().alpha(0f).setDuration(250).withEndAction(() -> {
                    if (quoteView != null) {
                        quoteView.setText(QUOTES[quoteIdx]);
                        quoteView.animate().alpha(1f).setDuration(300).start();
                    }
                }).start();
            }
            if (shiftStep % 30 == 0 && artImg != null) {
                boolean zoomIn = ((shiftStep / 30) % 2 == 0);
                artImg.animate()
                        .scaleX(zoomIn ? 1.10f : 1.04f)
                        .scaleY(zoomIn ? 1.10f : 1.04f)
                        .translationX(zoomIn ? -12f : 12f)
                        .setDuration(28000L)
                        .start();
            }
            if (shiftStep % 45 == 0 && overlayCol != null) {
                float dx = ((shiftStep / 45) % 3 - 1) * 8f;
                float dy = (((shiftStep / 45) + 1) % 3 - 1) * 6f;
                overlayCol.animate().translationX(dx).translationY(dy).setDuration(900).start();
            }
            handler.postDelayed(this, 1000L);
        }
    };

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(true);
        setFullscreen(true);
        setScreenBright(true);

        float d = getResources().getDisplayMetrics().density;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0A0B0E);

        // Edge-to-edge fullscreen ambient artwork
        artImg = new ImageView(this);
        artImg.setImageResource(R.drawable.dream_artwork);
        artImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        artImg.setScaleX(1.04f);
        artImg.setScaleY(1.04f);
        root.addView(artImg, new FrameLayout.LayoutParams(-1, -1));

        // Subtle right/bottom cinematic vignette gradient so whole-screen artwork breathes cleanly
        View scrim = new View(this);
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0x18000000, 0x450A0C10, 0xBF0A0B0E});
        scrim.setBackground(gd);
        root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

        // Floating M3E Scalloped Clock + Date + Quote pill in bottom-right corner
        overlayCol = new LinearLayout(this);
        overlayCol.setOrientation(LinearLayout.VERTICAL);
        overlayCol.setGravity(Gravity.CENTER_HORIZONTAL);

        clockView = new ScallopedClockView(this);
        int clockSize = (int) (216 * d);
        overlayCol.addView(clockView, new LinearLayout.LayoutParams(clockSize, clockSize));

        dateView = new TextView(this);
        dateView.setTextColor(0xFFF5F6FA);
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        dateView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        dateView.setShadowLayer(8f, 0f, 2f, 0xAA000000);
        dateView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dateLp = new LinearLayout.LayoutParams(-2, -2);
        dateLp.topMargin = (int) (14 * d);
        overlayCol.addView(dateView, dateLp);

        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding((int) (16 * d), (int) (8 * d), (int) (18 * d), (int) (8 * d));
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setColor(0xCC181A20);
        pillBg.setCornerRadius(999 * d);
        pillBg.setStroke((int) d, 0x38FFFFFF);
        pill.setBackground(pillBg);

        View dot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setColor(0xFFD88D79);
        dotBg.setShape(GradientDrawable.OVAL);
        dot.setBackground(dotBg);
        int dotSize = (int) (7 * d);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dotSize, dotSize);
        dotLp.rightMargin = (int) (8 * d);
        pill.addView(dot, dotLp);

        quoteView = new TextView(this);
        quoteView.setText(QUOTES[0]);
        quoteView.setTextColor(0xFFF2EAE4);
        quoteView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        pill.addView(quoteView);

        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(-2, -2);
        pillLp.topMargin = (int) (10 * d);
        overlayCol.addView(pill, pillLp);

        FrameLayout.LayoutParams colLp = new FrameLayout.LayoutParams(-2, -2);
        colLp.gravity = Gravity.BOTTOM | Gravity.END;
        colLp.rightMargin = (int) (54 * d);
        colLp.bottomMargin = (int) (42 * d);
        root.addView(overlayCol, colLp);

        root.setOnClickListener(v -> finish());
        setContentView(root);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    public void onDreamingStopped() {
        handler.removeCallbacks(ticker);
        super.onDreamingStopped();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            finish();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
}
