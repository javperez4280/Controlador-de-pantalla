package com.javperez.controlmanos;

import java.util.ArrayList;
import java.util.List;

/** Los controles de un juego: dónde están en la pantalla y con qué gesto se usan. No depende de Android. */
public class Perfil {
    public static final int TRES_D = 0, DOS_D = 1, DESLIZAR = 2, BOTONES = 3;
    public static final String[] TIPOS = {"3D (caminar y mirar)", "2D con palanca", "De deslizar", "Solo botones"};
    public static final int PALANCA = 0, MIRAR = 1, BOTON = 2;
    /** Cuatro o cinco por mano; el orden de ORDEN reparte primero los más cómodos. */
    public static final String[] GESTOS = {
            "Derecha: juntá pulgar e índice", "Derecha: juntá pulgar y medio", "Derecha: juntá pulgar y anular",
            "Derecha: hacé la V", "Derecha: levantá tres dedos",
            "Izquierda: juntá pulgar e índice", "Izquierda: juntá pulgar y medio", "Izquierda: juntá pulgar y anular",
            "Izquierda: hacé la V", "Izquierda: levantá tres dedos"};
    public static final String[] CORTOS = {"Der. índice", "Der. medio", "Der. anular", "Der. V", "Der. 3 dedos",
            "Izq. índice", "Izq. medio", "Izq. anular", "Izq. V", "Izq. 3 dedos"};
    static final int[] ORDEN = {0, 5, 1, 6, 2, 7, 3, 8, 4, 9};
    public static final String[] NOMBRES = {"Tarea", "Usar", "Disparar", "Saltar", "Apuntar", "Agacharse", "Recargar", "Correr", "Usar", "Golpear",
            "Cambiar arma", "Granada", "Construir", "Turbo", "Poder", "Mapa", "Mochila"};

    public static class Control {
        public int clase, gesto = -1, foto = -1;
        public String nombre, ayuda = "";
        public boolean visto;            // lo encontró en la pantalla
        public boolean tarea() { return "Tarea".equals(nombre); }   // aprieta y pasa al puntero
        public float x, y, r;                  // x,y de 0 a 1 en la pantalla; r en partes del lado corto
        public Control(int c, String n, float x, float y, float r) { clase = c; nombre = n; this.x = x; this.y = y; this.r = r; }
    }

    public String nombre = "Juego";
    public int tipo = TRES_D;
    public boolean conocido;               // salió del catálogo de juegos
    public boolean palanca() { return tipo == TRES_D || tipo == DOS_D; }
    public final List<Control> controles = new ArrayList<>();

    public Control de(int clase) { for (Control c : controles) if (c.clase == clase) return c; return null; }
    public int gestoLibre() {
        for (int g : ORDEN) { boolean u = false; for (Control c : controles) u |= c.gesto == g; if (!u) return g; }
        return -1;
    }
    /** Le da un gesto a un control; si otro lo tenía, se intercambian. */
    public void asignar(Control c, int g) {
        for (Control o : controles) if (o != c && o.gesto == g) o.gesto = c.gesto;
        c.gesto = g;
    }

    /** En los juegos de deslizar, pulgar e índice siempre tocan algo. */
    public void completar() {
        if (tipo != DESLIZAR) return;
        for (Control c : controles) if (c.gesto == 0) return;
        Control c = new Control(BOTON, "Tocar", .5f, .6f, .08f); c.gesto = 0; controles.add(c);
    }

    public String texto() {
        StringBuilder s = new StringBuilder(limpio(nombre)).append('\t').append(tipo);
        for (Control c : controles) s.append('\n').append(c.clase).append('\t').append(limpio(c.nombre)).append('\t').append(c.x).append('\t')
                .append(c.y).append('\t').append(c.r).append('\t').append(c.gesto).append('\t').append(c.foto).append('\t').append(c.ayuda.replaceAll("[\t\n]", " "));
        return s.toString();
    }
    public static Perfil leer(String t) {
        try {
            String[] l = t.split("\n"), a = l[0].split("\t");
            Perfil p = new Perfil(); p.nombre = a[0]; p.tipo = Integer.parseInt(a[1]);
            for (int i = 1; i < l.length; i++) {
                a = l[i].split("\t");
                Control c = new Control(Integer.parseInt(a[0]), a[1], Float.parseFloat(a[2]), Float.parseFloat(a[3]), Float.parseFloat(a[4]));
                c.gesto = Integer.parseInt(a[5]); c.foto = Integer.parseInt(a[6]); if (a.length > 7) c.ayuda = a[7]; p.controles.add(c);
            }
            return p;
        } catch (RuntimeException e) { return null; }
    }
    private static String limpio(String s) { s = s.replaceAll("\\s+", " ").trim(); return s.isEmpty() ? "Botón" : s; }
}
