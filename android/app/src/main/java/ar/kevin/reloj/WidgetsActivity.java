package ar.kevin.reloj;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Pantalla nativa que muestra widgets de otras apps (Google Home, Xiaomi Home, etc.),
 * igual que la pantalla de inicio de Android. Una lista de widgets por sección
 * ("luces", "limpieza"...). Toque largo sobre un widget = quitarlo.
 */
public class WidgetsActivity extends Activity {

    static final String EXTRA_SECCION = "seccion";
    static final String EXTRA_TITULO = "titulo";
    static final String EXTRA_REPOSO_SEG = "reposoSeg";

    /** Lo lee MainActivity al volver: si es true, muestra el reloj grande. */
    static boolean volverAlReloj = false;

    private static final int HOST_ID = 1024;
    private static final int REQ_BIND = 1;
    private static final int REQ_CONFIG = 2;

    /** Apps que se muestran primero al agregar un widget. */
    private static final String[] APPS_PREFERIDAS = {
            "com.google.android.apps.chromecast.app", // Google Home
            "com.xiaomi.smarthome",                   // Xiaomi Home
            "com.tuya.smartlife",                     // Smart Life
            "com.xm.csee"                             // iCSee
    };

    private AppWidgetManager manager;
    private AppWidgetHost host;
    private SharedPreferences prefs;
    private String seccion;
    private int reposoSeg;
    private LinearLayout lista;
    private TextView vacio;
    private int pendienteId = -1;
    private AppWidgetProviderInfo pendienteInfo;
    private long ultimoToque = System.currentTimeMillis();
    private final Handler handler = new Handler();

    private final Runnable chequeo = new Runnable() {
        @Override
        public void run() {
            if (reposoSeg > 0 && System.currentTimeMillis() - ultimoToque > reposoSeg * 1000L) {
                volverAlReloj = true;
                finish();
                return;
            }
            handler.postDelayed(this, 2000);
        }
    };

    // ---------- ciclo de vida ----------

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        seccion = getIntent().getStringExtra(EXTRA_SECCION);
        if (seccion == null) seccion = "luces";
        String titulo = getIntent().getStringExtra(EXTRA_TITULO);
        if (titulo == null) titulo = "Luces";
        reposoSeg = getIntent().getIntExtra(EXTRA_REPOSO_SEG, 60);

        manager = AppWidgetManager.getInstance(this);
        host = WidgetsHost.get(this);
        prefs = getSharedPreferences("widgets", MODE_PRIVATE);

