package com.medidor.flotante;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Muestra tres tamaños comunes a escala real en la pantalla del teléfono,
 * con sus cotas en dp y su equivalente en píxeles.
 */
final class SpecimenView extends View {
    private static final int[] SIZES = {24, 48, 56};
    private static final String[] NAMES = {"\u00edcono", "\u00e1rea para tocar", "bot\u00f3n flotante"};

    private final Metrics m;
    private final Paint fill = new Paint();
    private final Paint box = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tagBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tagLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tagTx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pxTx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nameTx = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();

    SpecimenView(Context c, Metrics m) {
        super(c);
        this.m = m;

        fill.setStyle(Paint.Style.FILL);
        fill.setColor(Ui.withAlpha(Ui.NARANJA, 0x2E));

        box.setStyle(Paint.Style.STROKE);
        box.setStrokeWidth(dp(2));
        box.setColor(Ui.NARANJA);

        dim.setStyle(Paint.Style.STROKE);
        dim.setStrokeWidth(dp(1.5f));
        dim.setStrokeCap(Paint.Cap.ROUND);
        dim.setColor(Ui.LINEA);

        tagBg.setStyle(Paint.Style.FILL);
        tagBg.setColor(Ui.TINTA);
        tagLine.setStyle(Paint.Style.STROKE);
        tagLine.setStrokeWidth(dp(1));
        tagLine.setColor(Ui.LINEA);
        tagTx.setColor(Ui.PAPEL);
        tagTx.setTextSize(Ui.sp(c, 11));
        tagTx.setTypeface(Ui.MEDIUM);
        tagTx.setTextAlign(Paint.Align.CENTER);

        pxTx.setColor(Ui.PAPEL);
        pxTx.setTextSize(Ui.sp(c, 15));
        pxTx.setTypeface(Ui.MEDIUM);
        pxTx.setTextAlign(Paint.Align.CENTER);
        pxTx.setFontFeatureSettings("tnum");

        nameTx.setColor(Ui.AZUL_PALIDO);
        nameTx.setTextSize(Ui.sp(c, 12));
        nameTx.setTypeface(Ui.REGULAR);
        nameTx.setTextAlign(Paint.Align.CENTER);

        setContentDescription("Tres cuadrados a tama\u00f1o real: 24, 48 y 56 dp");
    }

    private float dp(float v) {
        return v * m.density;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(w, Math.round(dp(150)));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float baseline = dp(98);
        Paint.FontMetrics tf = tagTx.getFontMetrics();
        for (int i = 0; i < SIZES.length; i++) {
            float cx = w * (1f + 2f * i) / 6f;
            float side = dp(SIZES[i]);
            float l = cx - side / 2f;
            float t = baseline - side;
            rf.set(l, t, l + side, baseline);
            c.drawRect(rf, fill);
            c.drawRect(rf, box);

            // Cota de ancho con topes
            float y = t - dp(10);
            float tick = dp(4);
            c.drawLine(l, y, l + side, y, dim);
            c.drawLine(l, y - tick, l, y + tick, dim);
            c.drawLine(l + side, y - tick, l + side, y + tick, dim);

            String tag = SIZES[i] + " dp";
            float tw = tagTx.measureText(tag) + dp(12);
            float th = dp(18);
            rf.set(cx - tw / 2f, y - th / 2f, cx + tw / 2f, y + th / 2f);
            c.drawRoundRect(rf, dp(5), dp(5), tagBg);
            c.drawRoundRect(rf, dp(5), dp(5), tagLine);
            c.drawText(tag, cx, rf.centerY() - (tf.ascent + tf.descent) / 2f, tagTx);

            // Equivalente en píxeles y nombre
            c.drawText(Math.round(SIZES[i] * m.density) + " px", cx, baseline + dp(24), pxTx);
            c.drawText(NAMES[i], cx, baseline + dp(43), nameTx);
        }
    }
}
