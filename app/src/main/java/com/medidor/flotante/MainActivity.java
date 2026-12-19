package com.medidor.flotante;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Pantalla principal: permisos, arranque del medidor y una guía de medidas. */
public class MainActivity extends Activity {
    private static final int REQ_NOTIF = 11;

    private final Handler main = new Handler(Looper.getMainLooper());
    private Metrics m;
    private LinearLayout page;

    private TextView overlayAction;
    private TextView overlayDone;
    private TextView a11yAction;
    private TextView a11yDone;
    private LinearLayout a11yTip;
    private TextView startBtn;
    private TextView startNote;
    private LinearLayout resultBox;
    private boolean askedNotif;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        m = new Metrics(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackground(new BlueprintBackground(m.density));
        final ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(28), dp(20), dp(40));
        scroll.addView(page, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets ins) {
                int l;
                int t;
                int r;
                int b;
                if (Build.VERSION.SDK_INT >= 30) {
                    Insets sys = ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    Insets ime = ins.getInsets(WindowInsets.Type.ime());
                    l = sys.left;
                    t = sys.top;
                    r = sys.right;
                    b = Math.max(sys.bottom, ime.bottom);
                } else {
                    l = ins.getSystemWindowInsetLeft();
                    t = ins.getSystemWindowInsetTop();
                    r = ins.getSystemWindowInsetRight();
                    b = ins.getSystemWindowInsetBottom();
                }
                scroll.setPadding(l, t, r, b);
                return ins;
            }
        });

        buildHeader();
        buildSetup();
        buildTools();
        buildUnits();
        buildReference();
        buildConverter();
        buildFooter();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    // ---- ayudas de diseño --------------------------------------------------

    private int dp(float v) {
        return Ui.dp(this, v);
    }

    private void add(LinearLayout parent, View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        parent.addView(v, lp);
    }

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(18), dp(18), dp(18), dp(18));
        c.setBackground(Ui.round(Ui.TINTA, dp(8), Ui.withAlpha(Ui.LINEA, 0x55), dp(1)));
        c.addView(Ui.text(this, title, 19, Ui.PAPEL, Ui.MEDIUM));
        add(page, c, 16);
        return c;
    }

    private TextView body(String s, float sizeSp, int color) {
        TextView t = Ui.text(this, s, sizeSp, color, Ui.REGULAR);
        t.setLineSpacing(0f, 1.18f);
        return t;
    }

    // ---- secciones ---------------------------------------------------------

    private void buildHeader() {
        TextView title = Ui.text(this, "Medidor UI", 40, Ui.PAPEL, Ui.BLACK);
        title.setLetterSpacing(-0.02f);
        page.addView(title);

        add(page, body("Mide cualquier bot\u00f3n, \u00edcono o texto de cualquier app, con las mismas unidades que usa Android.",
                16, Ui.AZUL_PALIDO), 10);

        add(page, new SpecimenView(this, m), 22);
        add(page, body("Estos cuadrados est\u00e1n a tama\u00f1o real en tu pantalla. Aqu\u00ed, 1 dp equivale a "
                + Metrics.fmt(m.density) + " px.", 13, Ui.AZUL_PALIDO), 2);
    }

    private void buildSetup() {
        LinearLayout c = card("Para empezar");

        overlayAction = Ui.button(this, "Permitir", true);
        overlayAction.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openOverlaySettings();
            }
        });
        overlayDone = Ui.text(this, "Listo", 15, Ui.CIAN, Ui.MEDIUM);
        add(c, stepRow("1. Mostrar sobre otras apps",
                "Deja que la burbuja flote encima de la app que quieres medir.",
                overlayAction, overlayDone), 14);

        a11yAction = Ui.button(this, "Activar", false);
        a11yAction.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAccessibilitySettings();
            }
        });
        a11yDone = Ui.text(this, "Listo", 15, Ui.CIAN, Ui.MEDIUM);
        add(c, stepRow("2. Lectura de pantalla",
                "Permite detectar botones, \u00edconos y textos con un toque. Es opcional: sin esto solo funciona la regla libre.",
                a11yAction, a11yDone), 18);

        a11yTip = new LinearLayout(this);
        a11yTip.setOrientation(LinearLayout.VERTICAL);
        a11yTip.setPadding(dp(14), dp(12), dp(14), dp(12));
        a11yTip.setBackground(Ui.round(Ui.TINTA_2, dp(8), Ui.withAlpha(Ui.NARANJA, 0x99), dp(1)));
        a11yTip.addView(body("Si al activarlo aparece un aviso de \u201cajuste restringido\u201d: abre la informaci\u00f3n de la app, "
                + "toca los tres puntos de arriba a la derecha, elige \u201cPermitir ajustes restringidos\u201d y vuelve a intentarlo.",
                13, Ui.PAPEL));
        TextView info = Ui.button(this, "Abrir informaci\u00f3n de la app", false);
        info.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAppInfo();
            }
        });
        add(a11yTip, info, 10);
        add(c, a11yTip, 12);

        startBtn = Ui.button(this, "Iniciar medidor", true);
        startBtn.setTextSize(16);
        startBtn.setMinHeight(dp(54));
        startBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onStartStop();
            }
        });
        add(c, startBtn, 22);

        startNote = body("", 13, Ui.AZUL_PALIDO);
        startNote.setGravity(Gravity.CENTER_HORIZONTAL);
        add(c, startNote, 10);
    }

    private LinearLayout stepRow(String title, String desc, TextView action, TextView done) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.addView(Ui.text(this, title, 15, Ui.PAPEL, Ui.MEDIUM));
        add(left, body(desc, 13, Ui.AZUL_PALIDO), 4);
        row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout right = new FrameLayout(this);
        right.addView(action, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.END | Gravity.CENTER_VERTICAL));
        right.addView(done, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.END | Gravity.CENTER_VERTICAL));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.leftMargin = dp(12);
        row.addView(right, rl);
        return row;
    }

    private void buildTools() {
        LinearLayout c = card("Qu\u00e9 hace cada herramienta");
        add(c, toolRow(IconView.ELEMENT, "Elemento",
                "Toca un bot\u00f3n, \u00edcono o texto de cualquier app y ver\u00e1s su tama\u00f1o, su posici\u00f3n y su distancia a los bordes. "
                        + "Arrastra el dedo para recorrer la pantalla."), 14);
        add(c, toolRow(IconView.RULER, "Regla",
                "Dibuja una caja y aj\u00fastala con las esquinas. Sirve para im\u00e1genes, dibujos y todo lo que no se detecta solo."), 16);
        add(c, toolRow(IconView.GRID, "Cuadr\u00edcula",
                "Pinta una rejilla de 8 o 4 dp sobre la app para revisar alineaciones y espacios."), 16);
        add(c, body("Dentro de Elemento: \u201cPadre\u201d e \u201cHijo\u201d suben o bajan un nivel, y \u201cComparar\u201d mide el espacio entre dos elementos. "
                + "Para volver a usar tu app, toca otra vez la herramienta.", 13, Ui.AZUL_PALIDO), 16);
    }

    private LinearLayout toolRow(int kind, String title, String desc) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        IconView ic = new IconView(this, kind);
        ic.setColor(Ui.PAPEL);
        ic.setBackground(Ui.circle(Ui.TINTA_2, Ui.withAlpha(Ui.LINEA, 0x66), dp(1)));
        row.addView(ic, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(Ui.text(this, title, 15, Ui.PAPEL, Ui.MEDIUM));
        add(texts, body(desc, 13, Ui.AZUL_PALIDO), 3);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tl.leftMargin = dp(14);
        row.addView(texts, tl);
        return row;
    }

    private void buildUnits() {
        LinearLayout c = card("Qu\u00e9 significa cada medida");
        add(c, unitRow("dp", "Para tama\u00f1os y m\u00e1rgenes. Un elemento de 48 dp se ve igual de grande en cualquier tel\u00e9fono. "
                + "En el tuyo, 1 dp = " + Metrics.fmt(m.density) + " px."), 14);
        add(c, unitRow("sp", "Como dp, pero solo para letras: cambia si la persona agranda el texto en Ajustes."), 14);
        add(c, unitRow("px", "Los puntos reales de la pantalla. \u00datil para exportar im\u00e1genes."), 14);
        add(c, unitRow("mm", "Mil\u00edmetros aproximados sobre tu pantalla."), 14);
    }

    private LinearLayout unitRow(String unit, String desc) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView u = Ui.text(this, unit, 22, Ui.NARANJA, Ui.BLACK);
        row.addView(u, new LinearLayout.LayoutParams(dp(44), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(body(desc, 14, Ui.PAPEL), tl);
        return row;
    }

    private void buildReference() {
        LinearLayout c = card("Medidas habituales");
        add(c, body("Referencias de Material Design. Tu dise\u00f1o puede variar.", 13, Ui.AZUL_PALIDO), 4);
        String[][] rows = {
                {"\u00c1rea m\u00ednima para tocar", "48 dp"},
                {"\u00cdcono est\u00e1ndar", "24 dp"},
                {"Bot\u00f3n flotante", "56 dp"},
                {"Alto de un bot\u00f3n", "40 dp"},
                {"Barra superior", "56\u201364 dp"},
                {"Barra inferior de pesta\u00f1as", "56\u201380 dp"},
                {"Fila de una lista", "56\u201388 dp"},
                {"Margen lateral de la pantalla", "16 dp"},
                {"Espacio base", "8 dp"},
                {"Texto normal", "14\u201316 sp"},
                {"T\u00edtulo de pantalla", "20\u201322 sp"},
                {"\u00cdcono de la app", "48 dp"},
        };
        for (int i = 0; i < rows.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(40));
            TextView k = Ui.text(this, rows[i][0], 14, Ui.PAPEL, Ui.REGULAR);
            TextView v = Ui.text(this, rows[i][1], 15, Ui.NARANJA, Ui.MEDIUM);
            v.setFontFeatureSettings("tnum");
            row.addView(k, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(v);
            if (i > 0) {
                View line = new View(this);
                line.setBackgroundColor(Ui.withAlpha(Ui.LINEA, 0x33));
                add(c, line, 0);
                ((LinearLayout.LayoutParams) line.getLayoutParams()).height = dp(1);
            }
            add(c, row, 0);
        }
    }

    private void buildConverter() {
        LinearLayout c = card("Convertir dp a p\u00edxeles");
        add(c, body("Escribe una medida en dp y mira cu\u00e1ntos p\u00edxeles necesita una imagen en cada densidad.",
                13, Ui.AZUL_PALIDO), 4);

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        et.setImeOptions(EditorInfo.IME_ACTION_DONE);
        et.setSingleLine(true);
        et.setSelectAllOnFocus(true);
        et.setTextColor(Ui.PAPEL);
        et.setHintTextColor(Ui.withAlpha(Ui.PAPEL, 0x80));
        et.setHint("48");
        et.setTextSize(20);
        et.setTypeface(Ui.MEDIUM);
        et.setPadding(dp(14), dp(12), dp(14), dp(12));
        et.setBackground(Ui.round(Ui.TINTA_2, dp(10), Ui.withAlpha(Ui.LINEA, 0x66), dp(1)));
        et.setMinHeight(dp(52));
        inputRow.addView(et, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView unit = Ui.text(this, "dp", 18, Ui.NARANJA, Ui.BLACK);
        LinearLayout.LayoutParams ul = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ul.leftMargin = dp(12);
        inputRow.addView(unit, ul);
        add(c, inputRow, 14);

        resultBox = new LinearLayout(this);
        resultBox.setOrientation(LinearLayout.VERTICAL);
        add(c, resultBox, 12);

        et.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderConversion(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        et.setText("48");
        et.setSelection(et.getText().length());
    }

    private void renderConversion(String raw) {
        resultBox.removeAllViews();
        float v;
        try {
            v = Float.parseFloat(raw.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            v = Float.NaN;
        }
        if (Float.isNaN(v) || v < 0f || v > 5000f) {
            resultBox.addView(Ui.text(this, "Escribe un n\u00famero, por ejemplo 48", 13, Ui.AZUL_PALIDO, Ui.REGULAR));
            return;
        }
        for (int i = 0; i < Metrics.BUCKETS.length; i++) {
            addResult(Metrics.BUCKETS[i] + "  \u00d7" + Metrics.fmt(Metrics.FACTORS[i]),
                    Math.round(v * Metrics.FACTORS[i]) + " px", false);
        }
        float px = v * m.density;
        addResult("Tu tel\u00e9fono  \u00d7" + Metrics.fmt(m.density),
                Math.round(px) + " px  \u00b7  " + Metrics.fmt1(m.mmX(px)) + " mm", true);
    }

    private void addResult(String label, String value, boolean highlight) {
        if (highlight) {
            View line = new View(this);
            line.setBackgroundColor(Ui.withAlpha(Ui.LINEA, 0x55));
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
            ll.topMargin = dp(6);
            resultBox.addView(line, ll);
        }
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(36));
        TextView k = Ui.text(this, label, 14, highlight ? Ui.PAPEL : Ui.AZUL_PALIDO,
                highlight ? Ui.MEDIUM : Ui.REGULAR);
        TextView val = Ui.text(this, value, 15, Ui.NARANJA, Ui.MEDIUM);
        val.setFontFeatureSettings("tnum");
        row.addView(k, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(val);
        resultBox.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void buildFooter() {
        TextView t = body("Medidor UI no usa Internet ni guarda nada. Solo lee el tama\u00f1o y la posici\u00f3n de lo que hay en pantalla.",
                12, Ui.AZUL_PALIDO);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        add(page, t, 24);
    }

    // ---- estado y acciones -------------------------------------------------

    private boolean a11yEnabled() {
        String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (s == null) return false;
        String full = getPackageName() + "/" + InspectorService.class.getName();
        String shortName = getPackageName() + "/." + InspectorService.class.getSimpleName();
        for (String part : s.split(":")) {
            if (part.equalsIgnoreCase(full) || part.equalsIgnoreCase(shortName)) return true;
        }
        return false;
    }

    private void refresh() {
        boolean overlay = Settings.canDrawOverlays(this);
        overlayDone.setVisibility(overlay ? View.VISIBLE : View.GONE);
        overlayAction.setVisibility(overlay ? View.GONE : View.VISIBLE);

        boolean a11y = a11yEnabled();
        a11yDone.setVisibility(a11y ? View.VISIBLE : View.GONE);
        a11yAction.setVisibility(a11y ? View.GONE : View.VISIBLE);
        a11yTip.setVisibility(!a11y && Build.VERSION.SDK_INT >= 33 ? View.VISIBLE : View.GONE);

        boolean on = OverlayService.running;
        startBtn.setText(on ? "Detener medidor" : "Iniciar medidor");
        float r = dp(10);
        if (on) {
            startBtn.setTextColor(Ui.PAPEL);
            startBtn.setBackground(Ui.ripple(Ui.round(Ui.TINTA_2, r, Ui.withAlpha(Ui.LINEA, 0x66), dp(1)), r));
            startNote.setText("El medidor est\u00e1 activo. Busca la burbuja naranja sobre tus apps.");
        } else {
            startBtn.setTextColor(Ui.TINTA);
            startBtn.setBackground(Ui.ripple(Ui.round(Ui.NARANJA, r), r));
            startNote.setText(overlay
                    ? "Despu\u00e9s abre la app que quieres medir y toca la burbuja naranja."
                    : "Primero permite el paso 1 para poder iniciar.");
        }
    }

    private void onStartStop() {
        if (OverlayService.running) {
            stopService(new Intent(this, OverlayService.class));
            main.postDelayed(new Runnable() {
                @Override
                public void run() {
                    refresh();
                }
            }, 400);
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            openOverlaySettings();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && !askedNotif
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            askedNotif = true;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
            return;
        }
        launch();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIF) launch();
    }

    private void launch() {
        startForegroundService(new Intent(this, OverlayService.class));
        Toast.makeText(this, "Medidor activo. Abre la app que quieres medir.", Toast.LENGTH_LONG).show();
        moveTaskToBack(true);
    }

    private void openOverlaySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
        } catch (RuntimeException e) {
            Toast.makeText(this, "Abre Ajustes y permite \u201cMostrar sobre otras apps\u201d.", Toast.LENGTH_LONG).show();
        }
    }

    private void openAccessibilitySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (RuntimeException e) {
            Toast.makeText(this, "Abre Ajustes > Accesibilidad y activa Medidor UI.", Toast.LENGTH_LONG).show();
        }
    }

    private void openAppInfo() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        } catch (RuntimeException e) {
            Toast.makeText(this, "Abre Ajustes > Apps > Medidor UI.", Toast.LENGTH_LONG).show();
        }
    }
}
