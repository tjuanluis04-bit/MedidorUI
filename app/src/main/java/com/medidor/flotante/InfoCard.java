package com.medidor.flotante;

import android.content.Context;
import android.graphics.RectF;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Tarjeta con las medidas del elemento o de la regla. */
final class InfoCard extends LinearLayout {

    static final class Btn {
        final String label;
        final Runnable action;
        final boolean on;

        Btn(String label, Runnable action, boolean on) {
            this.label = label;
            this.action = action;
            this.on = on;
        }
    }

    private final Metrics m;
    private final TextView name;
    private final TextView sub;
    private final TextView size;
    private final TextView sub2;
    private final TextView labPos;
    private final TextView pos;
    private final TextView labText;
    private final TextView text;
    private final TextView labExport;
    private final TextView export;
    private final IconView bRefresh;
    private final IconView bFlip;
    private final IconView bMore;
    private final LinearLayout details;
    private final LinearLayout buttons;
    private boolean expanded;
    private String summary = "";

    InfoCard(Context c, Metrics m, final Runnable onRefresh, final Runnable onFlip) {
        super(c);
        this.m = m;
        setOrientation(VERTICAL);
        int p = Ui.dp(c, 14);
        setPadding(p, Ui.dp(c, 10), p, p);
        setBackground(Ui.round(Ui.DOCK, Ui.dp(c, 16), Ui.withAlpha(Ui.LINEA, 0x55), Ui.dp(c, 1)));

        // Encabezado: nombre y botones pequeños
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titles = new LinearLayout(c);
        titles.setOrientation(VERTICAL);
        name = Ui.text(c, "", 16, Ui.PAPEL, Ui.MEDIUM);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        sub = Ui.text(c, "", 12, Ui.AZUL_PALIDO, Ui.REGULAR);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        subLp.topMargin = Ui.dp(c, 2);
        titles.addView(name);
        titles.addView(sub, subLp);
        head.addView(titles, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        bRefresh = small(c, IconView.REFRESH, "Volver a leer la pantalla");
        bFlip = small(c, IconView.FLIP, "Mover la tarjeta arriba o abajo");
        bMore = small(c, IconView.CHEVRON, "Ver más detalles");
        bRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onRefresh.run();
            }
        });
        bFlip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onFlip.run();
            }
        });
        bMore.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setExpanded(!expanded);
            }
        });
        head.addView(bRefresh);
        head.addView(bFlip);
        head.addView(bMore);
        addView(head);

        // Medida principal
        size = Ui.text(c, "", 30, Ui.PAPEL, Ui.BLACK);
        size.setFontFeatureSettings("tnum");
        LinearLayout.LayoutParams sizeLp = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        sizeLp.topMargin = Ui.dp(c, 8);
        addView(size, sizeLp);

        sub2 = Ui.text(c, "", 12, Ui.AZUL_PALIDO, Ui.REGULAR);
        sub2.setFontFeatureSettings("tnum");
        LinearLayout.LayoutParams sub2Lp = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        sub2Lp.topMargin = Ui.dp(c, 4);
        addView(sub2, sub2Lp);

        // Detalles (se abren con la flecha)
        details = new LinearLayout(c);
        details.setOrientation(VERTICAL);
        details.setVisibility(GONE);
        labPos = Ui.text(c, "Distancia a los bordes de la pantalla (dp)", 12, Ui.AZUL_PALIDO, Ui.REGULAR);
        pos = Ui.text(c, "", 14, Ui.PAPEL, Ui.MEDIUM);
        pos.setFontFeatureSettings("tnum");
        labText = Ui.text(c, "Texto", 12, Ui.AZUL_PALIDO, Ui.REGULAR);
        text = Ui.text(c, "", 14, Ui.PAPEL, Ui.MEDIUM);
        labExport = Ui.text(c, "Si lo exportas como imagen, en cada densidad (px)", 12, Ui.AZUL_PALIDO, Ui.REGULAR);
        export = Ui.text(c, "", 14, Ui.PAPEL, Ui.MEDIUM);
        export.setFontFeatureSettings("tnum");
        addDetail(c, labPos, pos, 12);
        addDetail(c, labText, text, 10);
        addDetail(c, labExport, export, 10);
        addView(details);

        buttons = new LinearLayout(c);
        buttons.setOrientation(HORIZONTAL);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        bl.topMargin = Ui.dp(c, 12);
        addView(buttons, bl);
    }

    private IconView small(Context c, int kind, String description) {
        IconView v = new IconView(c, kind);
        v.setScale(0.6f);
        v.setColor(Ui.AZUL_PALIDO);
        v.setContentDescription(description);
        v.setClickable(true);
        v.setBackground(Ui.ripple(null, Ui.dp(c, 20)));
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)));
        return v;
    }

    private void addDetail(Context c, TextView lab, TextView val, int topDp) {
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        a.topMargin = Ui.dp(c, topDp);
        details.addView(lab, a);
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        b.topMargin = Ui.dp(c, 3);
        details.addView(val, b);
    }

    private void setExpanded(boolean on) {
        expanded = on;
        details.setVisibility(on ? VISIBLE : GONE);
        bMore.setRotation(on ? 180f : 0f);
        bMore.setContentDescription(on ? "Ocultar detalles" : "Ver más detalles");
    }

    String summary() {
        return summary;
    }

    void setButtons(Btn... list) {
        Context c = getContext();
        buttons.removeAllViews();
        buttons.setVisibility(list.length == 0 ? GONE : VISIBLE);
        float r = Ui.dp(c, 10);
        for (int i = 0; i < list.length; i++) {
            final Btn b = list[i];
            TextView t = Ui.text(c, b.label, 13, b.on ? Ui.TINTA : Ui.PAPEL, Ui.MEDIUM);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setBackground(Ui.ripple(b.on
                    ? Ui.round(Ui.NARANJA, r)
                    : Ui.round(Ui.TINTA_2, r, Ui.withAlpha(Ui.LINEA, 0x55), Ui.dp(c, 1)), r));
            t.setClickable(true);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    b.action.run();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(c, 44), 1f);
            if (i > 0) lp.leftMargin = Ui.dp(c, 8);
            buttons.addView(t, lp);
        }
    }

    // ---- formato -----------------------------------------------------------

    private String d(float px) {
        return Metrics.fmt(m.dp(px));
    }

    private void setSize(String main, String unit, float mainSp) {
        size.setTextSize(mainSp);
        SpannableStringBuilder sb = new SpannableStringBuilder(main);
        if (unit != null && !unit.isEmpty()) {
            int s = sb.length();
            sb.append(' ').append(unit);
            sb.setSpan(new AbsoluteSizeSpan(15, true), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new ForegroundColorSpan(Ui.NARANJA), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        size.setText(sb);
    }

    private String pxMm(float w, float h) {
        return Math.round(w) + " \u00d7 " + Math.round(h) + " px  \u00b7  "
                + Metrics.fmt1(m.mmX(w)) + " \u00d7 " + Metrics.fmt1(m.mmY(h)) + " mm";
    }

    private void showMeasureMode(boolean showRefresh) {
        size.setVisibility(VISIBLE);
        sub2.setVisibility(VISIBLE);
        bMore.setVisibility(VISIBLE);
        bRefresh.setVisibility(showRefresh ? VISIBLE : GONE);
        name.setSingleLine(true);
        sub.setSingleLine(true);
        sub.setMaxLines(1);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        labPos.setVisibility(VISIBLE);
        pos.setVisibility(VISIBLE);
        labExport.setVisibility(VISIBLE);
        export.setVisibility(VISIBLE);
        details.setVisibility(expanded ? VISIBLE : GONE);
    }

    // ---- contenidos --------------------------------------------------------

    void bindElement(Picked p) {
        showMeasureMode(true);
        float w = p.bounds.width();
        float h = p.bounds.height();
        float wd = m.dp(w);
        float hd = m.dp(h);
        name.setText(p.label());
        sub.setText(p.sub());
        labPos.setText("Distancia a los bordes de la pantalla (dp)");
        setSize(d(w) + " \u00d7 " + d(h), "dp", 30);
        sub2.setText(pxMm(w, h));

        pos.setText("Izquierda " + d(p.bounds.left) + "  \u00b7  Arriba " + d(p.bounds.top)
                + "\nDerecha " + d(m.screenW - p.bounds.right) + "  \u00b7  Abajo " + d(m.screenH - p.bounds.bottom));
        export.setText(Metrics.assets(wd, hd));

        StringBuilder sum = new StringBuilder();
        sum.append(p.label());
        if (!p.viewId.isEmpty()) sum.append(" (").append(p.viewId).append(')');
        else if (!p.cls.isEmpty()) sum.append(" (").append(p.cls).append(')');
        sum.append("\nTama\u00f1o: ").append(d(w)).append(" \u00d7 ").append(d(h)).append(" dp (")
                .append(Math.round(w)).append(" \u00d7 ").append(Math.round(h)).append(" px)");
        sum.append("\nPosici\u00f3n: ").append(d(p.bounds.left)).append(" dp desde la izquierda, ")
                .append(d(p.bounds.top)).append(" dp desde arriba");

        if (!p.text.isEmpty()) {
            labText.setVisibility(VISIBLE);
            text.setVisibility(VISIBLE);
            String shown = "\u201c" + p.text + "\u201d";
            String line;
            if (p.textSizePx > 0) {
                line = Metrics.fmt(m.sp(p.textSizePx)) + " sp  \u00b7  " + shown;
                sum.append("\nTexto: ").append(Metrics.fmt(m.sp(p.textSizePx))).append(" sp ").append(shown);
            } else {
                line = shown;
                sum.append("\nTexto: ").append(shown);
            }
            text.setText(line);
            text.setMaxLines(2);
            text.setEllipsize(TextUtils.TruncateAt.END);
        } else {
            labText.setVisibility(GONE);
            text.setVisibility(GONE);
        }
        summary = sum.toString();
    }

    void bindCompare(Picked a, Picked b) {
        showMeasureMode(true);
        Gap g = Gap.of(a.bounds, b.bounds);
        name.setText("A y B");
        sub.setText("A: " + a.label() + "  \u00b7  B: " + b.label());

        String big;
        String unit;
        float sizeSp = 30;
        if (g.contain != Gap.NONE) {
            big = d(g.l) + " \u00b7 " + d(g.t) + " \u00b7 " + d(g.r) + " \u00b7 " + d(g.b);
            unit = "dp";
            sizeSp = 24;
        } else if (g.overlap) {
            big = "Se solapan";
            unit = "";
            sizeSp = 24;
        } else if (g.dx >= 0 && g.dy >= 0) {
            big = d(g.dx) + " \u00b7 " + d(g.dy);
            unit = "dp";
        } else if (g.dx >= 0) {
            big = d(g.dx);
            unit = "dp horizontal";
        } else if (g.dy >= 0) {
            big = d(g.dy);
            unit = "dp vertical";
        } else {
            big = "0";
            unit = "dp";
        }
        setSize(big, unit, sizeSp);

        String aSize = d(a.bounds.width()) + " \u00d7 " + d(a.bounds.height()) + " dp";
        String bSize = d(b.bounds.width()) + " \u00d7 " + d(b.bounds.height()) + " dp";
        sub2.setText("A " + aSize + "  \u00b7  B " + bSize);

        String explain;
        if (g.contain != Gap.NONE) {
            explain = (g.contain == Gap.B_IN_A ? "B est\u00e1 dentro de A" : "A est\u00e1 dentro de B")
                    + ". Holgura en dp:\nizquierda " + d(g.l) + "  \u00b7  arriba " + d(g.t)
                    + "  \u00b7  derecha " + d(g.r) + "  \u00b7  abajo " + d(g.b);
        } else if (g.overlap) {
            explain = "Los dos elementos se superponen.";
        } else {
            StringBuilder s = new StringBuilder("Separaci\u00f3n entre A y B:");
            if (g.dx >= 0) s.append("\nhorizontal ").append(d(g.dx)).append(" dp");
            if (g.dy >= 0) s.append("\nvertical ").append(d(g.dy)).append(" dp");
            explain = s.toString();
        }
        labPos.setVisibility(VISIBLE);
        pos.setVisibility(VISIBLE);
        labPos.setText("Relaci\u00f3n entre los dos");
        pos.setText(explain);
        labText.setVisibility(GONE);
        text.setVisibility(GONE);
        labExport.setVisibility(GONE);
        export.setVisibility(GONE);

        summary = "A: " + a.label() + " " + aSize + "\nB: " + b.label() + " " + bSize + "\n" + explain.replace(":\n", ": ").replace('\n', ' ');
    }

    void bindRuler(RectF r) {
        showMeasureMode(false);
        labPos.setText("Distancia a los bordes de la pantalla (dp)");
        float w = r.width();
        float h = r.height();
        name.setText("Regla");
        sub.setText("Arrastra las esquinas o los bordes para ajustar");
        setSize(d(w) + " \u00d7 " + d(h), "dp", 30);
        sub2.setText(pxMm(w, h));
        pos.setText("Izquierda " + d(r.left) + "  \u00b7  Arriba " + d(r.top)
                + "\nDerecha " + d(m.screenW - r.right) + "  \u00b7  Abajo " + d(m.screenH - r.bottom));
        export.setText(Metrics.assets(m.dp(w), m.dp(h)));
        labText.setVisibility(GONE);
        text.setVisibility(GONE);
        summary = "Medida con regla: " + d(w) + " \u00d7 " + d(h) + " dp ("
                + Math.round(w) + " \u00d7 " + Math.round(h) + " px)";
    }

    /** Mensaje corto con acciones, para cuando no hay nada que medir todavía. */
    void showNotice(String title, String body, Btn... list) {
        name.setText(title);
        name.setSingleLine(false);
        name.setMaxLines(2);
        sub.setText(body);
        sub.setSingleLine(false);
        sub.setMaxLines(6);
        sub.setEllipsize(null);
        size.setVisibility(GONE);
        sub2.setVisibility(GONE);
        details.setVisibility(GONE);
        bMore.setVisibility(GONE);
        bRefresh.setVisibility(GONE);
        setButtons(list);
        summary = "";
    }
}
