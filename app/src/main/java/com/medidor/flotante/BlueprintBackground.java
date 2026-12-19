package com.medidor.flotante;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** Fondo de plano: cobalto con una cuadrícula de 8 dp y marcas cada 48 dp. */
final class BlueprintBackground extends Drawable {
    private final Paint bg = new Paint();
    private final Paint minor = new Paint();
    private final Paint major = new Paint();
    private final float step;

    BlueprintBackground(float density) {
        step = 8f * density;
        bg.setColor(Ui.COBALTO);
        minor.setColor(Ui.withAlpha(Ui.LINEA, 0x14));
        minor.setStrokeWidth(1f);
        major.setColor(Ui.withAlpha(Ui.LINEA, 0x34));
        major.setStrokeWidth(Math.max(1f, density * 0.75f));
    }

    @Override
    public void draw(Canvas c) {
        Rect r = getBounds();
        c.drawRect(r, bg);
        for (int i = 0; ; i++) {
            float x = r.left + i * step;
            if (x > r.right) break;
            c.drawLine(x, r.top, x, r.bottom, (i % 6 == 0) ? major : minor);
        }
        for (int i = 0; ; i++) {
            float y = r.top + i * step;
            if (y > r.bottom) break;
            c.drawLine(r.left, y, r.right, y, (i % 6 == 0) ? major : minor);
        }
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
