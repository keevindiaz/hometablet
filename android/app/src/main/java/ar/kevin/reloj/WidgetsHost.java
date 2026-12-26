package ar.kevin.reloj;

import android.appwidget.AppWidgetHost;
import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * Un solo AppWidgetHost para toda la app (lo comparten el panel y la pantalla de widgets),
 * y la lista de widgets guardados por sección ("luces", "limpieza"...).
 */
final class WidgetsHost {

    static final int HOST_ID = 1024;
    private static AppWidgetHost host;
    private static int usos = 0;

    private WidgetsHost() {}

    static AppWidgetHost get(Context c) {
        if (host == null) host = new AppWidgetHost(c.getApplicationContext(), HOST_ID);
        return host;
    }

    /** Llamar en onStart: empieza a recibir actualizaciones de los widgets. */
    static void empezar(Context c) {
        if (usos++ == 0) {
            try { get(c).startListening(); } catch (Exception ignored) { }
        }
    }

    /** Llamar en onStop. Deja de escuchar recién cuando ninguna pantalla los usa. */
    static void terminar(Context c) {
        if (--usos <= 0) {
            usos = 0;
            try { get(c).stopListening(); } catch (Exception ignored) { }
        }
    }

    static List<Integer> ids(Context c, String seccion) {
        SharedPreferences p = c.getSharedPreferences("widgets", Context.MODE_PRIVATE);
        List<Integer> r = new ArrayList<>();
        for (String s : p.getString("ids_" + seccion, "").split(",")) {
            try { if (s.length() > 0) r.add(Integer.parseInt(s)); } catch (NumberFormatException ignored) { }
        }
        return r;
    }
}
