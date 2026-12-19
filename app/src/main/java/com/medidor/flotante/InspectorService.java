package com.medidor.flotante;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Lee el árbol de elementos de la pantalla (solo tamaño y posición). No usa Internet
 * ni guarda nada: la app ni siquiera tiene permiso de red.
 */
public class InspectorService extends AccessibilityService {
    static volatile InspectorService instance;

    private static final int MAX_NODES = 4000;
    private static final int MAX_DEPTH = 90;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // No necesitamos reaccionar a eventos: la lectura se hace al tocar.
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(Intent intent) {
        instance = null;
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    /** Todos los elementos visibles, en orden de dibujo (lo último queda encima). */
    List<Picked> snapshot() {
        ArrayList<Picked> out = new ArrayList<>(512);
        List<AccessibilityWindowInfo> wins = null;
        try {
            wins = getWindows();
        } catch (RuntimeException ignored) {
            // sigue con la ventana activa
        }
        if (wins != null && !wins.isEmpty()) {
            ArrayList<AccessibilityWindowInfo> sorted = new ArrayList<>(wins);
            Collections.sort(sorted, new Comparator<AccessibilityWindowInfo>() {
                @Override
                public int compare(AccessibilityWindowInfo a, AccessibilityWindowInfo b) {
                    return Integer.compare(a.getLayer(), b.getLayer());
                }
            });
            for (AccessibilityWindowInfo w : sorted) {
                AccessibilityNodeInfo root = w.getRoot();
                if (root == null) continue;
                CharSequence pk = root.getPackageName();
                boolean mine = pk != null && pk.toString().equals(getPackageName());
                // Ignora nuestras propias burbujas y tarjetas, pero no la pantalla de la app.
                if (mine && w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                walk(root, -1, 0, out);
            }
        }
        if (out.isEmpty()) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null) walk(root, -1, 0, out);
        }
        return out;
    }

    private void walk(AccessibilityNodeInfo n, int parent, int depth, ArrayList<Picked> out) {
        if (n == null || out.size() >= MAX_NODES || depth > MAX_DEPTH) return;
        int me = parent;
        if (n.isVisibleToUser()) {
            Rect r = new Rect();
            n.getBoundsInScreen(r);
            if (r.width() > 0 && r.height() > 0) {
                Picked p = new Picked();
                p.bounds.set(r);
                CharSequence cn = n.getClassName();
                if (cn != null) {
                    String full = cn.toString();
                    int dot = full.lastIndexOf('.');
                    p.cls = dot >= 0 ? full.substring(dot + 1) : full;
                }
                String id = n.getViewIdResourceName();
                if (id != null) {
                    int slash = id.indexOf('/');
                    p.viewId = slash >= 0 ? id.substring(slash + 1) : id;
                }
                CharSequence t = n.getText();
                if (t == null || t.length() == 0) t = n.getContentDescription();
                if (t != null && t.length() > 0) {
                    String s = t.toString().replace('\n', ' ');
                    p.text = s.length() > 60 ? s.substring(0, 60) + "\u2026" : s;
                }
                CharSequence pk = n.getPackageName();
                if (pk != null) p.pkg = pk.toString();
                p.clickable = n.isClickable();
                p.parent = parent;
                p.node = n;
                me = out.size();
                out.add(p);
            }
        }
        int count = n.getChildCount();
        for (int i = 0; i < count; i++) {
            if (out.size() >= MAX_NODES) return;
            AccessibilityNodeInfo c = n.getChild(i);
            if (c != null) walk(c, me, depth + 1, out);
        }
    }

    /**
     * Tamaño de la letra en px, si el sistema lo expone (Android 11 o más reciente).
     * Se pide por reflexión para no depender de la versión.
     */
    float textSizePx(Picked p) {
        if (p == null || p.node == null) return -1f;
        try {
            Class<?> k = AccessibilityNodeInfo.class;
            String key = (String) k.getField("EXTRA_DATA_RENDERING_INFO_KEY").get(null);
            Method refresh = k.getMethod("refreshWithExtraData", String.class, Bundle.class);
            Object ok = refresh.invoke(p.node, key, new Bundle());
            if (!(ok instanceof Boolean) || !((Boolean) ok)) return -1f;
            Object info = k.getMethod("getExtraRenderingInfo").invoke(p.node);
            if (info == null) return -1f;
            Object px = info.getClass().getMethod("getTextSizeInPx").invoke(info);
            if (px instanceof Float && ((Float) px) > 0f) return (Float) px;
        } catch (Throwable ignored) {
            // Sin dato de tamaño: la tarjeta simplemente no lo muestra.
        }
        return -1f;
    }
}
