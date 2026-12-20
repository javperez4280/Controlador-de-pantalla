package com.javperez.controlmanos;

import java.util.ArrayList;
import java.util.List;

/**
 * Busca los controles dibujados en la pantalla de un juego: los círculos que siguen en el mismo lugar
 * en dos capturas (el escenario se mueve, los botones no). No depende de Android.
 */
public class Analizador {
    public static class Circulo { public float x, y, r, nota; Circulo(float x, float y, float r, float n) { this.x = x; this.y = y; this.r = r; nota = n; } }

    /** a y b: dos capturas del mismo tamaño (b puede ser null). Devuelve círculos en pixeles de la captura. */
    public static List<Circulo> circulos(int[] a, int[] b, int w, int h) {
        float[][] g = bordes(a, w, h), g2 = b == null ? null : bordes(b, w, h);
        float[] gx = g[0], gy = g[1], mag = g[2];
        int corto = Math.min(w, h), r0 = Math.max(7, Math.round(corto * .035f)), r1 = Math.round(corto * .23f);
        boolean[] borde = new boolean[w * h];
        int[] lista = new int[w * h]; int n = 0;
        for (int y = 2; y < h - 2; y++) for (int x = 2; x < w - 2; x++) {
            int i = y * w + x;
            if (mag[i] < 22) continue;
            float m2 = 0; if (g2 != null) for (int k = -1; k <= 1; k++) for (int j = -1; j <= 1; j++) m2 = Math.max(m2, g2[2][i + k * w + j]);
            if (g2 != null && m2 < 16) continue;                          // no sigue ahí: es escenario
            // solo la cresta del borde
            float ux = gx[i] / mag[i], uy = gy[i] / mag[i];
            int p = i + Math.round(uy) * w + Math.round(ux), q = i - Math.round(uy) * w - Math.round(ux);
            if (mag[p] > mag[i] || mag[q] > mag[i]) continue;
            borde[i] = true; lista[n++] = i;
        }
        List<Circulo> cand = new ArrayList<>();
        short[] votos = new short[w * h];
        for (int r = r0; r <= r1; r += r < 40 ? 1 : 2) {
            java.util.Arrays.fill(votos, (short) 0);
            for (int k = 0; k < n; k++) {
                int i = lista[k], x = i % w, y = i / w; float ux = gx[i] / mag[i] * r, uy = gy[i] / mag[i] * r;
                for (int s = -1; s <= 1; s += 2) { int cx = Math.round(x + s * ux), cy = Math.round(y + s * uy); if (cx > 1 && cy > 1 && cx < w - 2 && cy < h - 2) votos[cy * w + cx]++; }
            }
            float pide = (float) (2 * Math.PI * r) * .30f;
            for (int y = 2; y < h - 2; y++) for (int x = 2; x < w - 2; x++) {
                int i = y * w + x; if (votos[i] < 2) continue;
                int suma = 0; boolean max = true;
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) { int v = votos[i + dy * w + dx]; suma += v; if (v > votos[i]) max = false; }
                if (!max || suma < pide) continue;
                float c = cobertura(gx, gy, mag, borde, w, h, x, y, r);
                if (c >= .62f) cand.add(new Circulo(x, y, r, c));
            }
        }
        // De los que se pisan queda el más grande entre los bien dibujados
        cand.sort((p, q) -> Float.compare(q.nota * (1 + q.r / corto), p.nota * (1 + p.r / corto)));
        List<Circulo> sal = new ArrayList<>();
        for (Circulo c : cand) {
            boolean pisa = false;
            for (int i = 0; i < sal.size() && !pisa; i++) {
                Circulo o = sal.get(i); float d = (float) Math.hypot(o.x - c.x, o.y - c.y);
                if (d < Math.max(o.r, c.r) * .9f) { pisa = true; if (d < o.r * .35f && c.r > o.r && c.nota > .7f) sal.set(i, c); }
            }
            if (!pisa) sal.add(c);
        }
        return sal;
    }

    private static float cobertura(float[] gx, float[] gy, float[] mag, boolean[] borde, int w, int h, int cx, int cy, int r) {
        int si = 0, N = 48;
        for (int k = 0; k < N; k++) {
            double a = 2 * Math.PI * k / N; float ux = (float) Math.cos(a), uy = (float) Math.sin(a); boolean hay = false;
            for (int e = -1; e <= 1 && !hay; e++) {
                int x = Math.round(cx + ux * (r + e)), y = Math.round(cy + uy * (r + e));
                if (x < 1 || y < 1 || x >= w - 1 || y >= h - 1) continue;
                for (int dy = 0; dy <= 1 && !hay; dy++) for (int dx = 0; dx <= 1 && !hay; dx++) {
                    int i = (y + dy) * w + x + dx; if (borde[i] && Math.abs(gx[i] * ux + gy[i] * uy) > mag[i] * .88f) hay = true; }
            }
            if (hay) si++;
        }
        return si / (float) N;
    }

    private static float[][] bordes(int[] p, int w, int h) {
        float[] g = new float[w * h], s = new float[w * h], gx = new float[w * h], gy = new float[w * h], m = new float[w * h];
        for (int i = 0; i < p.length; i++) g[i] = .3f * (p[i] >> 16 & 255) + .59f * (p[i] >> 8 & 255) + .11f * (p[i] & 255);
        for (int y = 1; y < h - 1; y++) for (int x = 1; x < w - 1; x++) { int i = y * w + x;
            s[i] = (4 * g[i] + 2 * (g[i - 1] + g[i + 1] + g[i - w] + g[i + w]) + g[i - w - 1] + g[i - w + 1] + g[i + w - 1] + g[i + w + 1]) / 16; }
        for (int y = 2; y < h - 2; y++) for (int x = 2; x < w - 2; x++) { int i = y * w + x;
            gx[i] = s[i - w + 1] + 2 * s[i + 1] + s[i + w + 1] - s[i - w - 1] - 2 * s[i - 1] - s[i + w - 1];
            gy[i] = s[i + w - 1] + 2 * s[i + w] + s[i + w + 1] - s[i - w - 1] - 2 * s[i - w] - s[i - w + 1];
            m[i] = (float) Math.sqrt(gx[i] * gx[i] + gy[i] * gy[i]); }
        return new float[][]{gx, gy, m};
    }

    /**
     * Arma el perfil. con = botones que la pantalla informa con nombre (x,y de 0 a 1), pueden ser 0.
     */
    public static Perfil perfil(String nombre, List<Circulo> cs, List<Perfil.Control> con, int w, int h) {
        Perfil p = new Perfil(); p.nombre = nombre;
        float corto = Math.min(w, h); boolean ancho = w > h;
        Circulo pal = null;
        for (Circulo c : cs) { float x = c.x / w, y = c.y / h;
            if (x < .42f && y > .42f && c.r > corto * .07f && (pal == null || c.r > pal.r)) pal = c; }
        List<Perfil.Control> bot = new ArrayList<>(con);
        for (Circulo c : cs) {
            float x = c.x / w, y = c.y / h, r = c.r / corto;
            if (c == pal || r > .15f || (r > .1f && y < .45f)) continue;               // mapa redondo u otra cosa grande
            if (pal != null && Math.hypot(c.x - pal.x, c.y - pal.y) < pal.r * 1.1f) continue;
            if (ancho && x > .38f && x < .6f && y < .75f) continue;                     // centro: mira, personaje
            boolean ya = false;
            for (Perfil.Control o : bot) ya |= Math.hypot((o.x - x) * w, (o.y - y) * h) < (o.r + r) * corto * .7f;
            if (!ya) bot.add(new Perfil.Control(Perfil.BOTON, "", x, y, r));
        }
        // Primero los grandes y cercanos a la esquina de abajo: suelen ser los importantes
        bot.sort((a, b) -> Float.compare(peso(b), peso(a)));
        p.tipo = !ancho && pal == null ? Perfil.DESLIZAR : pal == null && bot.size() < 2 || bot.size() < 3 && ancho ? Perfil.DOS_D : Perfil.TRES_D;
        p.controles.add(pal != null ? new Perfil.Control(Perfil.PALANCA, "Caminar", pal.x / w, pal.y / h, pal.r / corto)
                : new Perfil.Control(Perfil.PALANCA, "Caminar", ancho ? .16f : .25f, ancho ? .72f : .8f, .15f));
        int n = 0;
        for (Perfil.Control c : bot) {
            if (n == Perfil.ORDEN.length) break;
            c.gesto = Perfil.ORDEN[n++]; if (c.nombre.isEmpty()) c.nombre = "Botón " + n;
            p.controles.add(c);
        }
        // Para mirar: el punto de la mitad derecha más alejado de los botones
        float mx = .68f, my = .45f, mejor = -1;
        for (float x = .6f; x <= .9f; x += .025f) for (float y = .25f; y <= .75f; y += .04f) {
            float d = Math.min((1 - x) * w, Math.min(y, 1 - y) * h) / corto;
            for (Perfil.Control c : p.controles) d = Math.min(d, (float) Math.hypot((c.x - x) * w, (c.y - y) * h) / corto - c.r);
            if (d > mejor) { mejor = d; mx = x; my = y; }
        }
        p.controles.add(1, new Perfil.Control(Perfil.MIRAR, "Mirar", mx, my, MotorGestos.lim(mejor, .1f, .3f)));
        p.completar();
        return p;
    }
    private static float peso(Perfil.Control c) { return c.r * 14 + c.y * .5f + Math.abs(c.x - .5f) * .5f; }
}
