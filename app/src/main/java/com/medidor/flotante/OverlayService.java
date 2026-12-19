package com.medidor.flotante;

import android.animation.ValueAnimator;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Dueño de todas las ventanas flotantes: burbuja con herramientas, cuadrícula,
 * escenario de medición (lienzo + tarjeta) y avisos cortos.
 */
public class OverlayService extends Service {
    static final String ACTION_STOP = "com.medidor.flotante.action.STOP";
    private static final String CHANNEL = "medidor_activo";
    private static final int NOTIF_ID = 1001;
    static volatile boolean running;

    private static final int TOOL_NONE = 0;
    private static final int TOOL_ELEMENT = 1;
    private static final int TOOL_RULER = 2;

    private static final int FLAGS_BASE = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;
    private static final int NOT_TOUCHABLE = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    private WindowManager wm;
    private Metrics m;

    private GridView grid;
    private WindowManager.LayoutParams gridLp;
    private int gridStep;

    private FrameLayout stage;
    private WindowManager.LayoutParams stageLp;
    private MeasureView measure;
    private InfoCard card;
    private boolean cardTop;

    private TextView hint;

    private LinearLayout launcher;
    private WindowManager.LayoutParams launcherLp;
    private IconView bubble;
    private IconView btnElement;
    private IconView btnRuler;
    private IconView btnGrid;
    private LinearLayout tools;
    private boolean dockOpen;

    private int activeTool = TOOL_NONE;

    // Modo elemento
    private List<Picked> snap = new ArrayList<>();
    private int snapGen;
    private boolean loading;
    private int sel = -1;
    private int cmp = -1;
    private boolean compare;
    private int lastX;
    private int lastY;

    // ---- ciclo de vida -----------------------------------------------------

