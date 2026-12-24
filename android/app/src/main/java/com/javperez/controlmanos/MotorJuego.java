package com.javperez.controlmanos;

/**
 * Dos manos para jugar: la izquierda es la palanca, la derecha mueve la cámara, y cada mano tiene cinco gestos para botones.
 * No depende de Android. La imagen entra ya espejada.
 */
public class MotorJuego {
    public interface Salida {
        /** px,py: palanca de -1 a 1. mx,my: cuánto girar la cámara en este cuadro, en partes del lado corto. */
        void jugar(float px, float py, float mx, float my, boolean[] botones);
        /** 0 arriba, 1 abajo, 2 izquierda, 3 derecha (solo juegos de deslizar) */
        void deslizar(int hacia);
        void centrando(float avance, boolean faltaMano);
        /** Los dos puños un segundo: pasa de jugar a usar el puntero, y al revés. */
        void cambiar();
    }

    private static class Mano {
        boolean visto, puno; long t;
        float x, y, vx, vy, tam, cx, cy;          // nudillos filtrados, velocidad, tamaño, centro de reposo
        float dx, dy;                             // lo que se movió en este cuadro, en palmas
        int pinza, vista, cuadros, abiertos, pose, poseN;
        float sx, sy; int sn; boolean armado = true;
        void soltar() { visto = false; puno = false; pinza = vista = cuadros = abiertos = pose = poseN = 0; dx = dy = 0; armado = true; }
    }
    public volatile float facilidad = .36f, sensibilidad = 1;
    private final Salida sal;
    private final Mano izq = new Mano(), der = new Mano();
    private final boolean[] botones = new boolean[10];
    private int tipo;
    private boolean pausa, centrado, usado;
    private float avance;
    private long antes, punos;

    public MotorJuego(Salida s) { sal = s; }
    public void empezar(int tipo) { this.tipo = tipo; pausa = false; centrar(); }
    public void pausar(boolean v) { pausa = v; if (!v) centrar(); }
    public boolean pausado() { return pausa; }
    private void centrar() {
        centrado = false; avance = 0; izq.soltar(); der.soltar(); izq.sn = der.sn = 0; izq.sx = izq.sy = der.sx = der.sy = 0;
        java.util.Arrays.fill(botones, false);
    }

