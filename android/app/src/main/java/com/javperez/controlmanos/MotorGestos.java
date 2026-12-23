package com.javperez.controlmanos;

/**
 * Convierte los 21 puntos de la mano en movimiento de puntero y gestos.
 * No depende de Android. Las coordenadas entran ya espejadas (derecha = derecha del usuario).
 */
public class MotorGestos {
    public enum Gesto { SUBIR, BAJAR, ATRAS, DESLIZAR, INICIO, RECIENTES, NOTIFICACIONES }

    public interface Salida {
        void mover(float x, float y, boolean tocando, boolean frenado);
        void bajar(float x, float y);
        void subir(float x, float y, boolean cancelado);
        void gesto(Gesto g, float x, float y);
        void perdida();
        /** paso 1 a 3 con avance 0 a 1; paso 0 = terminó (bien = con medidas nuevas). */
        void calibracion(int paso, float avance, boolean bien);
    }

    public volatile float velocidad = 1f;   // 0.67 a 1.33: corrige el recorrido calibrado
    public volatile float facilidad = 0.36f; // 0.23 a 0.51: distancia pulgar-índice que cuenta como toque

    public volatile float cx = .5f, cy = .55f, gx = 1.5f, gy = 1.5f;   // centro y recorrido de la mano, los mide la calibración
    public volatile boolean calVertical = true;                        // con el celu en qué posición se calibró
    private int calPaso, calN, calJ;
    private float calS, calAb, calJu;
    private long calDesde;
    private final java.util.ArrayList<Float> calX = new java.util.ArrayList<>(), calY = new java.util.ArrayList<>();

    public volatile boolean esperar;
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
    private static final int H = 16;
    private final float[] hx = new float[H], hy = new float[H];   // por dónde pasó el puntero
    private final long[] ht = new long[H];
    private int hn, saltos, flechaVista;
    private long flechaT;
    private float mx, my, ex, ey;                                 // nudillos del cuadro anterior y corrimiento del puntero

    public MotorGestos(Salida s) { salida = s; }

    public void pantalla(float w, float h) {
        if (w == ancho && h == alto) return;
        if (x >= 0) { x = x / ancho * w; y = y / alto * h; }
        ancho = w; alto = h;
    }
    public float x() { return x; }
    public float y() { return y; }

