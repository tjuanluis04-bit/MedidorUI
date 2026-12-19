package com.medidor.flotante;

import android.graphics.Rect;

/** Distancias entre dos elementos A y B, en píxeles. */
final class Gap {
    static final int NONE = 0;
    static final int B_IN_A = 1;
    static final int A_IN_B = 2;

    int contain = NONE;
    /** Separación horizontal y vertical; -1 si se solapan en ese eje. */
    int dx = -1;
    int dy = -1;
    /** Holguras internas si uno contiene al otro: izquierda, arriba, derecha, abajo. */
    int l, t, r, b;
    boolean overlap;

    static Gap of(Rect a, Rect b) {
        Gap g = new Gap();
        if (a.contains(b)) {
            g.contain = B_IN_A;
            g.l = b.left - a.left;
            g.t = b.top - a.top;
            g.r = a.right - b.right;
            g.b = a.bottom - b.bottom;
        } else if (b.contains(a)) {
            g.contain = A_IN_B;
            g.l = a.left - b.left;
            g.t = a.top - b.top;
            g.r = b.right - a.right;
            g.b = b.bottom - a.bottom;
        } else {
            if (a.right <= b.left) g.dx = b.left - a.right;
            else if (b.right <= a.left) g.dx = a.left - b.right;
            if (a.bottom <= b.top) g.dy = b.top - a.bottom;
            else if (b.bottom <= a.top) g.dy = a.top - b.bottom;
            g.overlap = g.dx < 0 && g.dy < 0;
        }
        return g;
    }
}
