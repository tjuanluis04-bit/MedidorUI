package com.medidor.flotante;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

/** Paleta "plano de obra" y utilidades de interfaz. */
final class Ui {
    private Ui() {}

    // Cobalto de plano, tinta de dibujo, líneas azul pálido y un naranja de seguridad.
    static final int COBALTO = 0xFF0E2F73;
    static final int TINTA = 0xFF081A45;
    static final int TINTA_2 = 0xFF123580;
    static final int LINEA = 0xFF8FB1F2;
    static final int PAPEL = 0xFFF3F7FF;
    static final int AZUL_PALIDO = 0xFFB3C8F0;
    static final int NARANJA = 0xFFFF6A1F;
    static final int CIAN = 0xFF3DDCFF;
    static final int DOCK = 0xF2081A45;

    static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface BLACK = Typeface.create("sans-serif-black", Typeface.NORMAL);

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** sp convertido a px (para Paint.setTextSize). */
    static float sp(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, c.getResources().getDisplayMetrics());
    }

    static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    static GradientDrawable round(int fill, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radiusPx);
        return g;
    }

    static GradientDrawable round(int fill, float radiusPx, int strokeColor, int strokePx) {
        GradientDrawable g = round(fill, radiusPx);
        g.setStroke(strokePx, strokeColor);
        return g;
    }

    static GradientDrawable circle(int fill, int strokeColor, int strokePx) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(fill);
        if (strokePx > 0) g.setStroke(strokePx, strokeColor);
        return g;
    }

    static Drawable ripple(Drawable content, float radiusPx) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), content, mask);
    }

    static TextView text(Context c, CharSequence s, float sizeSp, int color, Typeface face) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        return t;
    }

    static TextView button(Context c, String label, boolean primary) {
        TextView t = text(c, label, 15, primary ? TINTA : PAPEL, MEDIUM);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 48));
        t.setPadding(dp(c, 18), 0, dp(c, 18), 0);
        float r = dp(c, 10);
        GradientDrawable bg = primary
                ? round(NARANJA, r)
                : round(TINTA_2, r, withAlpha(LINEA, 0x66), dp(c, 1));
        t.setBackground(ripple(bg, r));
        t.setClickable(true);
        return t;
    }
}