    /**
     * p = x0,y0,x1,y1... normalizados; m = x0,y0,z0... los mismos puntos en 3D (o null);
     * aspecto = ancho/alto de la imagen; p null si no hay mano.
     */
    public void cuadro(float[] p, float[] m, float aspecto, long ms) {
        if (calPaso > 0) { if (calDesde == 0) calDesde = ms; if (ms - calDesde > 60000) { finCalibrar(false); return; } }
        if (p == null) {
            if (visto && ms - tVisto > 450) reiniciar();
            return;
        }
        float[] q = new float[63];
        for (int i = 0; i < 21; i++) { q[3 * i] = p[2 * i] * aspecto; q[3 * i + 1] = p[2 * i + 1]; }
        if (m == null) m = q;
        float t = palma(q), t3 = palma(m);
        // Nudillos: casi no se mueven al juntar los dedos, por eso el toque no corre el puntero
        float ax = (q[15] + q[27] + q[39] + q[51]) / 4, ay = (q[16] + q[28] + q[40] + q[52]) / 4;

        if (!visto) {
            visto = true; tam = t; fx[2] = fy[2] = 0; tAntes = ms - 33; saltos = 0; hn = 0; ex = ey = 0;
            poseVista = 0; flechaVista = 0; pinzaVista = NADA; pinzaCuadros = 0;
        } else {
            long paso = ms - tVisto;
            // Un salto imposible es casi siempre una detección equivocada: se ignora, salvo que se repita
            if (paso < 200 && saltos < 3 && (Math.hypot(ax - mx, ay - my) > tam * (.6f + paso * .008f) || t > tam * 1.8f || t < tam * .5f)) { saltos++; return; }
            if (saltos >= 3 || paso >= 200) {
                fx[2] = fy[2] = 0; tam = t; hn = 0; pinzaActiva = pinzaVista = NADA; pinzaCuadros = 0;
                if (tocando) { tocando = false; salida.subir(x, y, true); }
            }
            saltos = 0;
        }
        mx = ax; my = ay;
        float dt = lim((ms - tAntes) / 1000f, .005f, .1f);
        tAntes = ms; tVisto = ms;
        tam += (t - tam) * .15f;
        // El puntero va directo a donde está la mano
        boolean c = calVertical == aspecto < 1;
        float nx = filtrar(fx, ((ax / aspecto - (c ? cx : .5f)) * (c ? gx : 1.5f) * velocidad + .5f) * ancho, dt);
        float ny = filtrar(fy, ((ay - (c ? cy : .55f)) * (c ? gy : 1.5f) * velocidad + .5f) * alto, dt);
        if (hn == H) { System.arraycopy(hx, 1, hx, 0, H - 1); System.arraycopy(hy, 1, hy, 0, H - 1); System.arraycopy(ht, 1, ht, 0, H - 1); hn--; }
        hx[hn] = nx; hy[hn] = ny; ht[hn++] = ms;

        // Los dedos se miden en 3D: en la imagen plana, una mano inclinada parece juntarlos o separarlos
        float d8 = junta(q, m, 8, t, t3), d12 = junta(q, m, 12, t, t3), d16 = junta(q, m, 16, t, t3), u = facilidad;
        boolean e8 = estirado(m, 8), e12 = estirado(m, 12), e16 = estirado(m, 16), e20 = estirado(m, 20);
        boolean otros = doblado(m, 12) && doblado(m, 16) && doblado(m, 20), derecho = d(m, 5, 8) > .9f * (d(m, 5, 6) + d(m, 6, 7) + d(m, 7, 8)),
                puno = doblado(m, 8) && !derecho && otros, solo = (e8 || derecho) && otros && d8 > u * 1.3f;

        if (calPaso > 0) { calibrarPaso(ax / aspecto, ay, d8, puno, dt, aspecto < 1); return; }
        // Índice solo, hacia arriba o abajo (no hacia la cámara): sube o baja mientras lo mantiene
        float ix = q[24] - q[15], iy = q[25] - q[16];
        int flecha = solo && pinzaActiva == NADA && Math.abs(iy) > t * .5f && Math.abs(iy) > Math.abs(ix) * 1.4f ? (iy < 0 ? -1 : 1) : 0;
        if (flecha != flechaVista) { flechaVista = flecha; flechaT = ms + 300; }
        if (flecha != 0 && ms >= flechaT) { flechaT = ms + 500; salida.gesto(flecha < 0 ? Gesto.SUBIR : Gesto.BAJAR, x < 0 ? ancho / 2 : x, y); }

        pinza(d8, d12, d16, u, puno, solo);
        if (pinzaActiva == INDICE && !tocando) {          // toca donde apuntabas antes de cerrar los dedos
            int k = 0; while (k < hn - 1 && ms - ht[k] > 130) k++;
            tocando = true; arrastrando = false; sx = ax; sy = ay;
            x = lim(hx[k], 1, ancho - 2); y = lim(hy[k], 1, alto - 2);
            salida.bajar(x, y);
        } else if (tocando) {                             // quieto hasta que la mano se mueve de verdad: ahí arrastra
            if (!arrastrando && Math.hypot(ax - sx, ay - sy) > tam * .18) { arrastrando = true; ex = x - nx; ey = y - ny; }
            if (arrastrando) { x = lim(nx + ex, 1, ancho - 2); y = lim(ny + ey, 1, alto - 2); }
            if (pinzaActiva != INDICE) { tocando = false; ex = x - nx; ey = y - ny; salida.subir(x, y, false); }
        } else if (flecha != 0 && x >= 0) { ex = x - nx; ey = y - ny;   // mientras apunta, el puntero espera
        } else {                                          // al soltar vuelve de a poco, sin pegar un salto
            float e = (float) Math.exp(-dt * 6); ex *= e; ey *= e;
            x = lim(nx + ex, 1, ancho - 2); y = lim(ny + ey, 1, alto - 2);
        }
        salida.mover(x, y, tocando, false);
        pose(e8, e12, e16, e20, m, ms);
    }

