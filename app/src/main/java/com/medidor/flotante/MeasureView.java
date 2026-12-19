package com.medidor.flotante;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/**
 * Lienzo a pantalla completa. Dibuja el elemento seleccionado (modo elemento)
 * o la caja de la regla libre (modo regla), siempre en coordenadas de pantalla.
 */
final class MeasureView extends View {
    static final int MODE_ELEMENT = 1;
    static final int MODE_RULER = 2;

    interface Listener {
        void onPoint(int x, int y, boolean up);

        void onRuler(RectF box, boolean finished);
    }

    private static final int H_NONE = 0;
    private static final int H_MOVE = 1;
    private static final int H_TL = 2;
    private static final int H_TR = 3;
    private static final int H_BL = 4;
    private static final int H_BR = 5;
    private static final int H_L = 6;
    private static final int H_R = 7;
    private static final int H_T = 8;
    private static final int H_B = 9;
    private static final int H_NEW = 10;

    private final Metrics m;
    private Listener listener;
    private int mode = MODE_ELEMENT;

    private final Rect ra = new Rect();
    private final Rect rb = new Rect();
    private boolean hasA;
    private boolean hasB;
    private final RectF box = new RectF();
    private boolean hasBox;

    private final int[] loc = new int[2];
    private final RectF vis = new RectF();
    private final RectF cur = new RectF();
    private final RectF tagRect = new RectF();

    private final Paint scrim = new Paint();
    private final Paint frame = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint();
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dashHalo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tagBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tagLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tagTx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knobLine = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Estado del arrastre en la regla
    private int handle = H_NONE;
    private boolean moved;
    private float downX, downY, sl, st, sr, sb;

    MeasureView(Context c, Metrics m) {
        super(c);
        this.m = m;

        scrim.setColor(0x14000000);

        frame.setStyle(Paint.Style.STROKE);
        frame.setStrokeWidth(dp(3));
        frame.setColor(Ui.withAlpha(Ui.NARANJA, 0xB4));

        fill.setStyle(Paint.Style.FILL);

        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);

        halo.setStyle(Paint.Style.STROKE);
        halo.setStrokeCap(Paint.Cap.ROUND);
        halo.setColor(0x66000000);

        float[] pattern = {dp(6), dp(4)};
        dash.setStyle(Paint.Style.STROKE);
        dash.setStrokeWidth(dp(1.5f));
        dash.setPathEffect(new DashPathEffect(pattern, 0f));
        dash.setColor(Ui.withAlpha(Ui.NARANJA, 0xE6));
        dashHalo.setStyle(Paint.Style.STROKE);
        dashHalo.setStrokeWidth(dp(3.5f));
        dashHalo.setPathEffect(new DashPathEffect(pattern, 0f));
        dashHalo.setColor(0x55000000);

        tagBg.setStyle(Paint.Style.FILL);
        tagBg.setColor(0xF2081A45);
        tagLine.setStyle(Paint.Style.STROKE);
        tagLine.setStrokeWidth(dp(1));
        tagTx.setColor(Ui.PAPEL);
        tagTx.setTextSize(Ui.sp(c, 11));
        tagTx.setTypeface(Ui.MEDIUM);
        tagTx.setFontFeatureSettings("tnum");

