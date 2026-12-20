package com.javperez.controlmanos;

import android.app.Activity;
import android.graphics.*;
import android.os.Bundle;
import android.util.Log;
import android.view.*;
import java.util.*;

/** Solo en la compilación de prueba: un juego 3D de mentira que anota qué dedos recibe. */
public class JuegoPrueba extends Activity {
    static final float[][] B = {{.148f, .73f, .16f}, {.862f, .73f, .085f}, {.93f, .55f, .058f}, {.765f, .86f, .058f}, {.93f, .88f, .052f}, {.80f, .59f, .05f}};
    static final String[] N = {"PALANCA", "DISPARO", "SALTO", "AGACHO", "RECARGA", "MIRA"};
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        setContentView(new V());
    }
    class V extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); float giro; int cuadro;
        final Map<Integer, float[]> de = new HashMap<>(); final Map<Integer, Integer> cual = new HashMap<>();
        V() { super(JuegoPrueba.this); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(); Random r = new Random(5); cuadro++;
            c.drawColor(0xFF86B4D8); p.setStyle(Paint.Style.FILL); p.setColor(0xFF6C8F55); c.drawRect(0, h * .55f, w, h, p);
            for (int i = 0; i < 40; i++) { float x = ((r.nextFloat() * 1.3f * w + giro + cuadro * 2) % (1.3f * w)) - .15f * w, y = h * (.3f + .6f * r.nextFloat()), z = h * (.03f + .16f * r.nextFloat());
                p.setColor(0xFF000000 | r.nextInt(0xFFFFFF)); if (i % 6 == 0) c.drawCircle(x, y, z / 2, p); else c.drawRect(x, y - z, x + z * .7f, y, p); }
            for (int i = 0; i < B.length; i++) { float x = B[i][0] * w, y = B[i][1] * h, q = B[i][2] * h;
                p.setStyle(Paint.Style.FILL); p.setColor(cual.containsValue(i) ? 0xAAFF6B4A : 0x40000000); c.drawCircle(x, y, q, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(h * .006f); p.setColor(0xA0FFFFFF); c.drawCircle(x, y, q, p);
                p.setStyle(Paint.Style.FILL); p.setColor(0xCCFFFFFF); if (i == 0) c.drawCircle(x, y, q * .4f, p); else c.drawRect(x - q * .3f, y - q * .3f * (1 + i % 3 * .4f), x + q * .3f, y + q * .3f, p); }
            postInvalidateDelayed(33);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            float w = getWidth(), h = getHeight(); int a = e.getActionMasked(), i = e.getActionIndex(), id = e.getPointerId(i);
            if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) { int k = -1; for (int j = 0; j < B.length; j++) if (Math.hypot(e.getX(i) - B[j][0] * w, e.getY(i) - B[j][1] * h) < B[j][2] * h) k = j;
                cual.put(id, k); de.put(id, new float[]{e.getX(i), e.getY(i)}); Log.i("JuegoPrueba", "baja " + (k < 0 ? "CAMARA" : N[k]) + " dedos=" + e.getPointerCount()); }
            else if (a == MotionEvent.ACTION_MOVE) for (int j = 0; j < e.getPointerCount(); j++) { int d = e.getPointerId(j); float[] o = de.get(d); if (o == null) continue; Integer k = cual.get(d);
                if (k == -1) { giro -= e.getX(j) - o[0]; o[0] = e.getX(j); } }
            else if (a == MotionEvent.ACTION_CANCEL) { Log.i("JuegoPrueba", "cancelado"); cual.clear(); de.clear(); }
            else { Integer k = cual.remove(id); float[] o = de.remove(id); if (k != null) Log.i("JuegoPrueba", "sube " + (k < 0 ? "CAMARA giro=" + Math.round(giro) : N[k]) + (k == 0 ? " " + Math.round((e.getX(i) - o[0]) / h * 100) + "," + Math.round((e.getY(i) - o[1]) / h * 100) : "")); }
            return true;
        }
    }
}
