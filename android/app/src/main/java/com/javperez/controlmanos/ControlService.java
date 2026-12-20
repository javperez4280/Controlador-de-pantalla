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
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    Point tamano() {
        Point p = new Point();
        ((DisplayManager) getSystemService(DISPLAY_SERVICE)).getDisplay(Display.DEFAULT_DISPLAY).getRealSize(p);
        return p;
    }

    private WindowManager.LayoutParams capa(int tam, boolean tocable) {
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
        Point t = tamano();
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
    void ocultar() {
        soltar(true);
        if (bola == null) return;
        ventanas.removeView(bola); ventanas.removeView(puntero);
        bola = null; puntero = null;
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration n) {   // al girar, que no quede afuera
        super.onConfigurationChanged(n);
        if (bola == null) return;
        Point t = tamano();
        lBola.x = Math.max(0, Math.min(t.x - tamBola, lBola.x)); lBola.y = Math.max(0, Math.min(t.y - tamBola, lBola.y));
        ventanas.updateViewLayout(bola, lBola);
    }

    private class Arrastre implements android.view.View.OnTouchListener {
        float x0, y0; int bx, by; boolean movio, largo;
        final Runnable abrir = () -> { largo = true; vibrar(30);
            startActivity(new Intent(ControlService.this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); };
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
        vibrar(25);
        switch (g) {
            case ATRAS: performGlobalAction(GLOBAL_ACTION_BACK); break;
            case INICIO: performGlobalAction(GLOBAL_ACTION_HOME); break;
            case RECIENTES: performGlobalAction(GLOBAL_ACTION_RECENTS); break;
            case NOTIFICACIONES: performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS); break;
            case DESLIZAR:
                if (enviando) break;
                Point t = tamano();
                Path p = new Path(); p.moveTo(x, t.y * .70f); p.lineTo(x, t.y * .30f);
                dispatchGesture(new GestureDescription.Builder()
                        .addStroke(new GestureDescription.StrokeDescription(p, 0, 220)).build(), null, null);
        }
    }
    void vibrar(int ms) {
        Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
        if (v != null) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
    }
}
