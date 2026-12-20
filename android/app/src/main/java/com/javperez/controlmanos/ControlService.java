package com.javperez.controlmanos;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/** Dibuja la pelotita y el puntero sobre todas las apps y hace los toques. */
public class ControlService extends AccessibilityService {
    static volatile ControlService actual;

    private final Handler hilo = new Handler(Looper.getMainLooper());
    private WindowManager ventanas;
    private Vistas.Bola bola;
    private Vistas.Puntero puntero;
    private WindowManager.LayoutParams lBola, lPuntero;
    private int tamBola, tamPuntero;
    ModoJuego juego;
    String ultimaApp;                // la app que está adelante

    // Toque en curso
    private GestureDescription.StrokeDescription trazo;
    private float px, py, dx, dy;   // último punto enviado y punto deseado
    private boolean apretado, enviando;

    private final BroadcastReceiver pantalla = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { if (CamaraService.actual != null) CamaraService.actual.pausar(true); }
    };

    @Override protected void onServiceConnected() {
        ventanas = (WindowManager) getSystemService(WINDOW_SERVICE);
        float dp = getResources().getDisplayMetrics().density;
        tamBola = Math.round(76 * dp); tamPuntero = Math.round(40 * dp);
        registerReceiver(pantalla, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        juego = new ModoJuego(this, ventanas);
        actual = this;
        if (CamaraService.actual != null) mostrar();
    }
    @Override public boolean onUnbind(Intent i) { apagar(); return super.onUnbind(i); }
    @Override public void onDestroy() { apagar(); super.onDestroy(); }
    private void apagar() {
        if (actual != this) return;
        actual = null;
        ocultar();
        unregisterReceiver(pantalla);
        if (CamaraService.actual != null) CamaraService.actual.stopSelf();
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || e.getPackageName() == null) return;
        String p = e.getPackageName().toString();
        if (p.equals(getPackageName()) && !String.valueOf(e.getClassName()).endsWith("MainActivity")) return;     // nuestros paneles
        if (p.equals("com.android.systemui") || p.startsWith("com.google.android.gms") || p.equals("com.google.android.play.games") || p.contains("inputmethod")) return;
        ultimaApp = p;
        if (juego != null) juego.otraApp(p);
    }
    @Override public void onInterrupt() {}

    Point tamano() {
        Point p = new Point();
        ((DisplayManager) getSystemService(DISPLAY_SERVICE)).getDisplay(Display.DEFAULT_DISPLAY).getRealSize(p);
        return p;
    }

    WindowManager.LayoutParams capa(int tam, boolean tocable) {
        WindowManager.LayoutParams l = new WindowManager.LayoutParams(tam, tam,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | (tocable ? 0 : WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE), PixelFormat.TRANSLUCENT);
        l.gravity = Gravity.TOP | Gravity.LEFT;
        if (android.os.Build.VERSION.SDK_INT >= 28)
            l.layoutInDisplayCutoutMode = android.os.Build.VERSION.SDK_INT >= 30
                    ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        if (android.os.Build.VERSION.SDK_INT >= 30) l.setFitInsetsTypes(0);
        return l;
    }

    void mostrar() {
        if (bola != null) return;
        Point t = tamano(); acostado = t.x > t.y;
        bola = new Vistas.Bola(this);
        lBola = capa(tamBola, true);
        lBola.x = t.x - tamBola - tamBola / 8; lBola.y = t.y / 4;
        bola.setOnTouchListener(new Arrastre());
        ventanas.addView(bola, lBola);
        puntero = new Vistas.Puntero(this);
        lPuntero = capa(tamPuntero, false);
        puntero.setVisibility(android.view.View.GONE);
        ventanas.addView(puntero, lPuntero);
    }
    private android.widget.TextView cartel;
    private static final String[] PASOS = {"Abrí la mano frente a la cámara y dejala quieta",
            "Juntá el pulgar y el índice, y dejalos juntos", "Abrí la mano y hacé círculos grandes, hasta donde llegues cómodo"};
    private final Runnable sacarCartel = () -> { if (cartel != null) { ventanas.removeView(cartel); cartel = null; } };
    void calibracion(int paso, float avance, boolean bien) {
        if (ventanas == null) return;
        if (paso == 0 && !bien) { hilo.post(sacarCartel); return; }
        hilo.removeCallbacks(sacarCartel);
        if (cartel == null) {
            float dp = getResources().getDisplayMetrics().density;
            cartel = new android.widget.TextView(this);
            cartel.setTextColor(0xFFEEF6EE); cartel.setTextSize(20); cartel.setGravity(Gravity.CENTER);
            int m = Math.round(20 * dp); cartel.setPadding(m, m, m, m);
            android.graphics.drawable.GradientDrawable f = new android.graphics.drawable.GradientDrawable();
            f.setColor(0xF20B1916); f.setCornerRadius(18 * dp); f.setStroke(Math.round(2 * dp), 0xFFFFC83D); cartel.setBackground(f);
            WindowManager.LayoutParams l = capa(Math.round(Math.min(tamano().x * .86f, 420 * dp)), false);
            l.height = WindowManager.LayoutParams.WRAP_CONTENT; l.gravity = Gravity.CENTER;
            ventanas.addView(cartel, l);
        }
        String t = paso == 0 ? "Listo, quedó calibrado para tu mano" : paso + " de 3. " + PASOS[paso - 1] + "\n" + Math.round(avance * 100) + "%";
        if (!t.contentEquals(cartel.getText())) cartel.setText(t);
        if (paso == 0) { vibrar(40); hilo.postDelayed(sacarCartel, 1800); }
    }
    void verBola(boolean v) { if (bola != null) bola.setVisibility(v ? android.view.View.VISIBLE : android.view.View.GONE); if (!v) sinPuntero(); }
    /** La pelotita y el puntero siempre por encima de los paneles. */
    void alFrente() {
        if (bola == null) return;
        ventanas.removeViewImmediate(bola); ventanas.addView(bola, lBola);
        ventanas.removeViewImmediate(puntero); ventanas.addView(puntero, lPuntero);
    }
    /** Que la pelotita no tape un botón del juego. */
    void correrBola(Perfil p, Point t) {
        if (bola == null) return;
        float k = Math.min(t.x, t.y), mejor = libre(p, t, k, lBola.x, lBola.y); int bx = lBola.x, by = lBola.y;
        if (mejor < 0) for (int i = 0; i <= 10; i++) for (int j = 0; j <= 10; j++) {
            int x = (t.x - tamBola) * i / 10, y = (t.y - tamBola) * j / 10;
            float d = Math.min(libre(p, t, k, x, y), k * .12f) - y * .05f;
            if (d > mejor) { mejor = d; bx = x; by = y; }
        }
        lBola.x = bx; lBola.y = by; ventanas.updateViewLayout(bola, lBola);
    }
    private float libre(Perfil p, Point t, float k, int x, int y) {
        float d = 1e9f; for (Perfil.Control c : p.controles) d = Math.min(d, (float) Math.hypot(c.x * t.x - x - tamBola / 2f, c.y * t.y - y - tamBola / 2f) - c.r * k - tamBola / 2f); return d;
    }
    void ocultar() {
        if (juego != null && juego.estado() != ModoJuego.NADA) juego.salir();
        soltar(true); hilo.removeCallbacks(sacarCartel); sacarCartel.run();
        if (bola == null) return;
        ventanas.removeView(bola); ventanas.removeView(puntero);
        bola = null; puntero = null;
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration n) {   // al girar, que no quede afuera
        super.onConfigurationChanged(n);
        if (bola == null) return;
        boolean h = n.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        if (h != acostado) { acostado = h; juego.giro(); }
        Point t = tamano();
        lBola.x = Math.max(0, Math.min(t.x - tamBola, lBola.x)); lBola.y = Math.max(0, Math.min(t.y - tamBola, lBola.y));
        ventanas.updateViewLayout(bola, lBola);
    }

    private boolean acostado;
    private class Arrastre implements android.view.View.OnTouchListener {
        float x0, y0; int bx, by; boolean movio, largo;
        final Runnable abrir = () -> { largo = true; vibrar(30); juego.menu(); };
        @Override public boolean onTouch(android.view.View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    x0 = e.getRawX(); y0 = e.getRawY(); bx = lBola.x; by = lBola.y; movio = largo = false;
                    hilo.postDelayed(abrir, 700); return true;
                case MotionEvent.ACTION_MOVE:
                    if (!movio && Math.hypot(e.getRawX() - x0, e.getRawY() - y0) < tamBola / 5f) return true;
                    movio = true; hilo.removeCallbacks(abrir);
                    if (bola == null) return true;
                    Point t = tamano();
                    lBola.x = Math.max(0, Math.min(t.x - tamBola, bx + Math.round(e.getRawX() - x0)));
                    lBola.y = Math.max(0, Math.min(t.y - tamBola, by + Math.round(e.getRawY() - y0)));
                    ventanas.updateViewLayout(bola, lBola); return true;
                case MotionEvent.ACTION_UP:
                    hilo.removeCallbacks(abrir);
                    if (!movio && !largo && CamaraService.actual != null) CamaraService.actual.pausar(!CamaraService.actual.pausado());
                    return true;
                default: hilo.removeCallbacks(abrir); return true;
            }
        }
    }

    /* ---- Lo que pide el motor (siempre en el hilo principal) ---- */
    void imagen(Bitmap b) { if (bola != null) bola.imagen(b); }
    void estado(int e) { if (bola != null) bola.estado(e); }
    void puntero(float x, float y, boolean tocando, boolean frenado) {
        if (puntero == null) return;
        lPuntero.x = Math.round(x - tamPuntero / 2f); lPuntero.y = Math.round(y - tamPuntero / 2f);
        puntero.estado(tocando, frenado);
        puntero.setVisibility(android.view.View.VISIBLE);
        ventanas.updateViewLayout(puntero, lPuntero);
        dx = x; dy = y;
    }
    void sinPuntero() { if (puntero != null) puntero.setVisibility(android.view.View.GONE); }

    void bajar(float x, float y) {
        dx = x; dy = y; apretado = true;
        if (!enviando) empezar();
    }
    private void empezar() {
        px = dx; py = dy;
        Path p = tramo();
        trazo = new GestureDescription.StrokeDescription(p, 0, 20, true);
        enviar();
    }
    void soltar(boolean cancelado) { apretado = false; }

    // Android hace los toques por tramos: cada tramo sigue al puntero hasta que se abren los dedos
    private void seguir() {
        trazo = trazo.continueStroke(tramo(), 0, 30, apretado);
        enviar();
    }
    // Android cancela los tramos sin largo: con el puntero quieto va y viene un pixel
    private Path tramo() {
        Path p = new Path(); p.moveTo(px, py);
        if (Math.hypot(dx - px, dy - py) < 1) px += px > dx ? -1 : 1; else { px = dx; py = dy; }
        p.lineTo(px, py);
        return p;
    }
    private void enviar() {
        final boolean sigue = trazo.willContinue();
        enviando = dispatchGesture(new GestureDescription.Builder().addStroke(trazo).build(), new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription g) {
                if (sigue) { seguir(); return; }
                enviando = false;
                if (apretado) empezar();       // otro toque mientras terminaba el anterior
            }
            @Override public void onCancelled(GestureDescription g) { enviando = false; apretado = false; } // tocaste con el dedo
        }, hilo);
        if (!enviando) apretado = false;
    }

    void gesto(MotorGestos.Gesto g, float x) {
        boolean sube = g == MotorGestos.Gesto.SUBIR;
        if (!sube && g != MotorGestos.Gesto.BAJAR) vibrar(25);
        switch (g) {
            case ATRAS: performGlobalAction(GLOBAL_ACTION_BACK); break;
            case INICIO: performGlobalAction(GLOBAL_ACTION_HOME); break;
            case RECIENTES: performGlobalAction(GLOBAL_ACTION_RECENTS); break;
            case NOTIFICACIONES: performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS); break;
            case SUBIR: case BAJAR: case DESLIZAR:
                if (enviando) break;
                Point t = tamano();
                Path p = new Path(); p.moveTo(x, t.y * (sube ? .35f : .70f)); p.lineTo(x, t.y * (sube ? .70f : .35f));
                dispatchGesture(new GestureDescription.Builder()
                        .addStroke(new GestureDescription.StrokeDescription(p, 0, g == MotorGestos.Gesto.DESLIZAR ? 220 : 320)).build(), null, null);
        }
    }
    void vibrar(int ms) {
        Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        if (v != null) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
    }
}
