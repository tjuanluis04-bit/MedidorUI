package com.medidor.flotante;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Cuadrícula de 4 u 8 dp con marcas cada 48 dp, anclada al origen de la pantalla. */
final class GridView extends View {
    private final Metrics m;
    private final Paint minor = new Paint();
    private final Paint major = new Paint();
    private final Paint labelBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelTx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final int[] loc = new int[2];
    private float stepDp = 8f;

    GridView(Context c, Metrics m) {
        super(c);
        this.m = m;
        minor.setColor(Ui.withAlpha(Ui.NARANJA, 0x50));
        minor.setStrokeWidth(1f);
        major.setColor(Ui.withAlpha(Ui.NARANJA, 0xB4));
        major.setStrokeWidth(Math.max(1f, m.density));
        labelBg.setColor(0xE6081A45);
        labelTx.setColor(Ui.PAPEL);
        labelTx.setTextSize(Ui.sp(c, 9));
        labelTx.setTypeface(Ui.MEDIUM);
    }

    void setStepDp(float s) {
        stepDp = s;
        invalidate();
    }

    private float dp(float v) {
        return v * m.density;
    }

    @Override
    protected void onDraw(Canvas c) {
        getLocationOnScreen(loc);
        float ox = -loc[0];
        float oy = -loc[1];
        float step = stepDp * m.density;
        int every = Math.max(1, Math.round(48f / stepDp));
        int w = getWidth();
        int h = getHeight();

        for (int i = 0; ; i++) {
            float x = ox + i * step;
            if (x > w) break;
            if (x < 0) continue;
            c.drawLine(x, 0, x, h, (i % every == 0) ? major : minor);
        }
        for (int i = 0; ; i++) {
            float y = oy + i * step;
            if (y > h) break;
            if (y < 0) continue;
            c.drawLine(0, y, w, y, (i % every == 0) ? major : minor);
        }
        // Cifras en dp sobre las líneas principales.
        for (int i = every; ; i += every) {
            float x = ox + i * step;
            if (x > w) break;
            if (x >= 0) label(c, String.valueOf(Math.round(i * stepDp)), x, Math.max(dp(10), oy + dp(10)));
        }
        for (int i = every; ; i += every) {
            float y = oy + i * step;
            if (y > h) break;
            if (y >= 0) label(c, String.valueOf(Math.round(i * stepDp)), Math.max(dp(14), ox + dp(14)), y);
        }
    }

    private void label(Canvas c, String s, float cx, float cy) {
        float w = labelTx.measureText(s) + dp(8);
        float h = dp(13);
        rf.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f);
        c.drawRoundRect(rf, dp(3), dp(3), labelBg);
        Paint.FontMetrics fm = labelTx.getFontMetrics();
        c.drawText(s, rf.left + dp(4), rf.centerY() - (fm.ascent + fm.descent) / 2f, labelTx);
    }
}
