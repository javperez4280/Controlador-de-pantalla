package com.javperez.controlmanos;

/**
 * Convierte los 21 puntos de la mano en movimiento de puntero y gestos.
 * No depende de Android. Las coordenadas entran ya espejadas (derecha = derecha del usuario).
 */
public class MotorGestos {
    public enum Gesto { ATRAS, DESLIZAR, INICIO, RECIENTES, NOTIFICACIONES }

    public interface Salida {
        void mover(float x, float y, boolean tocando, boolean frenado);
        void bajar(float x, float y);
        void subir(float x, float y, boolean cancelado);
        void gesto(Gesto g, float x, float y);
        void perdida();
    }

    public volatile float velocidad = 1f;   // 0.4 a 2
    public volatile float facilidad = 0.30f; // 0.18 a 0.45: distancia pulgar-índice que cuenta como toque

    private static final int NADA = 0, INDICE = 1, MEDIO = 2, ANULAR = 3;
    private final Salida salida;
    private float ancho = 1, alto = 1, x = -1, y = -1;
    private final float[] fx = new float[3], fy = new float[3]; // valor, derivada, iniciado
    private float tam, sx, sy;
    private long tAntes, tVisto;
    private boolean visto, tocando, arrastrando;
    private int pinzaVista, pinzaCuadros, pinzaActiva, abiertos;
    private int poseVista;
    private long poseDesde;
    private boolean poseUsada;

    public MotorGestos(Salida s) { salida = s; }

    public void pantalla(float w, float h) {
        if (w == ancho && h == alto) return;
        if (x >= 0) { x = x / ancho * w; y = y / alto * h; }
        ancho = w; alto = h;
    }
    public float x() { return x; }
    public float y() { return y; }

    /** p = x0,y0,x1,y1... normalizados; aspecto = ancho/alto de la imagen; null si no hay mano. */
    public void cuadro(float[] p, float aspecto, long ms) {
        if (p == null) {
            if (visto && ms - tVisto > 300) reiniciar();
            return;
        }
        float[] q = new float[42];
        for (int i = 0; i < 21; i++) { q[2 * i] = p[2 * i] * aspecto; q[2 * i + 1] = p[2 * i + 1]; }
        float t = Math.max(Math.max(d(q, 0, 9), d(q, 5, 17) * 1.2f), 1e-4f);
        // Nudillos: casi no se mueven al juntar los dedos, por eso el toque no corre el puntero
        float ax = (q[10] + q[18] + q[26] + q[34]) / 4, ay = (q[11] + q[19] + q[27] + q[35]) / 4;

        if (!visto) {
            visto = true; tam = t; fx[2] = fy[2] = 0; tAntes = ms - 33;
            if (x < 0) { x = ancho / 2; y = alto / 2; }
            poseVista = 0; pinzaVista = NADA; pinzaCuadros = 0;
        }
        float dt = lim((ms - tAntes) / 1000f, .005f, .1f);
        tAntes = ms; tVisto = ms;
        tam += (t - tam) * .15f;
        float ox = fx[0], oy = fy[0];
        boolean primero = fx[2] == 0;
        float nx = filtrar(fx, ax, dt), ny = filtrar(fy, ay, dt);
        float dx = primero ? 0 : (nx - ox) / tam, dy = primero ? 0 : (ny - oy) / tam; // en "palmas"

        float d8 = d(q, 4, 8) / t, d12 = d(q, 4, 12) / t, d16 = d(q, 4, 16) / t, u = facilidad;
        boolean e8 = estirado(q, 8), e12 = estirado(q, 12), e16 = estirado(q, 16), e20 = estirado(q, 20);
        boolean puno = doblado(q, 8) && doblado(q, 12) && doblado(q, 16) && doblado(q, 20);

        pinza(d8, d12, d16, u, puno);
        boolean frenado = puno && !tocando;
        if (!frenado) {
            float v = (float) Math.hypot(dx, dy) / dt;                 // palmas por segundo
            float g = .22f + .62f * suave((v - .5f) / 3.5f);           // lento = fino, rápido = largo
            g *= suave((v - .03f) / .12f);                             // con la mano quieta no tiembla
            if (!tocando && Math.min(d8, Math.min(d12, d16)) < u * 1.7f) g *= .3f; // por tocar: frena
            if (tocando && !arrastrando) {
                if (Math.hypot(nx - sx, ny - sy) / tam > .16) arrastrando = true; else g = 0;
            }
            float k = g * velocidad * (ancho + alto) / 2;
            x = lim(x + dx * k, 1, ancho - 2); y = lim(y + dy * k, 1, alto - 2);
        }
        if (pinzaActiva == INDICE && !tocando) {
            tocando = true; arrastrando = false; sx = nx; sy = ny;
            salida.bajar(x, y);
        } else if (pinzaActiva != INDICE && tocando) {
            tocando = false; salida.subir(x, y, false);
        }
        salida.mover(x, y, tocando, frenado);
        pose(e8, e12, e16, e20, q, ms);
    }

