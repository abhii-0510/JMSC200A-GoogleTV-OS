package com.jio.franklin.extras;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import java.util.Calendar;

public class ScallopedClockView extends View {
    private static final int LOBES = 12;
    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hourPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint minutePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pivotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path scallopPath = new Path();

    private int cachedW = -1;
    private int cachedH = -1;

    public ScallopedClockView(Context context) {
        super(context);
        init();
    }

    public ScallopedClockView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        bodyPaint.setColor(0xFFFFE5D6);
        bodyPaint.setStyle(Paint.Style.FILL);

        tickPaint.setColor(0xFF7B4333);
        tickPaint.setStyle(Paint.Style.FILL);

        hourPaint.setColor(0xFF5D2618);
        hourPaint.setStyle(Paint.Style.STROKE);
        hourPaint.setStrokeCap(Paint.Cap.ROUND);

        minutePaint.setColor(0xFFA66353);
        minutePaint.setStyle(Paint.Style.STROKE);
        minutePaint.setStrokeCap(Paint.Cap.ROUND);

        pivotPaint.setColor(0xFFFFFFFF);
        pivotPaint.setStyle(Paint.Style.FILL);
    }

    private void rebuildPath(int w, int h) {
        cachedW = w;
        cachedH = h;
        scallopPath.reset();
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float rOuter = Math.min(w, h) * 0.465f;
        float amp = rOuter * 0.068f;
        float base = rOuter - amp;
        int steps = 240;
        for (int i = 0; i <= steps; i++) {
            double theta = (2.0 * Math.PI * i) / steps - Math.PI / 2.0;
            double r = base + amp * Math.cos(LOBES * theta);
            float x = (float) (cx + r * Math.cos(theta));
            float y = (float) (cy + r * Math.sin(theta));
            if (i == 0) scallopPath.moveTo(x, y);
            else scallopPath.lineTo(x, y);
        }
        scallopPath.close();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (w != cachedW || h != cachedH) rebuildPath(w, h);

        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float r = Math.min(w, h) * 0.465f;

        canvas.drawPath(scallopPath, bodyPaint);

        for (int i = 0; i < 12; i++) {
            double angle = Math.toRadians(i * 30.0 - 90.0);
            boolean cardinal = (i % 3 == 0);
            float dist = r * 0.72f;
            float dotR = cardinal ? r * 0.032f : r * 0.017f;
            tickPaint.setAlpha(cardinal ? 245 : 120);
            float x = (float) (cx + dist * Math.cos(angle));
            float y = (float) (cy + dist * Math.sin(angle));
            canvas.drawCircle(x, y, dotR, tickPaint);
        }

        Calendar cal = Calendar.getInstance();
        int min = cal.get(Calendar.MINUTE);
        int hr = cal.get(Calendar.HOUR);
        int sec = cal.get(Calendar.SECOND);

        double minAngle = Math.toRadians(((min + sec / 60.0) * 6.0) - 90.0);
        double hrAngle = Math.toRadians(((hr + min / 60.0) * 30.0) - 90.0);

        minutePaint.setStrokeWidth(r * 0.088f);
        canvas.drawLine(
                cx, cy,
                (float) (cx + r * 0.58f * Math.cos(minAngle)),
                (float) (cy + r * 0.58f * Math.sin(minAngle)),
                minutePaint);

        hourPaint.setStrokeWidth(r * 0.115f);
        canvas.drawLine(
                cx, cy,
                (float) (cx + r * 0.41f * Math.cos(hrAngle)),
                (float) (cy + r * 0.41f * Math.sin(hrAngle)),
                hourPaint);

        canvas.drawCircle(cx, cy, r * 0.056f, hourPaint);
        canvas.drawCircle(cx, cy, r * 0.028f, pivotPaint);
    }
}