    @Override
    public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        m = new Metrics(this);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startAsForeground();
        if (launcher == null) {
            if (!Settings.canDrawOverlays(this)) {
                toast("Falta el permiso \u201cMostrar sobre otras apps\u201d.");
                stopSelf();
                return START_NOT_STICKY;
            }
            try {
                buildWindows();
                running = true;
            } catch (RuntimeException e) {
                toast("No se pudo mostrar la burbuja.");
                stopSelf();
            }
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        main.removeCallbacksAndMessages(null);
        snapGen++;
        worker.shutdownNow();
        removeSafe(launcher);
        removeSafe(hint);
        removeSafe(stage);
        removeSafe(grid);
        launcher = null;
        hint = null;
        stage = null;
        grid = null;
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (launcher == null || stage == null || grid == null) return;
        m.refresh(this);
        stageLp.width = m.screenW;
        stageLp.height = m.screenH;
        gridLp.width = m.screenW;
        gridLp.height = m.screenH;
        try {
            wm.updateViewLayout(stage, stageLp);
            wm.updateViewLayout(grid, gridLp);
        } catch (RuntimeException ignored) {
            // la ventana ya no existe
        }
        clampLauncher();
        updateLauncher();
        applyCardPosition();
        if (activeTool == TOOL_ELEMENT) {
            sel = -1;
            cmp = -1;
            snap = new ArrayList<>();
            measure.setElements(null, null);
            card.setVisibility(View.GONE);
            final int gen = ++snapGen;
            main.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (gen == snapGen && activeTool == TOOL_ELEMENT) loadSnapshot();
                }
            }, 450);
        } else if (activeTool == TOOL_RULER) {
            measure.centerBox();
            renderRuler(measure.box(), true);
        }
    }

    private void startAsForeground() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Medidor activo",
                NotificationManager.IMPORTANCE_LOW);
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);

        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pOpen = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop = new Intent(this, OverlayService.class).setAction(ACTION_STOP);
        PendingIntent pStop = PendingIntent.getService(this, 1, stop,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Action act = new Notification.Action.Builder(
                Icon.createWithResource(this, R.drawable.ic_stat_measure),
                getString(R.string.notif_stop), pStop).build();

        Notification.Builder nb = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_measure)
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(getString(R.string.notif_text))
                .setContentIntent(pOpen)
                .addAction(act)
                .setOngoing(true)
                .setColor(Ui.NARANJA);
        if (Build.VERSION.SDK_INT >= 31) {
            nb.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        Notification n = nb.build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, n);
        }
    }

    // ---- ventanas ----------------------------------------------------------

    private WindowManager.LayoutParams lp(int w, int h, int flags) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        if (Build.VERSION.SDK_INT >= 30) {
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else if (Build.VERSION.SDK_INT >= 28) {
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return p;
    }

    private void buildWindows() {
        // 1) Cuadrícula: pasiva, los toques la atraviesan.
        grid = new GridView(this, m);
        grid.setVisibility(View.GONE);
        gridLp = lp(m.screenW, m.screenH, FLAGS_BASE | NOT_TOUCHABLE);
        gridLp.alpha = 0.79f;
        wm.addView(grid, gridLp);

        // 2) Escenario de medición: lienzo + tarjeta. Oculto y sin toques hasta usarlo.
        stage = new FrameLayout(this);
        measure = new MeasureView(this, m);
        measure.setListener(new MeasureView.Listener() {
            @Override
            public void onPoint(int x, int y, boolean up) {
                handlePoint(x, y, up);
            }

            @Override
            public void onRuler(RectF box, boolean finished) {
                renderRuler(box, finished);
            }
        });
        stage.addView(measure, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        card = new InfoCard(this, m, new Runnable() {
            @Override
            public void run() {
                refreshSnapshot();
            }
        }, new Runnable() {
            @Override
            public void run() {
                flipCard();
            }
        });
        card.setClickable(true);
        card.setVisibility(View.GONE);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        cl.leftMargin = m.px(12);
        cl.rightMargin = m.px(12);
        stage.addView(card, cl);
        applyCardPosition();
        stage.setVisibility(View.GONE);
        stageLp = lp(m.screenW, m.screenH, FLAGS_BASE | NOT_TOUCHABLE);
        wm.addView(stage, stageLp);

        // 3) Aviso corto en la parte de arriba.
        hint = Ui.text(this, "", 13, Ui.PAPEL, Ui.MEDIUM);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(m.px(16), m.px(10), m.px(16), m.px(10));
        hint.setMaxWidth(m.screenW - m.px(32));
        hint.setBackground(Ui.round(Ui.DOCK, m.px(20), Ui.withAlpha(Ui.LINEA, 0x55), m.px(1)));
        hint.setVisibility(View.GONE);
        WindowManager.LayoutParams hl = lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, FLAGS_BASE | NOT_TOUCHABLE);
        hl.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        hl.y = statusBarH() + m.px(8);
        hl.alpha = 0.79f;
        wm.addView(hint, hl);

        // 4) Burbuja y herramientas: siempre encima de todo lo demás.
        launcher = new LinearLayout(this);
        launcher.setOrientation(LinearLayout.VERTICAL);
        launcher.setGravity(Gravity.CENTER_HORIZONTAL);

        bubble = new IconView(this, IconView.BUBBLE);
        bubble.setScale(0.56f);
        bubble.setColor(Ui.NARANJA);
        bubble.setContentDescription("Medidor UI. Toca para abrir las herramientas");
        styleBubble();
        bubble.setOnTouchListener(new BubbleTouch());
        launcher.addView(bubble, new LinearLayout.LayoutParams(m.px(52), m.px(52)));

        tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.VERTICAL);
        tools.setPadding(m.px(4), m.px(4), m.px(4), m.px(4));
        tools.setBackground(Ui.round(Ui.DOCK, m.px(26), Ui.withAlpha(Ui.LINEA, 0x66), m.px(1)));
        tools.setVisibility(View.GONE);
        btnElement = addTool(IconView.ELEMENT, "Medir un elemento", new Runnable() {
            @Override
            public void run() {
                toggleTool(TOOL_ELEMENT);
            }
        });
        btnRuler = addTool(IconView.RULER, "Regla libre", new Runnable() {
            @Override
            public void run() {
                toggleTool(TOOL_RULER);
            }
        });
        btnGrid = addTool(IconView.GRID, "Cuadr\u00edcula", new Runnable() {
            @Override
            public void run() {
                cycleGrid();
            }
        });
        addTool(IconView.CLOSE, "Cerrar el medidor", new Runnable() {
            @Override
            public void run() {
                stopSelf();
            }
        });
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(
                m.px(52), ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.topMargin = m.px(8);
        launcher.addView(tools, tl);

        launcherLp = lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, FLAGS_BASE);
        launcherLp.x = m.screenW - m.px(52) - m.px(6);
        launcherLp.y = Math.round(m.screenH * 0.28f);
        wm.addView(launcher, launcherLp);
        scheduleIdle();
    }

    private IconView addTool(int kind, String description, final Runnable action) {
        IconView v = new IconView(this, kind);
        v.setContentDescription(description);
        v.setClickable(true);
        v.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                action.run();
            }
        });
        styleTool(v, false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(m.px(44), m.px(44));
        p.topMargin = m.px(2);
        p.bottomMargin = m.px(2);
        tools.addView(v, p);
        return v;
    }

    private void styleTool(IconView v, boolean on) {
        v.setColor(on ? Ui.TINTA : Ui.PAPEL);
        GradientDrawable fill = Ui.circle(on ? Ui.NARANJA : 0x00000000, 0, 0);
        GradientDrawable mask = Ui.circle(0xFFFFFFFF, 0, 0);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), fill, mask));
    }

    private void styleBubble() {
        bubble.setBackground(Ui.circle(Ui.DOCK,
                dockOpen ? Ui.NARANJA : Ui.withAlpha(Ui.LINEA, 0x66),
                dockOpen ? m.px(2) : m.px(1)));
    }

    private void removeSafe(View v) {
        if (v == null) return;
        try {
            wm.removeViewImmediate(v);
        } catch (RuntimeException ignored) {
            // ya estaba quitada
        }
    }

    private void toast(String s) {
        Toast.makeText(getApplicationContext(), s, Toast.LENGTH_LONG).show();
    }

    private int statusBarH() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : m.px(24);
    }

    private int navBarH() {
        int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : 0;
    }

    // ---- burbuja -----------------------------------------------------------

    private final class BubbleTouch implements View.OnTouchListener {
        private int startX;
        private int startY;
        private float touchX;
        private float touchY;
        private boolean dragging;
        private final int slop = ViewConfiguration.get(OverlayService.this).getScaledTouchSlop();

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startX = launcherLp.x;
                    startY = launcherLp.y;
                    touchX = e.getRawX();
                    touchY = e.getRawY();
                    dragging = false;
                    wake();
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getRawX() - touchX;
                    float dy = e.getRawY() - touchY;
                    if (!dragging && Math.hypot(dx, dy) > slop) dragging = true;
                    if (dragging) {
                        launcherLp.x = startX + Math.round(dx);
                        launcherLp.y = startY + Math.round(dy);
                        clampLauncher();
                        updateLauncher();
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    if (dragging) snapToEdge();
                    else toggleDock();
                    scheduleIdle();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    if (dragging) snapToEdge();
                    scheduleIdle();
                    return true;
                default:
                    return false;
            }
        }
    }

    private int launcherW() {
        return launcher.getWidth() > 0 ? launcher.getWidth() : m.px(52);
    }

    private int launcherH() {
        return launcher.getHeight() > 0 ? launcher.getHeight() : m.px(52);
    }

    private void clampLauncher() {
        launcherLp.x = Math.max(0, Math.min(m.screenW - launcherW(), launcherLp.x));
        launcherLp.y = Math.max(0, Math.min(m.screenH - launcherH(), launcherLp.y));
    }

    private void updateLauncher() {
        if (launcher == null) return;
        try {
            wm.updateViewLayout(launcher, launcherLp);
        } catch (RuntimeException ignored) {
            // la ventana ya no existe
        }
    }

    private void snapToEdge() {
        int w = launcherW();
        final int target = (launcherLp.x + w / 2 < m.screenW / 2) ? m.px(6) : m.screenW - w - m.px(6);
        ValueAnimator a = ValueAnimator.ofInt(launcherLp.x, target);
        a.setDuration(220);
        a.setInterpolator(new DecelerateInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                launcherLp.x = (Integer) animation.getAnimatedValue();
                updateLauncher();
            }
        });
        a.start();
    }

    private void toggleDock() {
        dockOpen = !dockOpen;
        tools.setVisibility(dockOpen ? View.VISIBLE : View.GONE);
        styleBubble();
        launcher.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int maxY = m.screenH - launcher.getMeasuredHeight() - m.px(24);
        if (launcherLp.y > maxY) launcherLp.y = Math.max(0, maxY);
        updateLauncher();
    }

    private final Runnable idleFade = new Runnable() {
        @Override
        public void run() {
            if (launcher != null && !dockOpen) launcher.animate().alpha(0.5f).setDuration(400).start();
        }
    };

    private void wake() {
        if (launcher == null) return;
        launcher.animate().cancel();
        launcher.setAlpha(1f);
        main.removeCallbacks(idleFade);
    }

    private void scheduleIdle() {
        main.removeCallbacks(idleFade);
        main.postDelayed(idleFade, 3500);
    }

    // ---- avisos ------------------------------------------------------------

    private final Runnable hideHint = new Runnable() {
        @Override
        public void run() {
            if (hint == null) return;
            hint.animate().alpha(0f).setDuration(250).withEndAction(new Runnable() {
                @Override
                public void run() {
                    if (hint != null) hint.setVisibility(View.GONE);
                }
            }).start();
        }
    };

    private void showHint(String s) {
        if (hint == null) return;
        hint.setText(s);
        hint.animate().cancel();
        hint.setAlpha(0f);
        hint.setVisibility(View.VISIBLE);
        hint.animate().alpha(1f).setDuration(150).start();
        main.removeCallbacks(hideHint);
        main.postDelayed(hideHint, 3600);
    }

    private void tick() {
        if (measure != null) measure.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    // ---- herramientas ------------------------------------------------------

    private void toggleTool(int tool) {
        if (activeTool == tool) {
            setTool(TOOL_NONE);
            showHint("Medici\u00f3n en pausa. Usa tu app con normalidad.");
        } else {
            setTool(tool);
        }
    }

    private void setTool(int tool) {
        activeTool = tool;
        styleTool(btnElement, tool == TOOL_ELEMENT);
        styleTool(btnRuler, tool == TOOL_RULER);
        if (tool == TOOL_NONE) {
            snapGen++;
            stage.setVisibility(View.GONE);
            stageLp.flags |= NOT_TOUCHABLE;
            try {
                wm.updateViewLayout(stage, stageLp);
            } catch (RuntimeException ignored) {
                // la ventana ya no existe
            }
            return;
        }
        stage.setVisibility(View.VISIBLE);
        stageLp.flags &= ~NOT_TOUCHABLE;
        try {
            wm.updateViewLayout(stage, stageLp);
        } catch (RuntimeException ignored) {
            // la ventana ya no existe
        }
        if (tool == TOOL_ELEMENT) startElementMode();
        else startRulerMode();
    }

    private void cycleGrid() {
        gridStep = gridStep == 0 ? 8 : (gridStep == 8 ? 4 : 0);
        if (gridStep == 0) {
            grid.setVisibility(View.GONE);
            showHint("Cuadr\u00edcula apagada");
        } else {
            grid.setStepDp(gridStep);
            grid.setVisibility(View.VISIBLE);
            showHint(gridStep == 8
                    ? "Cuadr\u00edcula de 8 dp. T\u00f3cala otra vez para usar la de 4 dp."
                    : "Cuadr\u00edcula de 4 dp. T\u00f3cala otra vez para apagarla.");
        }
        styleTool(btnGrid, gridStep != 0);
    }

    // ---- tarjeta -----------------------------------------------------------

    private void applyCardPosition() {
        if (card == null) return;
        FrameLayout.LayoutParams cl = (FrameLayout.LayoutParams) card.getLayoutParams();
        cl.gravity = cardTop ? Gravity.TOP : Gravity.BOTTOM;
        cl.topMargin = statusBarH() + m.px(8);
        cl.bottomMargin = navBarH() + m.px(8);
        card.setLayoutParams(cl);
    }

    private void flipCard() {
        cardTop = !cardTop;
        applyCardPosition();
    }

    /** Si la tarjeta tapa lo que se está midiendo, se pasa al otro lado (si ahí no estorba). */
    private void maybeFlipFor(float top, float bottom) {
        if (card.getVisibility() != View.VISIBLE) return;
        int ch = card.getHeight() > 0 ? card.getHeight() : m.px(190);
        int gap = m.px(8);
        int yTop = statusBarH() + gap;
        int yBottom = m.screenH - navBarH() - gap - ch;
        int now = cardTop ? yTop : yBottom;
        int other = cardTop ? yBottom : yTop;
        boolean overNow = bottom > now && top < now + ch;
        boolean overOther = bottom > other && top < other + ch;
        if (overNow && !overOther) flipCard();
    }

    private void copySummary() {
        String s = card.summary();
        if (s == null || s.isEmpty()) return;
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("Medidas", s));
            showHint("Medidas copiadas");
        }
    }

    // ---- modo elemento -----------------------------------------------------

    private void startElementMode() {
        measure.setMode(MeasureView.MODE_ELEMENT);
        measure.setElements(null, null);
        sel = -1;
        cmp = -1;
        compare = false;
        snap = new ArrayList<>();
        card.setVisibility(View.GONE);
        if (InspectorService.instance == null) {
            showNeedAccessibility();
            return;
        }
        showHint("Toca un elemento para medirlo. Arrastra el dedo para recorrer la pantalla.");
        loadSnapshot();
    }

    private void refreshSnapshot() {
        if (activeTool != TOOL_ELEMENT) return;
        sel = -1;
        cmp = -1;
        compare = false;
        measure.setElements(null, null);
        card.setVisibility(View.GONE);
        if (InspectorService.instance == null) {
            showNeedAccessibility();
            return;
        }
        showHint("Leyendo la pantalla\u2026");
        loadSnapshot();
    }

    private void loadSnapshot() {
        final InspectorService svc = InspectorService.instance;
        if (svc == null) return;
        loading = true;
        final int gen = ++snapGen;
        worker.execute(new Runnable() {
            @Override
            public void run() {
                List<Picked> list;
                try {
                    list = svc.snapshot();
                } catch (RuntimeException e) {
                    list = new ArrayList<>();
                }
                final List<Picked> res = list;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (gen != snapGen) return;
                        loading = false;
                        snap = res;
                        if (res.isEmpty() && activeTool == TOOL_ELEMENT) showEmptyNotice();
                    }
                });
            }
        });
    }

    private void showNeedAccessibility() {
        card.setVisibility(View.VISIBLE);
        card.showNotice("Falta activar la lectura de pantalla",
                "Con ella detecto botones, \u00edconos y textos con un toque. La regla libre ya funciona sin esto.",
                new InfoCard.Btn("Activar", new Runnable() {
                    @Override
                    public void run() {
                        openAccessibilitySettings();
                    }
                }, true),
                new InfoCard.Btn("Reintentar", new Runnable() {
                    @Override
                    public void run() {
                        startElementMode();
                    }
                }, false),
                new InfoCard.Btn("Usar regla", new Runnable() {
                    @Override
                    public void run() {
                        setTool(TOOL_RULER);
                    }
                }, false));
        applyCardPosition();
    }

    private void showEmptyNotice() {
        card.setVisibility(View.VISIBLE);
        card.showNotice("No detect\u00e9 elementos aqu\u00ed",
                "Algunas pantallas (juegos, videos, im\u00e1genes) no muestran sus elementos. Usa la regla para medirlas.",
                new InfoCard.Btn("Reintentar", new Runnable() {
                    @Override
                    public void run() {
                        startElementMode();
                    }
                }, false),
                new InfoCard.Btn("Usar regla", new Runnable() {
                    @Override
                    public void run() {
                        setTool(TOOL_RULER);
                    }
                }, true));
        applyCardPosition();
    }

    private void openAccessibilitySettings() {
        try {
            Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (RuntimeException e) {
            toast("Abre Ajustes > Accesibilidad y activa Medidor UI.");
        }
    }

    private void handlePoint(int x, int y, boolean up) {
        lastX = x;
        lastY = y;
        if (loading && snap.isEmpty()) {
            if (up) showHint("Leyendo la pantalla\u2026");
            return;
        }
        int idx = Picked.indexAt(snap, x, y);
        if (idx < 0) {
            if (up && snap.isEmpty() && InspectorService.instance != null) showEmptyNotice();
            return;
        }
        if (compare && sel >= 0) {
            if (idx != cmp && idx != sel) {
                cmp = idx;
                tick();
                renderSelection();
            }
        } else if (idx != sel) {
            sel = idx;
            cmp = -1;
            tick();
            renderSelection();
        }
        if (up) flipForSelection();
    }

    private void flipForSelection() {
        if (sel < 0 || sel >= snap.size()) return;
        Rect a = snap.get(sel).bounds;
        float top = a.top;
        float bottom = a.bottom;
        if (compare && cmp >= 0 && cmp < snap.size()) {
            Rect b = snap.get(cmp).bounds;
            top = Math.min(top, b.top);
            bottom = Math.max(bottom, b.bottom);
        }
        maybeFlipFor(top, bottom);
    }

    private void renderSelection() {
        if (sel < 0 || sel >= snap.size()) {
            measure.setElements(null, null);
            card.setVisibility(View.GONE);
            return;
        }
        Picked a = snap.get(sel);
        Picked b = (compare && cmp >= 0 && cmp < snap.size()) ? snap.get(cmp) : null;
        measure.setElements(a.bounds, b != null ? b.bounds : null);
        card.setVisibility(View.VISIBLE);
        if (b != null) card.bindCompare(a, b);
        else card.bindElement(a);
        card.setButtons(
                new InfoCard.Btn("Padre", new Runnable() {
                    @Override
                    public void run() {
                        goParent();
                    }
                }, false),
                new InfoCard.Btn("Hijo", new Runnable() {
                    @Override
                    public void run() {
                        goChild();
                    }
                }, false),
                new InfoCard.Btn(compare ? "Quitar B" : "Comparar", new Runnable() {
                    @Override
                    public void run() {
                        toggleCompare();
                    }
                }, compare),
                new InfoCard.Btn("Copiar", new Runnable() {
                    @Override
                    public void run() {
                        copySummary();
                    }
                }, false));
        loadTextSize(a);
    }

    /** El tamaño de letra se pide aparte porque tarda un poco. */
    private void loadTextSize(final Picked p) {
        if (p.text.isEmpty() || p.textSizePx > 0 || p.sizeTried) return;
        p.sizeTried = true;
        worker.execute(new Runnable() {
            @Override
            public void run() {
                InspectorService svc = InspectorService.instance;
                if (svc == null) return;
                final float px = svc.textSizePx(p);
                if (px <= 0) return;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        p.textSizePx = px;
                        if (sel >= 0 && sel < snap.size() && snap.get(sel) == p) renderSelection();
                    }
                });
            }
        });
    }

    private void goParent() {
        if (sel < 0) return;
        int p = Picked.distinctParent(snap, sel);
        if (p < 0) {
            showHint("Es el elemento m\u00e1s grande de esta zona");
            return;
        }
        sel = p;
        if (cmp == sel) cmp = -1;
        tick();
        renderSelection();
        flipForSelection();
    }

    private void goChild() {
        if (sel < 0) return;
        int c = Picked.childAt(snap, sel, lastX, lastY);
        if (c < 0) {
            showHint("No hay nada m\u00e1s peque\u00f1o aqu\u00ed");
            return;
        }
        sel = c;
        if (cmp == sel) cmp = -1;
        tick();
        renderSelection();
        flipForSelection();
    }

    private void toggleCompare() {
        if (sel < 0) {
            showHint("Primero toca un elemento (A)");
            return;
        }
        compare = !compare;
        cmp = -1;
        showHint(compare ? "Ahora toca el elemento B" : "Comparaci\u00f3n apagada");
        renderSelection();
    }

    // ---- modo regla --------------------------------------------------------

    private void startRulerMode() {
        snapGen++;
        measure.setMode(MeasureView.MODE_RULER);
        measure.setElements(null, null);
        measure.ensureBox();
        card.setVisibility(View.VISIBLE);
        card.setButtons(
                new InfoCard.Btn("Centrar", new Runnable() {
                    @Override
                    public void run() {
                        measure.centerBox();
                        renderRuler(measure.box(), true);
                    }
                }, false),
                new InfoCard.Btn("Copiar", new Runnable() {
                    @Override
                    public void run() {
                        copySummary();
                    }
                }, false));
        renderRuler(measure.box(), true);
        showHint("Arrastra las esquinas o los bordes. Dibuja una caja nueva en cualquier parte.");
    }

    private void renderRuler(RectF box, boolean finished) {
        if (activeTool != TOOL_RULER) return;
        card.setVisibility(View.VISIBLE);
        card.bindRuler(box);
        if (finished) maybeFlipFor(box.top, box.bottom);
    }
}