    /** p[i] = 42 valores normalizados, m[i] = 63 en 3D; n = manos vistas (0 a 2). */
    public void cuadro(float[][] p, float[][] m, int n, float aspecto, long ms) {
        float dt = MotorGestos.lim((ms - antes) / 1000f, .005f, .12f); antes = ms;
        float[][] q = new float[n][], w = new float[n][]; float[] cx = new float[n], cy = new float[n];
        for (int i = 0; i < n; i++) {
            q[i] = new float[63];
            for (int k = 0; k < 21; k++) { q[i][3 * k] = p[i][2 * k] * aspecto; q[i][3 * k + 1] = p[i][2 * k + 1]; }
            w[i] = m == null || m[i] == null ? q[i] : m[i];
            cx[i] = (q[i][15] + q[i][27] + q[i][39] + q[i][51]) / 4; cy[i] = (q[i][16] + q[i][28] + q[i][40] + q[i][52]) / 4;
        }
        // Cuál es cuál: sigue a cada mano por donde estaba; si es nueva, por el lado de la imagen
        int a = -1, b = -1;
        boolean ci = izq.t > 0 && ms - izq.t < 700, cd = der.t > 0 && ms - der.t < 700;
        if (n == 2) {
            if (ci && cd) { boolean igual = lejos(izq, cx[0], cy[0]) + lejos(der, cx[1], cy[1]) <= lejos(izq, cx[1], cy[1]) + lejos(der, cx[0], cy[0]); a = igual ? 0 : 1; }
            else a = cx[0] <= cx[1] ? 0 : 1;
            b = 1 - a;
            // Dos detecciones de la misma mano
            if (Math.hypot(cx[0] - cx[1], cy[0] - cy[1]) < MotorGestos.palma(q[0]) * .5f) { n = 1; }
        }
        if (n == 1) {
            boolean es = ci && cd ? lejos(izq, cx[0], cy[0]) < lejos(der, cx[0], cy[0]) : ci ? lejos(izq, cx[0], cy[0]) < izq.tam * 2
                    : cd ? lejos(der, cx[0], cy[0]) >= der.tam * 2 : cx[0] < aspecto / 2;
            if ((tipo == Perfil.DESLIZAR || tipo == Perfil.BOTONES) && !ci) es = false;
            a = es ? 0 : -1; b = es ? -1 : 0;
        }
        mano(izq, a < 0 ? null : q[a], a < 0 ? null : w[a], a < 0 ? 0 : cx[a], a < 0 ? 0 : cy[a], dt, ms);
        mano(der, b < 0 ? null : q[b], b < 0 ? null : w[b], b < 0 ? 0 : cx[b], b < 0 ? 0 : cy[b], dt, ms);

        // Dos puños: pausa o sigue. Hay que abrirlos para volver a usarlo.
        if (izq.visto && der.visto && izq.puno && der.puno) {
            if (punos == 0) punos = ms;
            if (!usado && ms - punos > 900) { usado = true; java.util.Arrays.fill(botones, false); sal.cambiar(); return; }
        } else if (!izq.puno && !der.puno) { punos = 0; usado = false; } else punos = 0;
        if (pausa) return;
        if (!centrado) { pasoCentrar(dt); return; }

        for (int i = 0; i < 5; i++) { botones[i] = der.visto && (der.pinza == i + 1 || der.pose == i + 1); botones[i + 5] = izq.visto && (izq.pinza == i + 1 || izq.pose == i + 1); }
        float px = 0, py = 0, mx = 0, my = 0;
        if (tipo == Perfil.DESLIZAR) {
            for (Mano o : new Mano[]{der, izq}) {
                if (!o.visto || o.puno) continue;
                float fx = (o.x - o.cx) / o.tam, fy = (o.y - o.cy) / o.tam, f = Math.max(Math.abs(fx), Math.abs(fy));
                if (o.armado && f > .75f) { o.armado = false; sal.deslizar(Math.abs(fx) > Math.abs(fy) ? fx < 0 ? 2 : 3 : fy < 0 ? 0 : 1); }
                else if (f < .4f) o.armado = true;
            }
        } else {
            if (izq.visto && !izq.puno) {
                float fx = (izq.x - izq.cx) / izq.tam, fy = (izq.y - izq.cy) / izq.tam, f = (float) Math.hypot(fx, fy);
                if (f > .22f) { float k = Math.min(1, (f - .22f) / .6f) / f; px = fx * k; py = fy * k; }
            }
            if (der.visto && !der.puno && tipo == Perfil.TRES_D) {
                // Cerca del centro la cámara copia la mano; si la llevás lejos, sigue girando hacia ese lado
                float fx = (der.x - der.cx) / der.tam, fy = (der.y - der.cy) / der.tam, f = (float) Math.hypot(fx, fy);
                mx = der.dx * .42f * sensibilidad; my = der.dy * .30f * sensibilidad;
                if (f > .7f) { float k = Math.min(1, (f - .7f) / .8f) * 1.1f * dt * sensibilidad / f; mx += fx * k; my += fy * k * .6f; }
            }
        }
        // Con el puño cerrado esa mano no mueve nada y se elige un centro nuevo
        for (Mano o : new Mano[]{izq, der}) if (o.visto && o.puno) { o.cx = o.x; o.cy = o.y; }
        sal.jugar(px, py, mx, my, botones);
    }
    private static float lejos(Mano o, float x, float y) { return (float) Math.hypot(o.x - x, o.y - y); }

