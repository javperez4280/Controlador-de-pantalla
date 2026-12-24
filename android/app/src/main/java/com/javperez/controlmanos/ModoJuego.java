package com.javperez.controlmanos;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/** Modo juego: mira la pantalla, encuentra los botones y los maneja con las dos manos. Todo corre en el hilo principal. */
final class ModoJuego implements MotorJuego.Salida {
    static final int NADA = 0, PREPARANDO = 1, JUGANDO = 2, PAUSADO = 3;
    private final ControlService s;
    private final WindowManager ventanas;
    private final Handler hilo = new Handler(Looper.getMainLooper());
    private final float dp;
    final MotorJuego motor = new MotorJuego(this);
    private int estado = NADA;
    private Perfil perfil;
    private String clave = "", paquete = "";
    private View panel;
    private Ayudas ayudas;
    private boolean verAyudas = true;

    ModoJuego(ControlService s, WindowManager v) { this.s = s; ventanas = v; dp = s.getResources().getDisplayMetrics().density; }
    int estado() { return estado; }
    private int dp(float v) { return Math.round(v * dp); }
    private SharedPreferences guardados() { return s.getSharedPreferences("juegos", 0); }

    /* ================= Menú de la pelotita ================= */
    void menu() {
        if (panel != null) { cerrar(); return; }
        LinearLayout c = caja(estado == NADA ? "Control con manos" : perfil != null ? perfil.nombre : "Modo juego");
        if (estado == NADA) {
            boton(c, "Modo juego", true, v -> empezar(false));
            texto(c, "Abrí primero el juego, hasta que se vean sus botones, y después tocá acá.", 14, Vistas.GRIS);
        } else {
            if (perfil != null) {
                boton(c, estado == JUGANDO ? "Seguir jugando" : "Jugar", true, v -> jugar());
                boton(c, "Ver los controles", false, v -> controles());
                boton(c, "Cambiar los controles", false, v -> editor(null));
                boton(c, verAyudas ? "Ocultar las ayudas en pantalla" : "Mostrar las ayudas en pantalla", false, v -> { verAyudas = !verAyudas; jugar(); });
                LinearLayout f = fila(c);
                medio(f, "Mirar más lento", v -> sensibilidad(-10)); medio(f, "Mirar más rápido", v -> sensibilidad(10));
            }
            boton(c, "Analizar la pantalla de nuevo", false, v -> empezar(true));
            boton(c, "Salir del modo juego", false, v -> salir());
        }
        boton(c, "Abrir la app", false, v -> { cerrar(); if (estado == JUGANDO) cambiar();
            s.startActivity(new Intent(s, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); });
        boton(c, "Cerrar", false, v -> { cerrar(); if (estado == JUGANDO) motor.pausar(false); });
        soltarTodo(); abrir(c);
    }
    private void sensibilidad(int d) {
        SharedPreferences a = s.getSharedPreferences("ajustes", 0);
        int v = Math.max(0, Math.min(100, a.getInt("mirar", 50) + d)); a.edit().putInt("mirar", v).apply();
        Toast.makeText(s, "Velocidad para mirar: " + v, Toast.LENGTH_SHORT).show();
    }

    /* ================= Analizar ================= */
    static String fingir;
    private String titulo;
    void empezar(boolean deNuevo) {
        cerrar(); soltarTodo(); sacarAyudas();
        if (CamaraService.actual != null) CamaraService.actual.motor.finCalibrar(false);
        hilo.postDelayed(() -> {
            AccessibilityNodeInfo raiz = s.getRootInActiveWindow();
            String p = raiz != null && raiz.getPackageName() != null ? raiz.getPackageName().toString() : s.ultimaApp;
            if ("android".equals(p) || "com.android.systemui".equals(p)) { p = s.ultimaApp; raiz = null; }   // era un aviso de Android
            boolean prueba = (s.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
            if (p == null || p.equals(s.getPackageName()) && !prueba || esInicio(p) || p.equals("com.android.systemui")) {
                Toast.makeText(s, "Abrí primero el juego y después activá el modo juego", Toast.LENGTH_LONG).show();
                Log.i("ControlManos", "no hay juego: " + p); salir(); return;
            }
            titulo = null;
            List<Perfil.Control> con = new ArrayList<>(); Point t = s.tamano();
            try { nodos(raiz, con, t, new int[]{0}, 0); } catch (RuntimeException e) { Log.w("ControlManos", "nodos", e); }
            if (prueba && fingir != null) p = fingir;      // solo en las pruebas
            paquete = p;
            String nombre = titulo != null ? titulo : etiqueta(p);
            clave = p + (titulo != null ? "/" + titulo : "") + (t.x > t.y ? "|h" : "|v");
            estado = PREPARANDO;
            if (CamaraService.actual != null) CamaraService.actual.manos(2);
            Perfil g = deNuevo ? null : Perfil.leer(guardados().getString(clave, ""));
            if (g != null) { perfil = g; controles(); return; }
            mirar(nombre, con, p);
        }, 350);
    }
    private String etiqueta(String p) {
        try { return s.getPackageManager().getApplicationLabel(s.getPackageManager().getApplicationInfo(p, 0)).toString(); }
        catch (Exception e) { return "Juego"; }
    }
    private boolean esInicio(String p) {
        for (var r : s.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) if (r.activityInfo.packageName.equals(p)) return true;
        return false;
    }
    /** Botones que el propio juego informa con nombre (pasa en los juegos web). */
    private void nodos(AccessibilityNodeInfo n, List<Perfil.Control> sal, Point t, int[] cuenta, int hondo) {
        if (n == null || cuenta[0]++ > 500 || hondo > 40) return;
        if ("android.webkit.WebView".contentEquals(n.getClassName() == null ? "" : n.getClassName())) {
            sal.clear();                                     // lo de afuera es el navegador, no el juego
            if (n.getText() != null && n.getText().length() > 0) titulo = n.getText().toString().replace('\n', ' ').trim();
        }
        CharSequence x = n.getText() != null && n.getText().length() > 0 ? n.getText() : n.getContentDescription();
        if (n.isClickable() && n.isVisibleToUser() && x != null && x.length() > 0) {
            Rect r = new Rect(); n.getBoundsInScreen(r);
            float corto = Math.min(t.x, t.y), radio = Math.min(r.width(), r.height()) / 2f / corto;
            if (radio > .02f && radio < .15f && r.width() < r.height() * 5)
                sal.add(new Perfil.Control(Perfil.BOTON, x.length() > 18 ? x.subSequence(0, 18).toString() : x.toString(), r.exactCenterX() / t.x, r.exactCenterY() / t.y, radio));
        }
        for (int i = 0; i < n.getChildCount(); i++) nodos(n.getChild(i), sal, t, cuenta, hondo + 1);
    }

    private interface Foto { void lista(Bitmap b); }
    private void mirar(String nombre, List<Perfil.Control> con, String paq) {
        s.verBola(false);
        hilo.postDelayed(() -> foto(a -> hilo.postDelayed(() -> foto(b -> {
            s.verBola(true);
            Toast.makeText(s, "Buscando los controles…", Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                Perfil p; String aviso = null; Point t = s.tamano();
                try {
                    if (a == null) throw new IllegalStateException("sin captura");
                    float k = 800f / Math.max(a.getWidth(), a.getHeight()); int w = Math.round(a.getWidth() * k), h = Math.round(a.getHeight() * k);
                    List<Analizador.Circulo> cs = Analizador.circulos(puntos(a, w, h), b == null ? null : puntos(b, w, h), w, h);
                    Perfil k2 = Catalogo.perfil(paq, cs, w, h);
                    p = k2 != null ? k2 : Analizador.perfil(nombre, cs, con, w, h);
                    Log.i("ControlManos", "analisis circulos=" + cs.size() + " nombres=" + con.size() + " controles=" + p.controles.size() + " tipo=" + p.tipo);
                    recortes(p, a);
                } catch (Throwable e) {
                    Log.w("ControlManos", "analizar", e);
                    Perfil k2 = Catalogo.perfil(paq, new ArrayList<>(), t.x, t.y);
                    p = k2 != null ? k2 : Analizador.perfil(nombre, new ArrayList<>(), con, t.x, t.y);
                    aviso = k2 != null ? null : "No pude mirar la pantalla. Agregá los botones a mano.";
                }
                int n = 0; for (Perfil.Control c : p.controles) if (c.clase == Perfil.BOTON) n++;
                if (aviso == null) aviso = n == 0 ? "No encontré botones. Agregalos a mano." : "Encontré " + n + (n == 1 ? " botón" : " botones") + ". Arrastrá los que estén corridos.";
                final Perfil q = p; final String z = aviso;
                if (q.conocido) {                   // juego conocido: directo a la lista, sin calibrar nada
                    int v = 0; for (Perfil.Control c : q.controles) if (c.visto) v++;
                    Log.i("ControlManos", "catalogo " + q.nombre + " controles=" + q.controles.size() + " acomodados=" + v);
                    hilo.post(() -> { if (estado != PREPARANDO) return; perfil = q; guardar(); controles("Reconocí " + q.nombre + " y puse todos sus controles. Si alguno queda corrido, tocá Cambiar."); });
                } else hilo.post(() -> { if (estado != PREPARANDO) return; perfil = q; editor(z); });
            }).start();
        }), 1200)), 450);
    }
    private void foto(Foto f) {
        if (Build.VERSION.SDK_INT < 30) { f.lista(null); return; }
        try {
            s.takeScreenshot(Display.DEFAULT_DISPLAY, s.getMainExecutor(), new AccessibilityService.TakeScreenshotCallback() {
                @Override public void onSuccess(AccessibilityService.ScreenshotResult r) {
                    Bitmap b = null;
                    try (android.hardware.HardwareBuffer h = r.getHardwareBuffer()) {
                        Bitmap d = Bitmap.wrapHardwareBuffer(h, r.getColorSpace()); if (d != null) b = d.copy(Bitmap.Config.ARGB_8888, false);
                    } catch (RuntimeException e) { Log.w("ControlManos", "captura", e); }
                    f.lista(b);
                }
                @Override public void onFailure(int e) { Log.w("ControlManos", "captura fallo " + e); f.lista(null); }
            });
        } catch (RuntimeException e) { Log.w("ControlManos", "captura", e); f.lista(null); }
    }
    private static int[] puntos(Bitmap b, int w, int h) {
        Bitmap c = Bitmap.createScaledBitmap(b, w, h, true); int[] p = new int[w * h]; c.getPixels(p, 0, w, 0, 0, w, h); return p;
    }
    private File archivo(int n) { return new File(s.getFilesDir(), "boton" + n + ".png"); }
    /** Guarda el dibujo de cada botón, para mostrarlo en el menú. */
    private void recortes(Perfil p, Bitmap a) {
        SharedPreferences g = guardados(); int n = g.getInt("fotos", 0); float corto = Math.min(a.getWidth(), a.getHeight());
        for (Perfil.Control c : p.controles) {
            if (c.clase == Perfil.MIRAR) continue;
            int r = Math.round(c.r * corto * 1.1f), x = Math.round(c.x * a.getWidth()) - r, y = Math.round(c.y * a.getHeight()) - r;
            x = Math.max(0, Math.min(a.getWidth() - 2 * r, x)); y = Math.max(0, Math.min(a.getHeight() - 2 * r, y));
            if (r < 4) continue;
            Bitmap m = Bitmap.createScaledBitmap(Bitmap.createBitmap(a, x, y, 2 * r, 2 * r), 112, 112, true);
            try (FileOutputStream o = new FileOutputStream(archivo(n))) { m.compress(Bitmap.CompressFormat.PNG, 100, o); c.foto = n++; } catch (Exception e) { Log.w("ControlManos", "recorte", e); }
        }
        g.edit().putInt("fotos", n).apply();
    }
    private void guardar() { if (perfil != null) guardados().edit().putString(clave, perfil.texto()).apply(); }

    /* ================= Lista de controles ================= */
    void controles() { controles(null); }
    void controles(String aviso) {
        if (perfil == null) return;
        LinearLayout c = caja("Controles de " + perfil.nombre);
        if (aviso != null) texto(c, aviso, 15, 0xFFEEF6EE);
        LinearLayout f = fila(c);
        medio(f, "Jugar", v -> jugar()).setTextColor(Vistas.AMARILLO); medio(f, "Cambiar", v -> editor(null)); medio(f, "Salir", v -> salir());
        if (perfil.tipo == Perfil.BOTONES) { }
        else if (perfil.tipo == Perfil.DESLIZAR) control(c, null, "Deslizar", "Mové la mano rápido hacia arriba, abajo o los costados, y volvé al centro");
        else {
            control(c, perfil.de(Perfil.PALANCA), "Caminar", "Mano izquierda: llevala hacia donde querés ir");
            if (perfil.tipo == Perfil.TRES_D) control(c, null, "Mirar", "Mano derecha: llevala hacia donde querés mirar. Si la dejás lejos, sigue girando");
        }
        for (int g : Perfil.ORDEN) for (Perfil.Control b : perfil.controles) if (b.clase == Perfil.BOTON && b.gesto == g) control(c, b, b.nombre, Perfil.GESTOS[g] + (b.ayuda.isEmpty() ? b.tarea() ? ". Después pasa al puntero para hacer la tarea" : "" : ". " + b.ayuda));
        control(c, null, "Reacomodar una mano", "Cerrá el puño, movela y abrila");
        control(c, null, "Usar el puntero o volver a jugar", "Cerrá los dos puños un segundo");
        texto(c, "Para ver esto de nuevo, mantené apretada la pelotita.", 14, Vistas.GRIS);
        abrir(c);
    }
    private void control(LinearLayout c, Perfil.Control b, String n, String g) {
        LinearLayout f = fila(c); f.setGravity(Gravity.CENTER_VERTICAL);
        ImageView i = new ImageView(s); i.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap m = b == null || b.foto < 0 ? null : BitmapFactory.decodeFile(archivo(b.foto).getPath());
        if (m != null) { i.setImageBitmap(m); redondo(i, 0xFF000000, 12); i.setClipToOutline(true); }
        f.addView(i, new LinearLayout.LayoutParams(dp(46), dp(46)));
        LinearLayout t = new LinearLayout(s); t.setOrientation(LinearLayout.VERTICAL); t.setPadding(dp(14), 0, 0, 0);
        TextView a = new TextView(s); a.setText(n); a.setTextSize(17); a.setTextColor(0xFFEEF6EE); a.setTypeface(Typeface.DEFAULT_BOLD); t.addView(a);
        TextView d = new TextView(s); d.setText(g); d.setTextSize(15); d.setTextColor(Vistas.GRIS); t.addView(d);
        f.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
    }

    /* ================= Editor ================= */
    private Perfil.Control elegido;
    private TextView cartel;
    private Button bTipo;
    private Mapa mapa;
    void editor(String aviso) {
        if (perfil == null) return;
        if (estado == JUGANDO) estado = PREPARANDO;
        soltarTodo(); sacarAyudas(); elegido = null;
        FrameLayout m = new FrameLayout(s);
        mapa = new Mapa(); m.addView(mapa, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout b = new LinearLayout(s); b.setOrientation(LinearLayout.VERTICAL); b.setPadding(dp(10), dp(8), dp(10), dp(8)); redondo(b, 0xF20B1916, 16);
        cartel = new TextView(s); cartel.setTextColor(0xFFEEF6EE); cartel.setTextSize(15); cartel.setGravity(Gravity.CENTER); b.addView(cartel);
        LinearLayout f = fila(b);
        bTipo = medio(f, "", v -> { perfil.tipo = (perfil.tipo + 1) % 4; perfil.completar(); pintarEditor(null); });
        medio(f, "Agregar", v -> {
            int g = perfil.gestoLibre(); if (g < 0) { pintarEditor("Ya usaste los diez gestos. Borrá un botón para agregar otro."); return; }
            Perfil.Control n = new Perfil.Control(Perfil.BOTON, "Botón nuevo", .5f, .6f, .06f); n.gesto = g; perfil.controles.add(n); elegido = n;
            pintarEditor("Arrastralo arriba del botón del juego"); });
        medio(f, "Listo", v -> { guardar(); controles(); }).setTextColor(Vistas.AMARILLO);
        LinearLayout h = fila(b);
        medio(h, "Nombre", v -> { if (boton()) elegir("¿Qué hace este botón?", Perfil.NOMBRES, i -> elegido.nombre = Perfil.NOMBRES[i]); });
        medio(h, "Gesto", v -> { if (boton()) elegir("¿Con qué gesto?", Perfil.GESTOS, i -> perfil.asignar(elegido, i)); });
        medio(h, "Borrar", v -> { if (boton()) { perfil.controles.remove(elegido); elegido = null; pintarEditor("Borrado"); } });
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(Math.min(dp(430), s.tamano().x - dp(16)), -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL); l.topMargin = dp(8);
        m.addView(b, l);
        abrirEn(m, s.tamano().x, s.tamano().y);
        pintarEditor(aviso);
    }
    private boolean boton() { if (elegido != null && elegido.clase == Perfil.BOTON) return true; pintarEditor("Primero tocá un botón de la pantalla"); return false; }
    private void pintarEditor(String aviso) {
        bTipo.setText(Perfil.TIPOS[perfil.tipo]);
        cartel.setText(aviso != null ? aviso : elegido == null ? "Arrastrá cada círculo arriba de su botón" : elegido.nombre + (elegido.gesto >= 0 ? " · " + Perfil.GESTOS[elegido.gesto] : ""));
        mapa.invalidate();
    }
    private interface Eleccion { void es(int i); }
    private void elegir(String t, String[] op, Eleccion e) {
        Perfil.Control k = elegido; LinearLayout c = caja(t);
        for (int i = 0; i < op.length; i++) { final int n = i; boton(c, op[i], false, v -> { e.es(n); editor(null); elegido = k; pintarEditor(null); }); }
        abrir(c);
    }
    private boolean seVe(Perfil.Control c) {
        return c.clase == Perfil.BOTON || perfil.palanca() && (c.clase == Perfil.PALANCA || perfil.tipo == Perfil.TRES_D);
    }
    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);
    private void rotulo(Canvas c, String a, float x, float y, int fondo) {
        P.setTextSize(dp(12)); P.setTypeface(Typeface.DEFAULT_BOLD); P.setTextAlign(Paint.Align.CENTER); P.setStyle(Paint.Style.FILL);
        float w = P.measureText(a) / 2 + dp(6); x = Math.max(w, Math.min(c.getWidth() - w, x)); y = Math.max(dp(16), Math.min(c.getHeight() - dp(6), y));
        P.setColor(fondo); c.drawRoundRect(x - w, y - dp(13), x + w, y + dp(5), dp(6), dp(6), P);
        P.setColor(0xFFFFFFFF); c.drawText(a, x, y, P);
    }
    private class Mapa extends View {
        Mapa() { super(s); setBackgroundColor(0x66000000); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), k = Math.min(w, h);
            for (Perfil.Control o : perfil.controles) {
                if (!seVe(o)) continue;
                float r = Math.max(o.r * k, dp(14)), x = o.x * w, y = o.y * h; int col = o == elegido ? Vistas.ROJO : o.clase == Perfil.BOTON ? Vistas.AMARILLO : 0xFF59C9A5;
                P.setStyle(Paint.Style.FILL); P.setColor(col & 0x40FFFFFF); c.drawCircle(x, y, r, P);
                P.setStyle(Paint.Style.STROKE); P.setStrokeWidth(dp(3)); P.setColor(col); c.drawCircle(x, y, r, P);
                rotulo(c, o.nombre, x, y + dp(4), 0xCC000000);
                if (o.gesto >= 0) rotulo(c, Perfil.CORTOS[o.gesto], x, y + dp(24), 0xCC10231F);
            }
        }
        private float ox, oy;
        @Override public boolean onTouchEvent(MotionEvent e) {
            float w = getWidth(), h = getHeight(), k = Math.min(w, h), x = e.getX(), y = e.getY();
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                elegido = null; float mejor = 1e9f;
                for (Perfil.Control o : perfil.controles) { if (!seVe(o)) continue;
                    float d = (float) Math.hypot(o.x * w - x, o.y * h - y); if (d < Math.max(o.r * k, dp(26)) && d < mejor) { mejor = d; elegido = o; } }
                if (elegido != null) { ox = elegido.x * w - x; oy = elegido.y * h - y; }
                pintarEditor(null);
            } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && elegido != null) {
                elegido.x = Math.max(.01f, Math.min(.99f, (x + ox) / w)); elegido.y = Math.max(.01f, Math.min(.99f, (y + oy) / h)); invalidate();
            }
            return true;
        }
    }

    /* ================= Jugar ================= */
    void jugar() {
        if (perfil == null) return;
        guardar(); cerrar(); soltarTodo(); estado = JUGANDO;
        if (dedos.length == 0) { Dedo[] d = new Dedo[12]; for (int i = 0; i < d.length; i++) d[i] = new Dedo(); dedos = d; }
        Point t = s.tamano(); s.correrBola(perfil, t);
        s.sinPuntero(); ponerAyudas(); motor.empezar(perfil.tipo);
        Log.i("ControlManos", "jugando " + clave);
    }
    @Override public void centrando(float a, boolean falta) {
        mensaje(a >= 1 ? null : falta ? (!perfil.palanca() ? "Mostrale la mano a la cámara" : "Mostrale las dos manos a la cámara")
                : "Dejá las manos quietas y cómodas " + Math.round(a * 100) + "%");
        if (a >= 1) s.vibrar(30);
    }
    @Override public void cambiar() {
        s.vibrar(45);
        if (estado == JUGANDO) {
            soltarTodo(); estado = PAUSADO; motor.pausar(true);
            if (CamaraService.actual != null) { CamaraService.actual.motor.reiniciar(); CamaraService.actual.motor.esperar = true; }
            mensaje("Puntero activado. Cerrá los dos puños un segundo para volver a jugar"); final Ayudas a = ayudas;
            hilo.postDelayed(() -> { if (estado == PAUSADO && ayudas == a) mensaje(null); }, 3500);
        } else if (estado == PAUSADO) { s.sinPuntero(); estado = JUGANDO; motor.pausar(false); }
    }
    void otraApp(String p) { if (estado == JUGANDO && !p.equals(paquete)) cambiar(); }
    void giro() { if (estado == NADA) return; soltarTodo(); sacarAyudas(); cerrar(); salir();
        Toast.makeText(s, "Giró la pantalla: volvé a activar el modo juego", Toast.LENGTH_LONG).show(); }
    /** Solo para las pruebas. */
    void nombrar(int i, String n) { int k = 0; for (Perfil.Control c : perfil.controles) if (c.clase == Perfil.BOTON && k++ == i) c.nombre = n; guardar(); }
    void salir() {
        cerrar(); soltarTodo(); sacarAyudas(); estado = NADA; perfil = null; s.verBola(true);
        if (CamaraService.actual != null) { CamaraService.actual.manos(1); CamaraService.actual.motor.reiniciar(); }
    }

    /** Un dedo imaginario: Android recibe todos juntos, por tramos cortos, mientras estén apoyados. */
    private static class Dedo { boolean quiere, pulso, levantar; float x, y, px, py, bx, by; long quieto; GestureDescription.StrokeDescription trazo; }
    private Dedo[] dedos = new Dedo[0];
    private boolean enviando, tarea;
    private long ultimo;                                         // última vez que el motor avisó algo
    private Path barrido;

    @Override public void jugar(float px, float py, float mx, float my, boolean[] b) {
        if (estado != JUGANDO || panel != null) return;
        Point t = s.tamano(); float k = Math.min(t.x, t.y);
        long ya = ultimo = android.os.SystemClock.uptimeMillis();
        Dedo d = dedos[0]; Perfil.Control c = perfil.de(Perfil.PALANCA);
        if (c != null && perfil.palanca()) {
            d.bx = c.x * t.x; d.by = c.y * t.y;
            if (px != 0 || py != 0) { d.quiere = true; d.quieto = ya; } else if (ya - d.quieto > 120) d.quiere = false;
            d.x = d.bx + px * c.r * k; d.y = d.by + py * c.r * k;
        }
        d = dedos[1]; c = perfil.de(Perfil.MIRAR);
        if (c != null && perfil.tipo == Perfil.TRES_D) {
            d.bx = c.x * t.x; d.by = c.y * t.y;
            if (!d.quiere) { d.x = d.bx; d.y = d.by; }
            if (mx != 0 || my != 0) { d.quiere = true; d.quieto = ya; d.x += mx * k; d.y += my * k; } else if (ya - d.quieto > 350) d.quiere = false;
            if (Math.hypot(d.px - d.bx, d.py - d.by) > c.r * k && d.trazo != null) { d.levantar = true; d.x = d.bx + (d.x - d.px); d.y = d.by + (d.y - d.py); }
        }
        int i = 2;
        for (Perfil.Control o : perfil.controles) {
            if (o.clase != Perfil.BOTON || i >= dedos.length) continue;
            d = dedos[i++]; boolean v = o.gesto >= 0 && b[o.gesto];
            if (v && !d.quiere) { d.pulso = true; if (o.tarea()) tarea = true; }
            d.quiere = v; d.x = d.bx = o.x * t.x; d.y = d.by = o.y * t.y;
        }
        if (tarea) {                       // la tarea abre otra pantalla: se hace con el puntero
            tarea = false;
            hilo.postDelayed(() -> { if (estado != JUGANDO) return; cambiar(); Log.i("ControlManos", "tarea: puntero");
                mensaje("Hacé la tarea con el puntero. Cerrá los dos puños para volver a caminar"); }, 300);
        }
        if (ayudas != null) ayudas.estado(px, py, b);
        if (!enviando) tramo();
    }
    @Override public void deslizar(int h) {
        if (estado != JUGANDO || panel != null) return;
        Point t = s.tamano(); float k = Math.min(t.x, t.y) * .17f, x = t.x / 2f, y = t.y * .55f, dx = h == 2 ? -k : h == 3 ? k : 0, dy = h == 0 ? -k : h == 1 ? k : 0;
        barrido = new Path(); barrido.moveTo(x - dx, y - dy); barrido.lineTo(x + dx, y + dy);
        if (!enviando) tramo();
    }
    private void tramo() {
        GestureDescription.Builder g = new GestureDescription.Builder(); int n = 0, max = GestureDescription.getMaxStrokeCount();
        for (Dedo d : dedos) {
            if (d.trazo != null) {                                   // ya está apoyado: hay que continuarlo siempre
                boolean sigue = d.quiere && !d.levantar; d.levantar = false;
                d.trazo = d.trazo.continueStroke(paso(d, .6f), 0, 24, sigue); g.addStroke(d.trazo); n++;
            }
        }
        // Android solo acepta dedos nuevos junto a los apoyados si empiezan un instante después
        int desde = n > 0 ? 8 : 0;
        for (Dedo d : dedos) if (d.trazo == null && (d.quiere || d.pulso) && n < max) {
            d.pulso = false; d.px = d.bx; d.py = d.by; d.levantar = false;
            d.trazo = new GestureDescription.StrokeDescription(paso(d, 0), desde, 24 - desde, true); g.addStroke(d.trazo); n++;
        }
        if (n == 0) {
            if (barrido == null) return;
            g.addStroke(new GestureDescription.StrokeDescription(barrido, 0, 110)); barrido = null;
        }
        enviando = s.dispatchGesture(g.build(), new AccessibilityService.GestureResultCallback() {
            @Override public void onCompleted(GestureDescription x) {
                enviando = false; boolean mas = barrido != null;
                if (android.os.SystemClock.uptimeMillis() - ultimo > 600) for (Dedo d : dedos) d.quiere = false;   // sin noticias de la cámara: suelta
                for (Dedo d : dedos) { if (d.trazo != null && !d.trazo.willContinue()) d.trazo = null; mas |= d.trazo != null || d.quiere || d.pulso; }
                if (mas) tramo();
            }
            @Override public void onCancelled(GestureDescription x) { enviando = false; for (Dedo d : dedos) { d.trazo = null; d.pulso = false; } }
        }, hilo);
        if (!enviando) for (Dedo d : dedos) d.trazo = null;
    }
    // Android cancela los tramos sin largo: con el dedo quieto va y viene un pixel
    private Path paso(Dedo d, float k) {
        Path p = new Path(); p.moveTo(d.px, d.py);
        float nx = Math.max(1, d.px + (d.x - d.px) * k), ny = Math.max(1, d.py + (d.y - d.py) * k);
        if (Math.hypot(nx - d.px, ny - d.py) < 1) d.px += d.px > d.bx ? -1 : 1; else { d.px = nx; d.py = ny; }
        p.lineTo(d.px, d.py); return p;
    }
    void soltarTodo() { for (Dedo d : dedos) { d.quiere = d.pulso = false; } barrido = null; if (!enviando && dedos.length > 0) tramo(); }

    /* ================= Ayudas sobre el juego ================= */
    private void ponerAyudas() {
        sacarAyudas(); ayudas = new Ayudas(); Point t = s.tamano();
        WindowManager.LayoutParams l = s.capa(0, false); l.width = t.x; l.height = t.y; ventanas.addView(ayudas, l);
    }
    private void sacarAyudas() { if (ayudas != null) { ventanas.removeView(ayudas); ayudas = null; } }
    private void mensaje(String m) { if (ayudas != null) ayudas.mensaje(m); }
    private class Ayudas extends View {
        private float px, py; private final boolean[] b = new boolean[10]; private String msj;
        Ayudas() { super(s); }
        void mensaje(String m) { if (m == null ? msj != null : !m.equals(msj)) { msj = m; invalidate(); } }
        void estado(float x, float y, boolean[] n) {
            if (!verAyudas || (Math.abs(x - px) < .04 && Math.abs(y - py) < .04 && java.util.Arrays.equals(n, b))) return;
            px = x; py = y; System.arraycopy(n, 0, b, 0, 10); invalidate();
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), k = Math.min(w, h);
            if (verAyudas && perfil != null) for (Perfil.Control o : perfil.controles) {
                float x = o.x * w, y = o.y * h, r = o.r * k;
                if (o.clase == Perfil.BOTON && o.gesto >= 0) {
                    if (b[o.gesto]) { P.setStyle(Paint.Style.STROKE); P.setStrokeWidth(dp(4)); P.setColor(Vistas.ROJO); c.drawCircle(x, y, r + dp(3), P); }
                    rotulo(c, Perfil.CORTOS[o.gesto], x, y + r + dp(12), b[o.gesto] ? 0xFFC2452A : 0x99000000);
                } else if (o.clase == Perfil.PALANCA && perfil.palanca() && (px != 0 || py != 0)) {
                    P.setStyle(Paint.Style.FILL); P.setColor(0xBBFFC83D); c.drawCircle(x + px * r, y + py * r, dp(9), P);
                }
            }
            if (msj != null) {
                P.setTextSize(dp(18)); P.setTypeface(Typeface.DEFAULT_BOLD); P.setTextAlign(Paint.Align.CENTER); P.setStyle(Paint.Style.FILL);
                List<String> l = new ArrayList<>(); String a = "";
                for (String q : msj.split(" ")) { if (!a.isEmpty() && P.measureText(a + " " + q) > Math.min(w * .84f, dp(440))) { l.add(a); a = q; } else a = a.isEmpty() ? q : a + " " + q; }
                l.add(a); float an = 0; for (String q : l) an = Math.max(an, P.measureText(q));
                float y = h * .3f, al = dp(25) * l.size();
                P.setColor(0xE60B1916); c.drawRoundRect(w / 2 - an / 2 - dp(18), y - dp(14), w / 2 + an / 2 + dp(18), y + al + dp(10), dp(14), dp(14), P);
                P.setColor(0xFFEEF6EE); for (int i = 0; i < l.size(); i++) c.drawText(l.get(i), w / 2, y + dp(14) + dp(25) * i, P);
            }
        }
    }

    /* ================= Piezas de los paneles ================= */
    private void redondo(View v, int color, float r) { android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(r)); v.setBackground(g); }
    private LinearLayout caja(String t) {
        LinearLayout c = new LinearLayout(s); c.setOrientation(LinearLayout.VERTICAL); c.setPadding(dp(18), dp(14), dp(18), dp(18));
        TextView a = texto(c, t, 21, Vistas.AMARILLO); a.setTypeface(Typeface.DEFAULT_BOLD); return c;
    }
    private TextView texto(LinearLayout c, String t, int sp, int color) { TextView a = new TextView(s); a.setText(t); a.setTextSize(sp); a.setTextColor(color); a.setPadding(0, dp(6), 0, dp(4)); c.addView(a); return a; }
    private LinearLayout fila(LinearLayout c) { LinearLayout f = new LinearLayout(s); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = dp(8); c.addView(f, l); return f; }
    private Button crear(String t, boolean fuerte, View.OnClickListener l) {
        Button b = new Button(s); b.setText(t); b.setAllCaps(false); b.setTextSize(16); b.setStateListAnimator(null); b.setMinHeight(dp(50)); b.setPadding(dp(8), dp(4), dp(8), dp(4));
        b.setTextColor(fuerte ? 0xFF2A2000 : 0xFFEEF6EE); redondo(b, fuerte ? Vistas.AMARILLO : 0xFF2C4F47, 14); b.setOnClickListener(l); return b;
    }
    private Button boton(LinearLayout c, String t, boolean fuerte, View.OnClickListener l) { Button b = crear(t, fuerte, l); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(8); c.addView(b, p); return b; }
    private Button medio(LinearLayout f, String t, View.OnClickListener l) {
        Button b = crear(t, false, l); b.setTextSize(15); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1); if (f.getChildCount() > 0) p.leftMargin = dp(8); f.addView(b, p); return b;
    }
    private void abrir(LinearLayout c) {
        ScrollView v = new ScrollView(s); v.addView(c); redondo(v, 0xF80B1916, 18); Point t = s.tamano();
        v.measure(View.MeasureSpec.makeMeasureSpec(Math.min(dp(460), Math.round(t.x * .9f)), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        abrirEn(v, v.getMeasuredWidth(), Math.min(v.getMeasuredHeight(), Math.round(t.y * .86f)));
    }
    private void abrirEn(View v, int w, int h) {
        cerrar(); panel = v; Point t = s.tamano();
        WindowManager.LayoutParams l = s.capa(0, true); l.width = w; l.height = h; l.x = (t.x - w) / 2; l.y = (t.y - h) / 2;
        ventanas.addView(v, l); s.alFrente();
    }
    private void cerrar() { if (panel != null) { ventanas.removeView(panel); panel = null; } }
}
