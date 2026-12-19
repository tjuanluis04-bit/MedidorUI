package com.medidor.flotante;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;

/** Un elemento de otra app detectado por el servicio de accesibilidad. */
final class Picked {
    final Rect bounds = new Rect();
    String cls = "";
    String viewId = "";
    String text = "";
    String pkg = "";
    int parent = -1;
    boolean clickable;
    float textSizePx = -1f;
    boolean sizeTried;
    AccessibilityNodeInfo node;

    /** Nombre en español pensado para quien hace apps. */
    String label() {
        String c = cls;
        if (c.contains("EditText") || c.contains("AutoCompleteTextView")) return "Campo de texto";
        if (c.contains("RadioButton")) return "Opción";
        if (c.contains("CheckBox") || c.contains("CheckedTextView")) return "Casilla";
        if (c.contains("Switch") || c.contains("ToggleButton")) return "Interruptor";
        if (c.contains("FloatingActionButton")) return "Botón flotante";
        if (c.contains("ImageButton")) return "Botón de imagen";
        if (c.contains("Button")) return "Botón";
        if (c.contains("ImageView")) return "Imagen";
        if (c.contains("TextView")) return "Texto";
        if (c.contains("RecyclerView") || c.contains("ListView") || c.contains("GridView")) return "Lista";
        if (c.contains("ScrollView") || c.contains("ViewPager")) return "Desplazable";
        if (c.contains("WebView")) return "Web";
        if (c.contains("SeekBar") || c.contains("Slider")) return "Control deslizante";
        if (c.contains("ProgressBar")) return "Progreso";
        if (c.contains("Toolbar") || c.contains("ActionBar")) return "Barra superior";
        if (c.contains("TabLayout") || c.contains("TabWidget")) return "Pestañas";
        if (c.contains("Layout") || c.contains("ViewGroup")) return "Contenedor";
        if (c.equals("View")) return "Vista";
        return c.isEmpty() ? "Elemento" : c;
    }

    /** Identificador del elemento si existe; si no, su clase. */
    String sub() {
        if (!viewId.isEmpty()) return viewId + " \u00b7 " + cls;
        return cls.isEmpty() ? pkg : cls;
    }

    /** Último elemento (el que está encima) que contiene el punto. */
    static int indexAt(List<Picked> list, int x, int y) {
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).bounds.contains(x, y)) return i;
        }
        return -1;
    }

    /** Ancestro más cercano con tamaño distinto al del elemento. */
    static int distinctParent(List<Picked> list, int idx) {
        if (idx < 0 || idx >= list.size()) return -1;
        Rect me = list.get(idx).bounds;
        int p = list.get(idx).parent;
        int guard = 0;
        while (p >= 0 && p < list.size() && guard++ < 200) {
            if (!list.get(p).bounds.equals(me)) return p;
            p = list.get(p).parent;
        }
        return -1;
    }

    /** Descendiente con tamaño distinto que contiene el punto. */
    static int childAt(List<Picked> list, int idx, int x, int y) {
        if (idx < 0 || idx >= list.size()) return -1;
        Rect me = list.get(idx).bounds;
        int cur = idx;
        for (int guard = 0; guard < 60; guard++) {
            int next = -1;
            for (int i = list.size() - 1; i > cur; i--) {
                Picked c = list.get(i);
                if (c.parent == cur && c.bounds.contains(x, y)) {
                    next = i;
                    break;
                }
            }
            if (next < 0) return -1;
            if (!list.get(next).bounds.equals(me)) return next;
            cur = next;
        }
        return -1;
    }
}
