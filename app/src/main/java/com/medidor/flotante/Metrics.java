package com.medidor.flotante;

import android.content.Context;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.WindowManager;

import java.util.Locale;

/** Conversión entre px, dp, sp y mm según la pantalla actual. */
final class Metrics {
    float density = 1f;
    float fontScale = 1f;
    float xdpi = 160f;
    float ydpi = 160f;
    int densityDpi = 160;
    int screenW = 1080;
    int screenH = 1920;

    static final String[] BUCKETS = {"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"};
    static final float[] FACTORS = {1f, 1.5f, 2f, 3f, 4f};

    Metrics(Context c) {
        refresh(c);
    }

    void refresh(Context c) {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        density = dm.density;
        densityDpi = dm.densityDpi;
        xdpi = dm.xdpi > 0 ? dm.xdpi : dm.densityDpi;
        ydpi = dm.ydpi > 0 ? dm.ydpi : dm.densityDpi;
        fontScale = c.getResources().getConfiguration().fontScale;
        Point p = realSize(c);
        screenW = p.x;
        screenH = p.y;
    }

    @SuppressWarnings("deprecation")
    static Point realSize(Context c) {
        WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        Point p = new Point();
        if (Build.VERSION.SDK_INT >= 30) {
            Rect b = wm.getMaximumWindowMetrics().getBounds();
            p.set(b.width(), b.height());
        } else {
            wm.getDefaultDisplay().getRealSize(p);
        }
        return p;
    }

    float dp(float px) { return px / density; }
    float sp(float px) { return px / (density * fontScale); }
    float mmX(float px) { return px / xdpi * 25.4f; }
    float mmY(float px) { return px / ydpi * 25.4f; }
    int px(float dp) { return Math.round(dp * density); }

    String bucketName() {
        if (densityDpi <= 120) return "ldpi";
        if (densityDpi <= 160) return "mdpi";
        if (densityDpi <= 240) return "hdpi";
        if (densityDpi <= 320) return "xhdpi";
        if (densityDpi <= 480) return "xxhdpi";
        return "xxxhdpi";
    }

    /** Número limpio: entero si es casi entero, si no un decimal. */
    static String fmt(float v) {
        float r = Math.round(v);
        if (Math.abs(v - r) < 0.05f) return String.valueOf((int) r);
        return String.format(Locale.US, "%.1f", v);
    }

    static String fmt1(float v) {
        return String.format(Locale.US, "%.1f", v);
    }

    /** Tamaño en px que necesita un ícono de wDp x hDp en cada densidad. */
    static String assets(float wDp, float hDp) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < BUCKETS.length; i++) {
            int w = Math.round(wDp * FACTORS[i]);
            int h = Math.round(hDp * FACTORS[i]);
            if (i == 3) sb.append('\n');
            else if (i > 0) sb.append(" \u00b7 ");
            sb.append(BUCKETS[i]).append(' ').append(w).append('\u00d7').append(h);
        }
        return sb.toString();
    }
}