        setContentView(armarPantalla(titulo));
        mostrarWidgets();
    }

    @Override
    protected void onStart() {
        super.onStart();
        WidgetsHost.empezar(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        WidgetsHost.terminar(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ultimoToque = System.currentTimeMillis();
        ocultarBarras();
        handler.removeCallbacks(chequeo);
        handler.postDelayed(chequeo, 2000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(chequeo);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        ultimoToque = System.currentTimeMillis();
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) ocultarBarras();
    }

    // ---------- interfaz ----------

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable fondo(int color, float radioDp, int borde) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radioDp));
        if (borde != 0) g.setStroke(dp(1.5f), borde);
        return g;
    }

    private Button boton(String texto, boolean fuerte) {
        Button b = new Button(this);
        b.setText(texto);
        b.setAllCaps(false);
        b.setTextSize(20);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(fuerte ? Color.WHITE : Color.parseColor("#e6e6e6"));
        b.setBackground(fondo(fuerte ? Color.parseColor("#d62828") : Color.TRANSPARENT, 28,
                fuerte ? 0 : Color.parseColor("#333333")));
        b.setPadding(dp(24), 0, dp(24), 0);
        b.setMinHeight(dp(56));
        b.setMinimumHeight(dp(56));
        return b;
    }

    private View armarPantalla(String titulo) {
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackgroundColor(Color.parseColor("#111111"));
        raiz.setPadding(dp(24), dp(20), dp(24), dp(20));

        // Cabecera: Volver · Título · + Agregar
        LinearLayout cab = new LinearLayout(this);
        cab.setGravity(Gravity.CENTER_VERTICAL);
        Button volver = boton("‹  Volver", false);
        volver.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        TextView t = new TextView(this);
        t.setText(titulo);
        t.setTextColor(Color.WHITE);
        t.setTextSize(32);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(20), 0, 0, 0);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        Button agregar = boton("+  Agregar widget", true);
        agregar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { elegirWidget(); }
        });
        cab.addView(volver);
        cab.addView(t, tl);
        cab.addView(agregar);
        raiz.addView(cab);

        TextView ayuda = new TextView(this);
        ayuda.setText("Tocá un widget para usarlo · \"Quitar\" lo saca de esta pantalla (no borra nada de la app original)");
        ayuda.setTextColor(Color.parseColor("#8a8a8a"));
        ayuda.setTextSize(15);
        ayuda.setPadding(0, dp(10), 0, dp(14));
        raiz.addView(ayuda);

        ScrollView scroll = new ScrollView(this);
        lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(lista);
        raiz.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        vacio = new TextView(this);
        vacio.setText("Todavía no agregaste widgets.\nTocá \"+ Agregar widget\" y elegí, por ejemplo, el de Google Home.");
        vacio.setTextColor(Color.parseColor("#bdbdbd"));
        vacio.setTextSize(22);
        vacio.setGravity(Gravity.CENTER);
        vacio.setPadding(0, dp(80), 0, 0);
        return raiz;
    }

    private void ocultarBarras() {
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    // ---------- widgets guardados ----------

    private List<Integer> ids() {
        List<Integer> r = new ArrayList<>();
        String s = prefs.getString("ids_" + seccion, "");
        for (String p : s.split(",")) {
            try { if (p.length() > 0) r.add(Integer.parseInt(p)); } catch (NumberFormatException ignored) { }
        }
        return r;
    }

    private void guardarIds(List<Integer> l) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < l.size(); i++) { if (i > 0) sb.append(','); sb.append(l.get(i)); }
        prefs.edit().putString("ids_" + seccion, sb.toString()).apply();
    }

    @SuppressWarnings("deprecation")
    private void mostrarWidgets() {
        lista.removeAllViews();
        List<Integer> l = ids();
        if (l.isEmpty()) { lista.addView(vacio); return; }

        int ancho = getResources().getDisplayMetrics().widthPixels - dp(48);
        float densidad = getResources().getDisplayMetrics().density;
        List<Integer> validos = new ArrayList<>();

        for (final int id : l) {
            AppWidgetProviderInfo info = manager.getAppWidgetInfo(id);
            if (info == null) continue; // la app se desinstaló
            validos.add(id);

            int alto = Math.max(info.minHeight, dp(170));
            if (Build.VERSION.SDK_INT >= 31 && info.targetCellHeight > 0) {
                alto = Math.max(alto, dp(info.targetCellHeight * 110));
            }

            LinearLayout tarjeta = new LinearLayout(this);
            tarjeta.setOrientation(LinearLayout.VERTICAL);
            tarjeta.setBackground(fondo(Color.parseColor("#1c1c1c"), 22, 0));
            tarjeta.setPadding(dp(12), dp(6), dp(12), dp(12));

            // Barra de la tarjeta: nombre del widget + botón para quitarlo
            LinearLayout barra = new LinearLayout(this);
            barra.setGravity(Gravity.CENTER_VERTICAL);
            TextView nombre = new TextView(this);
            nombre.setText(nombreApp(info, getPackageManager()) + " · " + info.loadLabel(getPackageManager()));
            nombre.setTextColor(Color.parseColor("#8a8a8a"));
            nombre.setTextSize(14);
            Button quitar = new Button(this);
            quitar.setText("✕  Quitar");
            quitar.setAllCaps(false);
            quitar.setTextSize(15);
            quitar.setTextColor(Color.parseColor("#bdbdbd"));
            quitar.setBackground(fondo(Color.TRANSPARENT, 20, Color.parseColor("#3a3a3a")));
            quitar.setPadding(dp(16), 0, dp(16), 0);
            quitar.setMinHeight(dp(40));
            quitar.setMinimumHeight(dp(40));
            quitar.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { preguntarQuitar(id); }
            });
            barra.addView(nombre, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            barra.addView(quitar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));
            tarjeta.addView(barra);

            AppWidgetHostView vista = host.createView(getApplicationContext(), id, info);
            vista.setAppWidget(id, info);
            int wDp = (int) ((ancho - dp(24)) / densidad), hDp = (int) (alto / densidad);
            try { vista.updateAppWidgetSize(new Bundle(), wDp, hDp, wDp, hDp); } catch (Exception ignored) { }
            LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, alto);
            vl.topMargin = dp(6);
            tarjeta.addView(vista, vl);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(14);
            lista.addView(tarjeta, lp);
        }
        if (validos.size() != l.size()) guardarIds(validos);
        if (validos.isEmpty()) lista.addView(vacio);
    }

    private void preguntarQuitar(final int id) {
        AppWidgetProviderInfo info = manager.getAppWidgetInfo(id);
        String nombre = info != null ? info.loadLabel(getPackageManager()) : "este widget";
        new AlertDialog.Builder(this)
                .setTitle("Quitar widget")
                .setMessage("¿Quitar \"" + nombre + "\" de esta pantalla? (No borra nada de la app original.)")
                .setPositiveButton("Quitar", (d, w) -> {
                    List<Integer> l = ids();
                    l.remove(Integer.valueOf(id));
                    guardarIds(l);
                    host.deleteAppWidgetId(id);
                    mostrarWidgets();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ---------- agregar un widget ----------

    private void elegirWidget() {
        final PackageManager pm = getPackageManager();
        final List<AppWidgetProviderInfo> todos = new ArrayList<>(manager.getInstalledProviders());
        Collections.sort(todos, new Comparator<AppWidgetProviderInfo>() {
            int prioridad(AppWidgetProviderInfo i) {
                String p = i.provider.getPackageName();
                for (int k = 0; k < APPS_PREFERIDAS.length; k++) if (APPS_PREFERIDAS[k].equals(p)) return k;
                return APPS_PREFERIDAS.length;
            }
            @Override public int compare(AppWidgetProviderInfo a, AppWidgetProviderInfo b) {
                int c = prioridad(a) - prioridad(b);
                if (c != 0) return c;
                return nombreApp(a, pm).compareToIgnoreCase(nombreApp(b, pm));
            }
        });
        String[] nombres = new String[todos.size()];
        for (int i = 0; i < todos.size(); i++) {
            nombres[i] = nombreApp(todos.get(i), pm) + " · " + todos.get(i).loadLabel(pm);
        }
        new AlertDialog.Builder(this)
                .setTitle("Elegí un widget")
                .setItems(nombres, (d, which) -> agregar(todos.get(which)))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private static String nombreApp(AppWidgetProviderInfo i, PackageManager pm) {
        try {
            return pm.getApplicationLabel(pm.getApplicationInfo(i.provider.getPackageName(), 0)).toString();
        } catch (Exception e) {
            return i.provider.getPackageName();
        }
    }

    private void agregar(AppWidgetProviderInfo info) {
        pendienteId = host.allocateAppWidgetId();
        pendienteInfo = info;
        if (manager.bindAppWidgetIdIfAllowed(pendienteId, info.provider)) {
            configurarOAgregar();
        } else {
            // Android pide permiso una vez ("Permitir siempre").
            Intent i = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendienteId);
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider);
            startActivityForResult(i, REQ_BIND);
        }
    }

    private void configurarOAgregar() {
        AppWidgetProviderInfo info = manager.getAppWidgetInfo(pendienteId);
        ComponentName conf = info != null ? info.configure : null;
        if (conf != null) {
            try {
                if (Build.VERSION.SDK_INT >= 21) {
                    host.startAppWidgetConfigureActivityForResult(this, pendienteId, 0, REQ_CONFIG, null);
                } else {
                    Intent i = new Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE);
                    i.setComponent(conf);
                    i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendienteId);
                    startActivityForResult(i, REQ_CONFIG);
                }
                return;
            } catch (Exception e) {
                // Si la configuración no se puede abrir, lo agregamos igual.
            }
        }
        confirmarAgregado();
    }

    private void confirmarAgregado() {
        List<Integer> l = ids();
        l.add(pendienteId);
        guardarIds(l);
        pendienteId = -1;
        mostrarWidgets();
    }

    private void cancelarPendiente() {
        if (pendienteId != -1) host.deleteAppWidgetId(pendienteId);
        pendienteId = -1;
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        ultimoToque = System.currentTimeMillis();
        if (pendienteId == -1) return;
        if (req == REQ_BIND) {
            if (res == RESULT_OK) configurarOAgregar(); else cancelarPendiente();
        } else if (req == REQ_CONFIG) {
            if (res == RESULT_OK) confirmarAgregado(); else cancelarPendiente();
        }
    }

    static Intent abrir(Context ctx, String seccion, String titulo, int reposoSeg) {
        Intent i = new Intent(ctx, WidgetsActivity.class);
        i.putExtra(EXTRA_SECCION, seccion);
        i.putExtra(EXTRA_TITULO, titulo);
        i.putExtra(EXTRA_REPOSO_SEG, reposoSeg);
        return i;
    }
}