    private void pasoCentrar(float dt) {
        boolean dos = tipo == Perfil.TRES_D || tipo == Perfil.DOS_D, listo = dos ? izq.visto && der.visto : izq.visto || der.visto;
        boolean quieta = Math.hypot(izq.dx, izq.dy) < .12 && Math.hypot(der.dx, der.dy) < .12;
        if (listo && quieta && !(izq.puno || der.puno)) {
            avance += dt / 1.2f;
            for (Mano o : new Mano[]{izq, der}) if (o.visto) { o.sx += o.x; o.sy += o.y; o.sn++; }
        } else if (!listo) avance = Math.max(0, avance - dt);
        if (avance >= 1) {
            centrado = true;
            for (Mano o : new Mano[]{izq, der}) { if (o.sn > 0) { o.cx = o.sx / o.sn; o.cy = o.sy / o.sn; } else { o.cx = o == izq ? .25f : .6f; o.cy = .5f; } }
        }
        sal.centrando(Math.min(1, avance), !listo);
    }

    private void mano(Mano o, float[] q, float[] m, float x, float y, float dt, long ms) {
        if (q == null) { o.dx = o.dy = 0; if (o.visto && ms - o.t > 250) o.soltar(); return; }
        if (o.visto && ms - o.t > 400) o.soltar();
        float t = MotorGestos.palma(q), t3 = MotorGestos.palma(m);
        if (!o.visto) { o.visto = true; o.x = x; o.y = y; o.vx = o.vy = 0; o.tam = t; o.dx = o.dy = 0; }
        else {
            o.tam += (t - o.tam) * .12f;
            float ax = o.x, ay = o.y;
            o.vx += alfa(1, dt) * ((x - o.x) / dt - o.vx); o.vy += alfa(1, dt) * ((y - o.y) / dt - o.vy);
            float f = alfa(1.1f + 3.5f * (float) Math.hypot(o.vx, o.vy) / o.tam, dt);
            o.x += f * (x - o.x); o.y += f * (y - o.y);
            o.dx = (o.x - ax) / o.tam; o.dy = (o.y - ay) / o.tam;
            if (Math.hypot(o.dx, o.dy) < .006) o.dx = o.dy = 0;
        }
        o.t = ms;
        float u = facilidad, d8 = MotorGestos.junta(q, m, 8, t, t3), d12 = MotorGestos.junta(q, m, 12, t, t3), d16 = MotorGestos.junta(q, m, 16, t, t3);
        boolean e8 = MotorGestos.estirado(m, 8), e12 = MotorGestos.estirado(m, 12), e16 = MotorGestos.estirado(m, 16);
        boolean b8 = MotorGestos.doblado(m, 8), b12 = MotorGestos.doblado(m, 12), b16 = MotorGestos.doblado(m, 16), b20 = MotorGestos.doblado(m, 20);
        boolean recto = MotorGestos.d(m, 5, 8) > .9f * (MotorGestos.d(m, 5, 6) + MotorGestos.d(m, 6, 7) + MotorGestos.d(m, 7, 8));
        o.puno = b8 && b12 && b16 && b20 && !recto;
        if (o.pinza != 0) {
            float d = o.pinza == 1 ? d8 : o.pinza == 2 ? d12 : d16;
            o.abiertos = d > u + .11f || o.puno ? o.abiertos + 1 : 0;
            if (o.abiertos >= 2) { o.pinza = o.vista = o.cuadros = 0; }
        } else {
            int c = o.puno ? 0 : d8 < u ? 1 : d12 < u * .9f && d8 > u * 1.3f ? 2 : d16 < u * .9f && d8 > u * 1.3f && d12 > u * 1.2f ? 3 : 0;
            o.cuadros = c == o.vista ? o.cuadros + 1 : 1; o.vista = c;
            if (c != 0 && o.cuadros >= (c == 1 ? 2 : 3)) { o.pinza = c; o.abiertos = 0; }
        }
        int s = o.pinza != 0 || o.vista != 0 ? 0 : e8 && e12 && b16 && b20 ? 4 : e8 && e12 && e16 && b20 ? 5 : 0;
        o.poseN = s != 0 && s == o.poseN / 100 ? o.poseN + 1 : s * 100 + 1;
        o.pose = s != 0 && o.poseN % 100 >= 4 ? s : 0;
        if (o.poseN % 100 > 90) o.poseN = s * 100 + 50;
    }
    private static float alfa(float fc, float dt) { float r = (float) (2 * Math.PI * fc * dt); return r / (r + 1); }
}