    /** Mide los dedos abiertos, los dedos juntos y hasta dónde llega la mano cómoda. */
    public void calibrar() {
        reiniciar(); calPaso = 1; calS = calAb = calJu = 0; calN = calJ = 0; calDesde = 0; calX.clear(); calY.clear();
        salida.calibracion(1, 0, false);
    }
    public boolean calibrando() { return calPaso > 0; }
    public void finCalibrar(boolean bien) { if (calPaso == 0) return; calPaso = 0; reiniciar(); salida.calibracion(0, 1, bien); }
    private void calibrarPaso(float px, float py, float d8, boolean puno, float dt, boolean vertical) {
        if (calPaso == 1) { if (!puno && d8 > .45f) { calAb += d8; calN++; calS += dt / 1.5f; } }
        else if (calPaso == 2) {
            if (!puno && d8 < calAb / calN * .6f) { calS += dt / 1.5f; if (calS > .3f) { calJu += d8; calJ++; } } else calS = Math.max(0, calS - dt);
        } else { calS += dt / 7; if (calS > .12f) { calX.add(px); calY.add(py); } }
        if (calS >= 1) { calS = 0; calPaso++; }
        if (calPaso <= 3) { salida.calibracion(calPaso, calS, false); return; }
        float[] h = lado(calX), v = lado(calY);
        float ab = calAb / calN, ju = calJ > 0 ? calJu / calJ : .25f;
        cx = h[0]; gx = h[1]; cy = v[0]; gy = v[1]; calVertical = vertical;
        velocidad = 1; facilidad = lim(ju + Math.max(.08f, (ab - ju) * .3f), .234f, .514f);
        finCalibrar(true);
    }
    private static float[] lado(java.util.ArrayList<Float> a) {
        java.util.Collections.sort(a);
        float i = a.get((int) (a.size() * .04f)), f = a.get((int) (a.size() * .96f));
        return new float[]{(i + f) / 2, lim(.94f / Math.max(f - i, .01f), 1, 2.6f)};
    }

    private void pinza(float d8, float d12, float d16, float u, boolean puno, boolean solo) {
        if (esperar) { if (d8 > u + .11f && d12 > u + .11f) esperar = false; else return; }   // primero hay que soltar los dedos
        if (pinzaActiva != NADA) {
            float d = pinzaActiva == INDICE ? d8 : pinzaActiva == MEDIO ? d12 : d16;
            abiertos = d > u + .11f ? abiertos + 1 : 0;
            if (abiertos >= 2) { pinzaActiva = NADA; pinzaVista = NADA; pinzaCuadros = 0; }
            return;
        }
        // El índice manda: aunque el medio quede cerca, cuenta como toque de dos dedos
        int c = puno ? NADA : d8 < u ? INDICE : solo ? NADA
                : d12 < u * .9f && d8 > u * 1.4f ? MEDIO
                : d16 < u * .9f && d8 > u * 1.4f && d12 > u * 1.3f ? ANULAR : NADA;
        pinzaCuadros = c == pinzaVista ? pinzaCuadros + 1 : 1;
        pinzaVista = c;
        if (c == NADA || pinzaCuadros < (c == INDICE ? 2 : 6)) return;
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

    static boolean estirado(float[] q, int punta) { return d(q, punta, 0) > d(q, punta - 2, 0) * 1.15f; }
    static boolean doblado(float[] q, int punta) { return d(q, punta, 0) < d(q, punta - 2, 0) * 1.02f; }
    static float d(float[] q, int a, int b) {
        float i = q[3 * a] - q[3 * b], j = q[3 * a + 1] - q[3 * b + 1], k = q[3 * a + 2] - q[3 * b + 2];
        return (float) Math.sqrt(i * i + j * j + k * k);
    }
    static float palma(float[] q) { return Math.max(Math.max(d(q, 0, 9), d(q, 5, 17) * 1.2f), 1e-4f); }
    static float junta(float[] q, float[] m, int k, float t, float t3) { float z = d(m, 4, k) / t3; return Math.min(z, (z + d(q, 4, k) / t) / 2); }
    static float lim(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }

    // Filtro One Euro: firme con la mano quieta, sin retraso cuando se mueve
    private float filtrar(float[] f, float v, float dt) {
        if (f[2] == 0) { f[0] = v; f[1] = 0; f[2] = 1; return v; }
        f[1] += alfa(1f, dt) * ((v - f[0]) / dt - f[1]);
        f[0] += alfa(1f + 3.3f * Math.abs(f[1]) / Math.min(ancho, alto), dt) * (v - f[0]);
        return f[0];
    }
    private static float alfa(float fc, float dt) { float r = (float) (2 * Math.PI * fc * dt); return r / (r + 1); }
}