    private void pinza(float d8, float d12, float d16, float u, boolean puno) {
        if (pinzaActiva != NADA) {
            float d = pinzaActiva == INDICE ? d8 : pinzaActiva == MEDIO ? d12 : d16;
            abiertos = d > u * 1.45f ? abiertos + 1 : 0;
            if (abiertos >= 2) { pinzaActiva = NADA; pinzaVista = NADA; pinzaCuadros = 0; }
            return;
        }
        // El índice manda: aunque el medio quede cerca, cuenta como toque de dos dedos
        int c = puno ? NADA : d8 < u ? INDICE
                : d12 < u * .9f && d8 > u * 1.4f ? MEDIO
                : d16 < u * .9f && d8 > u * 1.4f && d12 > u * 1.3f ? ANULAR : NADA;
        pinzaCuadros = c == pinzaVista ? pinzaCuadros + 1 : 1;
        pinzaVista = c;
        if (c == NADA || pinzaCuadros < (c == INDICE ? 2 : 4)) return;
        pinzaActiva = c; abiertos = 0;
        if (c == MEDIO) salida.gesto(Gesto.ATRAS, x, y);
        if (c == ANULAR) salida.gesto(Gesto.DESLIZAR, x, y);
    }

    private void pose(boolean e8, boolean e12, boolean e16, boolean e20, float[] q, long ms) {
        int p = 0;
        if (pinzaActiva == NADA && pinzaVista == NADA) {
            if (e8 && e12 && doblado(q, 16) && doblado(q, 20)) p = 1;
            else if (e8 && e12 && e16 && doblado(q, 20)) p = 2;
            else if (e20 && doblado(q, 8) && doblado(q, 12) && doblado(q, 16)) p = 3;
        }
        if (p != poseVista) { poseVista = p; poseDesde = ms; poseUsada = false; }
        if (p != 0 && !poseUsada && ms - poseDesde > 800) {
            poseUsada = true;
            salida.gesto(p == 1 ? Gesto.INICIO : p == 2 ? Gesto.RECIENTES : Gesto.NOTIFICACIONES, x, y);
        }
    }

    /** Suelta todo (pausa, mano perdida, pantalla apagada). */
    public void reiniciar() {
        boolean habia = visto;
        visto = false; fx[2] = fy[2] = 0;
        pinzaActiva = pinzaVista = NADA; pinzaCuadros = 0; poseVista = 0;
        if (tocando) { tocando = false; salida.subir(x, y, true); }
        if (habia) salida.perdida();
    }

    private static boolean estirado(float[] q, int punta) { return d(q, punta, 0) > d(q, punta - 2, 0) * 1.15f; }
    private static boolean doblado(float[] q, int punta) { return d(q, punta, 0) < d(q, punta - 2, 0) * 1.02f; }
    private static float d(float[] q, int a, int b) { return (float) Math.hypot(q[2 * a] - q[2 * b], q[2 * a + 1] - q[2 * b + 1]); }
    private static float lim(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }
    private static float suave(float v) { v = lim(v, 0, 1); return v * v * (3 - 2 * v); }

    // Filtro One Euro: firme con la mano quieta, sin retraso cuando se mueve
    private float filtrar(float[] f, float v, float dt) {
        if (f[2] == 0) { f[0] = v; f[1] = 0; f[2] = 1; return v; }
        f[1] += alfa(1f, dt) * ((v - f[0]) / dt - f[1]);
        f[0] += alfa(1.2f + 5f * Math.abs(f[1]) / tam, dt) * (v - f[0]);
        return f[0];
    }
    private static float alfa(float fc, float dt) { float r = (float) (2 * Math.PI * fc * dt); return r / (r + 1); }
}
