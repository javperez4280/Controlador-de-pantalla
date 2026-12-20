package com.javperez.controlmanos;

import android.os.*;

/** Solo en la compilación de prueba: dibuja manos de mentira para el motor. "gesto:dx:dy" por mano. */
class ManosFalsas {
    static float[][] mano(String k, boolean izq, float X, float Y) {
        float[][] p = new float[21][3]; p[0][1] = .1f; int[] b = {5, 9, 13, 17}; float[] xs = {.03f, .01f, -.01f, -.03f};
        for (int i = 0; i < 4; i++) { boolean d = k.equals("puno") || k.equals("v") && i > 1; float[] y = d ? new float[]{0, -.03f, 0, .02f} : new float[]{0, -.035f, -.06f, -.08f};
            for (int j = 0; j < 4; j++) { p[b[i] + j][0] = xs[i]; p[b[i] + j][1] = y[j]; if (d && j > 0) p[b[i] + j][2] = -.02f; } }
        p[1] = new float[]{.03f, .075f, 0}; p[2] = new float[]{.055f, .05f, 0}; p[3] = new float[]{.07f, .025f, 0}; p[4] = new float[]{.085f, 0, 0};
        if (k.equals("puno")) p[4] = new float[]{.01f, .01f, -.04f};
        if (k.equals("p1")) { p[4] = new float[]{.05f, -.035f, -.04f}; p[7] = new float[]{.045f, -.04f, -.035f}; p[8] = new float[]{.05f, -.037f, -.042f}; }
        if (k.equals("p2")) { p[4] = new float[]{.02f, -.035f, -.05f}; p[11] = new float[]{.015f, -.04f, -.04f}; p[12] = new float[]{.02f, -.037f, -.05f}; }
        float A = 1.333f, e = 2; float[] a = new float[42], w = new float[63];
        for (int i = 0; i < 21; i++) { float x = (izq ? -1 : 1) * p[i][0]; w[3 * i] = x; w[3 * i + 1] = p[i][1]; w[3 * i + 2] = p[i][2]; a[2 * i] = X + x * e / A; a[2 * i + 1] = Y + p[i][1] * e; }
        return new float[][]{a, w};
    }
    static void mostrar(String iz, String de, int ms) {
        Handler h = new Handler(Looper.getMainLooper()); String[] a = iz.split(":"), b = de.split(":");
        for (int t = 0; t < ms; t += 45) h.postDelayed(() -> { CamaraService k = CamaraService.actual; ControlService c = ControlService.actual; if (k == null || c == null) return;
            float[][] i = mano(a[0], true, .28f + Float.parseFloat(a[1]), .5f + Float.parseFloat(a[2])), d = mano(b[0], false, .72f + Float.parseFloat(b[1]), .5f + Float.parseFloat(b[2]));
            k.entrar(c, new float[][]{i[0], d[0]}, new float[][]{i[1], d[1]}, 2, 1.333f, SystemClock.uptimeMillis()); }, t);
    }
}
