package com.medidor.flotante;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Íconos de línea dibujados a mano sobre una cuadrícula de 24 unidades. */
final class IconView extends View {
    static final int BUBBLE = 0;
    static final int ELEMENT = 1;
    static final int RULER = 2;
    static final int GRID = 3;
    static final int CLOSE = 4;
    static final int REFRESH = 5;
    static final int FLIP = 6;
    static final int CHEVRON = 7;

    private final int kind;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint solid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rf = new RectF();
    private float scale = 0.5f;
    private int color = Ui.PAPEL;

    IconView(Context c, int kind) {
        super(c);
        this.kind = kind;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeWidth(2f);
        solid.setStyle(Paint.Style.FILL);
    }

    void setColor(int c) {
        color = c;
        invalidate();
    }

    /** Fracción del lado de la vista que ocupa el dibujo (0.5 por defecto). */
    void setScale(float s) {
        scale = s;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        line.setColor(color);
        solid.setColor(color);
        int w = getWidth();
        int h = getHeight();
        float size = Math.min(w, h) * scale;
        float u = size / 24f;
        c.save();
        c.translate((w - size) / 2f, (h - size) / 2f);
        c.scale(u, u);
        switch (kind) {
            case BUBBLE:
                rf.set(8f, 8f, 21f, 21f);
                c.drawRoundRect(rf, 1.5f, 1.5f, line);
                c.drawLine(8f, 4f, 21f, 4f, line);
                c.drawLine(8f, 2.5f, 8f, 5.5f, line);
                c.drawLine(21f, 2.5f, 21f, 5.5f, line);
                c.drawLine(4f, 8f, 4f, 21f, line);
                c.drawLine(2.5f, 8f, 5.5f, 8f, line);
                c.drawLine(2.5f, 21f, 5.5f, 21f, line);
                break;
            case ELEMENT:
                rf.set(3f, 3f, 17f, 17f);
                c.drawRoundRect(rf, 2f, 2f, line);
                path.reset();
                path.moveTo(12f, 12f);
                path.lineTo(21.5f, 15.5f);
                path.lineTo(17.5f, 17.5f);
                path.lineTo(15.5f, 21.5f);
                path.close();
                c.drawPath(path, solid);
                break;
            case RULER:
                rf.set(2f, 7f, 22f, 17f);
                c.drawRoundRect(rf, 2f, 2f, line);
                for (int i = 0; i < 5; i++) {
                    float x = 6f + i * 3f;
                    float len = (i % 2 == 0) ? 4.5f : 2.5f;
                    c.drawLine(x, 7f, x, 7f + len, line);
                }
                break;
            case GRID:
                rf.set(3f, 3f, 21f, 21f);
                c.drawRoundRect(rf, 2f, 2f, line);
                c.drawLine(9f, 3f, 9f, 21f, line);
                c.drawLine(15f, 3f, 15f, 21f, line);
                c.drawLine(3f, 9f, 21f, 9f, line);
                c.drawLine(3f, 15f, 21f, 15f, line);
                break;
            case CLOSE:
                c.drawLine(6f, 6f, 18f, 18f, line);
                c.drawLine(18f, 6f, 6f, 18f, line);
                break;
            case REFRESH: {
                rf.set(5f, 5f, 19f, 19f);
                c.drawArc(rf, -50f, 285f, false, line);
                double a = Math.toRadians(-50.0 + 285.0);
                float ex = 12f + 7f * (float) Math.cos(a);
                float ey = 12f + 7f * (float) Math.sin(a);
                float tx = (float) -Math.sin(a);
                float ty = (float) Math.cos(a);
                float nx = -ty;
                float ny = tx;
                path.reset();
                path.moveTo(ex + tx * 3.4f, ey + ty * 3.4f);
                path.lineTo(ex + nx * 3.2f, ey + ny * 3.2f);
                path.lineTo(ex - nx * 3.2f, ey - ny * 3.2f);
                path.close();
                c.drawPath(path, solid);
                break;
            }
            case FLIP:
                c.drawLine(8f, 19f, 8f, 5f, line);
                c.drawLine(4.5f, 8.5f, 8f, 5f, line);
                c.drawLine(11.5f, 8.5f, 8f, 5f, line);
                c.drawLine(16f, 5f, 16f, 19f, line);
                c.drawLine(12.5f, 15.5f, 16f, 19f, line);
                c.drawLine(19.5f, 15.5f, 16f, 19f, line);
                break;
            case CHEVRON:
                c.drawLine(6f, 9f, 12f, 15f, line);
                c.drawLine(12f, 15f, 18f, 9f, line);
                break;
            default:
                break;
        }
        c.restore();
    }
}