        knobFill.setStyle(Paint.Style.FILL);
        knobFill.setColor(Ui.PAPEL);
        knobLine.setStyle(Paint.Style.STROKE);
        knobLine.setStrokeWidth(dp(2));
        knobLine.setColor(Ui.NARANJA);
    }

    // ---- API pública -------------------------------------------------------

    void setListener(Listener l) {
        listener = l;
    }

    void setMode(int mode) {
        this.mode = mode;
        invalidate();
    }

    void setElements(Rect a, Rect b) {
        hasA = a != null;
        if (hasA) ra.set(a);
        hasB = b != null;
        if (hasB) rb.set(b);
        invalidate();
    }

    RectF box() {
        return new RectF(box);
    }

    void ensureBox() {
        if (!hasBox) centerBox();
    }

    void centerBox() {
        float side = snap(dp(96));
        float left = snap(m.screenW / 2f - side / 2f);
        float top = snap(m.screenH / 2f - side / 2f);
        box.set(left, top, left + side, top + side);
        hasBox = true;
        invalidate();
    }

    // ---- utilidades --------------------------------------------------------

    private float dp(float v) {
        return v * m.density;
    }

    private float snap(float v) {
        return Math.round(v / m.density) * m.density;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private String fmt(float px) {
        return Metrics.fmt(m.dp(px));
    }

    // ---- dibujo ------------------------------------------------------------

    @Override
    protected void onDraw(Canvas c) {
        getLocationOnScreen(loc);
        vis.set(loc[0], loc[1], loc[0] + getWidth(), loc[1] + getHeight());
        c.save();
        c.translate(-loc[0], -loc[1]);

        // Velo y marco: avisan que la pantalla está congelada para medir.
        c.drawRect(vis, scrim);
        float f = dp(1.5f);
        cur.set(vis.left + f, vis.top + f, vis.right - f, vis.bottom - f);
        c.drawRect(cur, frame);

        if (mode == MODE_ELEMENT) drawElements(c);
        else drawRuler(c);

        c.restore();
    }

    private void drawElements(Canvas c) {
        if (!hasA) return;
        cur.set(ra);
        drawBox(c, cur, Ui.NARANJA);
        if (hasB) {
            cur.set(rb);
            drawBox(c, cur, Ui.CIAN);
            drawGaps(c);
        } else {
            drawEdgeGuides(c);
        }
        cur.set(ra);
        drawDims(c, cur, Ui.NARANJA);
        if (hasB) {
            cur.set(rb);
            drawDims(c, cur, Ui.CIAN);
        }
    }

    private void drawRuler(Canvas c) {
        if (!hasBox) return;
        drawBox(c, box, Ui.NARANJA);
        drawDims(c, box, Ui.NARANJA);
        float cx = (box.left + box.right) / 2f;
        float cy = (box.top + box.bottom) / 2f;
        knob(c, box.left, box.top, dp(8));
        knob(c, box.right, box.top, dp(8));
        knob(c, box.left, box.bottom, dp(8));
        knob(c, box.right, box.bottom, dp(8));
        knob(c, cx, box.top, dp(5));
        knob(c, cx, box.bottom, dp(5));
        knob(c, box.left, cy, dp(5));
        knob(c, box.right, cy, dp(5));
    }

    private void knob(Canvas c, float x, float y, float r) {
        halo.setStrokeWidth(dp(2));
        c.drawCircle(x, y, r + dp(1), halo);
        c.drawCircle(x, y, r, knobFill);
        c.drawCircle(x, y, r, knobLine);
    }

    private void drawBox(Canvas c, RectF r, int color) {
        fill.setColor(Ui.withAlpha(color, 0x2E));
        c.drawRect(r, fill);
        halo.setStrokeWidth(dp(4.5f));
        c.drawRect(r, halo);
        stroke.setColor(color);
        stroke.setStrokeWidth(dp(2));
        c.drawRect(r, stroke);
    }

    /** Cota de ancho (arriba) y de alto (a la izquierda), con topes en los extremos. */
    private void drawDims(Canvas c, RectF r, int color) {
        float off = dp(10);
        float tick = dp(5);
        float th = dp(18);

        String sw = fmt(r.width());
        float y;
        if (r.top - off - th / 2f >= vis.top) y = r.top - off;
        else if (r.bottom + off + th / 2f <= vis.bottom) y = r.bottom + off;
        else y = r.bottom - off;
        seg(c, r.left, y, r.right, y, color, 1.5f);
        seg(c, r.left, y - tick, r.left, y + tick, color, 1.5f);
        seg(c, r.right, y - tick, r.right, y + tick, color, 1.5f);
        tag(c, sw, (r.left + r.right) / 2f, y, color);

        String sh = fmt(r.height());
        float tw = tagTx.measureText(sh) + dp(12);
        float x;
        if (r.left - off - tw / 2f >= vis.left) x = r.left - off;
        else if (r.right + off + tw / 2f <= vis.right) x = r.right + off;
        else x = r.left + off;
        seg(c, x, r.top, x, r.bottom, color, 1.5f);
        seg(c, x - tick, r.top, x + tick, r.top, color, 1.5f);
        seg(c, x - tick, r.bottom, x + tick, r.bottom, color, 1.5f);
        tag(c, sh, x, (r.top + r.bottom) / 2f, color);
    }

    /** Distancias del elemento A a los cuatro bordes de la pantalla. */
    private void drawEdgeGuides(Canvas c) {
        float cx = (ra.left + ra.right) / 2f;
        float cy = (ra.top + ra.bottom) / 2f;
        if (ra.left > 0) dashed(c, 0, cy, ra.left, cy, ra.left);
        if (ra.top > 0) dashed(c, cx, 0, cx, ra.top, ra.top);
        if (ra.right < m.screenW) dashed(c, ra.right, cy, m.screenW, cy, m.screenW - ra.right);
        if (ra.bottom < m.screenH) dashed(c, cx, ra.bottom, cx, m.screenH, m.screenH - ra.bottom);
    }

    private void dashed(Canvas c, float x1, float y1, float x2, float y2, float lenPx) {
        c.drawLine(x1, y1, x2, y2, dashHalo);
        c.drawLine(x1, y1, x2, y2, dash);
        if (lenPx >= dp(10)) tag(c, fmt(lenPx), (x1 + x2) / 2f, (y1 + y2) / 2f, Ui.NARANJA);
    }

    /** Separación entre A y B: huecos entre bordes, o holguras si uno contiene al otro. */
    private void drawGaps(Canvas c) {
        Gap g = Gap.of(ra, rb);
        if (g.contain != Gap.NONE) {
            Rect o = g.contain == Gap.B_IN_A ? ra : rb;
            Rect n = g.contain == Gap.B_IN_A ? rb : ra;
            float cx = (n.left + n.right) / 2f;
            float cy = (n.top + n.bottom) / 2f;
            if (g.l > 0) gapLine(c, o.left, cy, n.left, cy, g.l);
            if (g.r > 0) gapLine(c, n.right, cy, o.right, cy, g.r);
            if (g.t > 0) gapLine(c, cx, o.top, cx, n.top, g.t);
            if (g.b > 0) gapLine(c, cx, n.bottom, cx, o.bottom, g.b);
            return;
        }
        if (g.dx > 0) {
            float y = g.dy < 0
                    ? (Math.max(ra.top, rb.top) + Math.min(ra.bottom, rb.bottom)) / 2f
                    : (ra.top + ra.bottom) / 2f;
            boolean aLeft = ra.right <= rb.left;
            float x1 = aLeft ? ra.right : rb.right;
            float x2 = aLeft ? rb.left : ra.left;
            gapLine(c, x1, y, x2, y, g.dx);
        }
        if (g.dy > 0) {
            float x = g.dx < 0
                    ? (Math.max(ra.left, rb.left) + Math.min(ra.right, rb.right)) / 2f
                    : (ra.left + ra.right) / 2f;
            boolean aTop = ra.bottom <= rb.top;
            float y1 = aTop ? ra.bottom : rb.bottom;
            float y2 = aTop ? rb.top : ra.top;
            gapLine(c, x, y1, x, y2, g.dy);
        }
    }

    private void gapLine(Canvas c, float x1, float y1, float x2, float y2, float lenPx) {
        float tick = dp(5);
        seg(c, x1, y1, x2, y2, Ui.PAPEL, 2f);
        if (y1 == y2) {
            seg(c, x1, y1 - tick, x1, y1 + tick, Ui.PAPEL, 2f);
            seg(c, x2, y2 - tick, x2, y2 + tick, Ui.PAPEL, 2f);
        } else {
            seg(c, x1 - tick, y1, x1 + tick, y1, Ui.PAPEL, 2f);
            seg(c, x2 - tick, y2, x2 + tick, y2, Ui.PAPEL, 2f);
        }
        tag(c, fmt(lenPx), (x1 + x2) / 2f, (y1 + y2) / 2f, Ui.PAPEL);
    }

    /** Línea con borde oscuro para que se lea sobre cualquier fondo. */
    private void seg(Canvas c, float x1, float y1, float x2, float y2, int color, float widthDp) {
        halo.setStrokeWidth(dp(widthDp + 2f));
        c.drawLine(x1, y1, x2, y2, halo);
        stroke.setColor(color);
        stroke.setStrokeWidth(dp(widthDp));
        c.drawLine(x1, y1, x2, y2, stroke);
    }

    private void tag(Canvas c, String s, float cx, float cy, int color) {
        float w = tagTx.measureText(s) + dp(12);
        float h = dp(18);
        float l = clamp(cx - w / 2f, vis.left + dp(2), vis.right - w - dp(2));
        float t = clamp(cy - h / 2f, vis.top + dp(2), vis.bottom - h - dp(2));
        tagRect.set(l, t, l + w, t + h);
        c.drawRoundRect(tagRect, dp(5), dp(5), tagBg);
        tagLine.setColor(color);
        c.drawRoundRect(tagRect, dp(5), dp(5), tagLine);
        Paint.FontMetrics fm = tagTx.getFontMetrics();
        c.drawText(s, l + dp(6), t + h / 2f - (fm.ascent + fm.descent) / 2f, tagTx);
    }

    // ---- toques ------------------------------------------------------------

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (listener == null) return true;
        float x = e.getRawX();
        float y = e.getRawY();
        int a = e.getActionMasked();
        if (mode == MODE_ELEMENT) {
            if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
                listener.onPoint((int) x, (int) y, false);
            } else if (a == MotionEvent.ACTION_UP) {
                listener.onPoint((int) x, (int) y, true);
            }
            return true;
        }
        return touchRuler(x, y, a);
    }

    private boolean touchRuler(float x, float y, int a) {
        switch (a) {
            case MotionEvent.ACTION_DOWN:
                handle = hit(x, y);
                moved = false;
                downX = x;
                downY = y;
                sl = box.left;
                st = box.top;
                sr = box.right;
                sb = box.bottom;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (handle == H_NONE) return true;
                if (!moved && Math.hypot(x - downX, y - downY) < dp(4)) return true;
                moved = true;
                drag(x, y);
                invalidate();
                if (listener != null) listener.onRuler(box, false);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (handle != H_NONE && moved && listener != null) listener.onRuler(box, true);
                handle = H_NONE;
                return true;
            default:
                return true;
        }
    }

    private static float dist(float x1, float y1, float x2, float y2) {
        return (float) Math.hypot(x1 - x2, y1 - y2);
    }

    private int hit(float x, float y) {
        if (!hasBox) return H_NEW;
        float minSide = Math.min(box.width(), box.height());
        float cs = Math.min(dp(30), Math.max(dp(12), minSide * 0.45f));
        float es = Math.min(dp(22), Math.max(dp(8), minSide * 0.25f));

        float dTL = dist(x, y, box.left, box.top);
        float dTR = dist(x, y, box.right, box.top);
        float dBL = dist(x, y, box.left, box.bottom);
        float dBR = dist(x, y, box.right, box.bottom);
        float best = Math.min(Math.min(dTL, dTR), Math.min(dBL, dBR));
        if (best <= cs) {
            if (best == dTL) return H_TL;
            if (best == dTR) return H_TR;
            if (best == dBL) return H_BL;
            return H_BR;
        }
        boolean inY = y >= box.top - es && y <= box.bottom + es;
        boolean inX = x >= box.left - es && x <= box.right + es;
        if (inY && Math.abs(x - box.left) <= es) return H_L;
        if (inY && Math.abs(x - box.right) <= es) return H_R;
        if (inX && Math.abs(y - box.top) <= es) return H_T;
        if (inX && Math.abs(y - box.bottom) <= es) return H_B;
        if (box.contains(x, y)) return H_MOVE;
        return H_NEW;
    }

    private void drag(float x, float y) {
        float dx = x - downX;
        float dy = y - downY;
        float l = sl;
        float t = st;
        float r = sr;
        float b = sb;
        switch (handle) {
            case H_MOVE:
                l += dx;
                r += dx;
                t += dy;
                b += dy;
                break;
            case H_L:
                l += dx;
                break;
            case H_R:
                r += dx;
                break;
            case H_T:
                t += dy;
                break;
            case H_B:
                b += dy;
                break;
            case H_TL:
                l += dx;
                t += dy;
                break;
            case H_TR:
                r += dx;
                t += dy;
                break;
            case H_BL:
                l += dx;
                b += dy;
                break;
            case H_BR:
                r += dx;
                b += dy;
                break;
            case H_NEW:
                l = downX;
                t = downY;
                r = x;
                b = y;
                hasBox = true;
                break;
            default:
                return;
        }
        if (l > r) {
            float s = l;
            l = r;
            r = s;
        }
        if (t > b) {
            float s = t;
            t = b;
            b = s;
        }
        if (handle == H_MOVE) {
            float w = r - l;
            float h = b - t;
            l = clamp(snap(l), vis.left, vis.right - w);
            t = clamp(snap(t), vis.top, vis.bottom - h);
            r = l + w;
            b = t + h;
        } else {
            l = snap(clamp(l, vis.left, vis.right));
            r = snap(clamp(r, vis.left, vis.right));
            t = snap(clamp(t, vis.top, vis.bottom));
            b = snap(clamp(b, vis.top, vis.bottom));
            if (r - l < m.density) r = l + m.density;
            if (b - t < m.density) b = t + m.density;
        }
        box.set(l, t, r, b);
    }
}
