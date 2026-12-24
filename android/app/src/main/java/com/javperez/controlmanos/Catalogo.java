package com.javperez.controlmanos;

import java.util.List;

/**
 * Juegos conocidos: qué se puede hacer en cada uno y dónde suele estar cada botón (con el celu acostado).
 * Las posiciones son aproximadas: después se acomodan sobre los botones que se ven en la pantalla. No depende de Android.
 */
public final class Catalogo {
    private Catalogo() {}
    /** nombre, tipo, y por cada control: nombre, qué hace, x, y, radio. El primero que no es botón es Caminar o Mirar. */
    private static final Object[][] JUEGOS = {
        {new String[]{"com.innersloth.spacemafia"}, "Among Us", Perfil.DOS_D, new Object[][]{
            {"Caminar", "", .14f, .74f, .14f},
            {"Tarea", "Usa lo que tenés cerca y pasa al puntero para hacer la tarea", .92f, .84f, .085f},
            {"Reportar", "Avisa que encontraste un cuerpo", .92f, .60f, .075f},
            {"Matar", "Solo si sos impostor", .76f, .84f, .075f},
            {"Sabotear", "Solo si sos impostor", .76f, .62f, .07f},
            {"Mapa", "Abre el mapa", .95f, .14f, .05f}}},
        {new String[]{"com.mojang.minecraftpe"}, "Minecraft", Perfil.TRES_D, new Object[][]{
            {"Caminar", "", .14f, .72f, .14f}, {"Mirar", "", .62f, .45f, .25f},
            {"Romper", "Mantené el gesto para romper el bloque que mirás", .56f, .42f, .05f},
            {"Poner", "Pone el bloque que tenés en la mano", .58f, .48f, .05f},
            {"Saltar", "", .90f, .78f, .075f}, {"Agacharse", "", .14f, .72f, .04f},
            {"Inventario", "Abre la mochila", .70f, .94f, .04f}}},
        {new String[]{"com.roblox.client"}, "Roblox", Perfil.TRES_D, new Object[][]{
            {"Caminar", "", .14f, .72f, .14f}, {"Mirar", "", .62f, .40f, .25f},
            {"Saltar", "", .89f, .80f, .08f}, {"Usar", "Toca el centro de la pantalla", .5f, .5f, .05f}}},
        {new String[]{"com.dts.freefireth", "com.dts.freefiremax"}, "Free Fire", Perfil.TRES_D, new Object[][]{
            {"Caminar", "", .15f, .72f, .14f}, {"Mirar", "", .66f, .40f, .22f},
            {"Disparar", "", .80f, .62f, .075f}, {"Apuntar", "Usa la mira", .93f, .48f, .055f},
            {"Saltar", "", .93f, .70f, .06f}, {"Agacharse", "", .86f, .88f, .055f},
            {"Recargar", "", .73f, .86f, .05f}, {"Disparar (izquierda)", "", .10f, .40f, .06f},
            {"Curarse", "", .56f, .86f, .05f}, {"Mapa", "", .93f, .10f, .05f}}},
        {new String[]{"com.tencent.ig", "com.pubg.krmobile", "com.vng.pubgmobile"}, "PUBG Mobile", Perfil.TRES_D, new Object[][]{
            {"Caminar", "", .15f, .72f, .14f}, {"Mirar", "", .64f, .40f, .22f},
            {"Disparar", "", .84f, .62f, .075f}, {"Apuntar", "", .93f, .46f, .055f},
            {"Saltar", "", .94f, .68f, .055f}, {"Agacharse", "", .88f, .88f, .055f},
            {"Cuerpo a tierra", "", .96f, .88f, .05f}, {"Recargar", "", .76f, .88f, .05f},
            {"Disparar (izquierda)", "", .10f, .40f, .06f}, {"Mapa", "", .93f, .10f, .05f}}},
        {new String[]{"com.activision.callofduty.shooter"}, "Call of Duty Mobile", Perfil.TRES_D, new Object[][]{
            {"Caminar", "", .15f, .72f, .14f}, {"Mirar", "", .64f, .40f, .22f},
            {"Disparar", "", .84f, .62f, .075f}, {"Apuntar", "", .93f, .48f, .055f},
            {"Saltar", "", .94f, .70f, .055f}, {"Agacharse", "", .88f, .88f, .055f},
            {"Recargar", "", .76f, .86f, .05f}, {"Granada", "", .70f, .70f, .05f},
            {"Disparar (izquierda)", "", .10f, .40f, .06f}}},
        {new String[]{"com.epicgames.fortnite"}, "Fortnite", Perfil.TRES_D, new Object[][]{
            {"Caminar", "", .15f, .72f, .14f}, {"Mirar", "", .64f, .40f, .22f},
            {"Disparar", "", .84f, .62f, .075f}, {"Apuntar", "", .93f, .48f, .055f},
            {"Saltar", "", .93f, .72f, .06f}, {"Agacharse", "", .86f, .88f, .05f},
            {"Recargar", "", .76f, .88f, .05f}, {"Construir", "Cambia al modo construir", .94f, .30f, .05f},
            {"Usar", "Abre puertas y cofres", .60f, .62f, .05f}}},
        {new String[]{"com.supercell.brawlstars"}, "Brawl Stars", Perfil.DOS_D, new Object[][]{
            {"Caminar", "", .14f, .74f, .14f},
            {"Atacar", "Ataca con puntería automática", .86f, .74f, .09f},
            {"Súper", "Cuando está cargado", .72f, .82f, .07f},
            {"Gadget", "", .74f, .62f, .05f}, {"Hipercarga", "", .64f, .74f, .045f}}},
        {new String[]{"com.kitkagames.fallbuddies"}, "Stumble Guys", Perfil.TRES_D, new Object[][]{
            {"Caminar", "", .15f, .72f, .14f}, {"Mirar", "", .62f, .40f, .22f},
            {"Saltar", "", .90f, .78f, .08f}, {"Tirarse", "Se lanza hacia adelante", .78f, .86f, .065f},
            {"Gesto", "Festeja", .90f, .52f, .05f}}},
        {new String[]{"com.robtopx.geometryjump", "com.robtopx.geometrydashlite"}, "Geometry Dash", Perfil.BOTONES, new Object[][]{
            {"Saltar", "Mantené el gesto para seguir saltando", .5f, .6f, .1f}}},
        {new String[]{"com.kiloo.subwaysurf"}, "Subway Surfers", Perfil.DESLIZAR, new Object[][]{}},
        {new String[]{"com.imangi.templerun2"}, "Temple Run 2", Perfil.DESLIZAR, new Object[][]{}},
    };

    public static boolean conoce(String paquete) { return buscar(paquete) != null; }

    private static Object[] buscar(String p) {
        for (Object[] j : JUEGOS) for (String q : (String[]) j[0]) if (q.equals(p)) return j;
        return null;
    }

    /**
     * Arma los controles del juego. cs: círculos vistos en una captura de w x h (puede estar vacía).
     * Cada botón se corre al círculo de la pantalla más parecido que tenga cerca.
     */
    public static Perfil perfil(String paquete, List<Analizador.Circulo> cs, int w, int h) {
        Object[] j = buscar(paquete); if (j == null) return null;
        Perfil p = new Perfil(); p.nombre = (String) j[1]; p.tipo = (Integer) j[2]; p.conocido = true;
        float corto = Math.min(w, h); boolean vertical = h > w;
        boolean[] usado = new boolean[cs.size()];
        for (Object[] c : (Object[][]) j[3]) {
            String n = (String) c[0]; float x = (Float) c[2], y = (Float) c[3], r = (Float) c[4];
            if (vertical) { float t = x; x = 1 - y; y = t; }                  // mismo lugar con el celu parado (aprox.)
            int clase = n.equals("Caminar") ? Perfil.PALANCA : n.equals("Mirar") ? Perfil.MIRAR : Perfil.BOTON;
            Perfil.Control o = new Perfil.Control(clase, n, x, y, r); o.ayuda = (String) c[1];
            if (clase != Perfil.MIRAR) {
                int k = -1; float mejor = corto * .16f;
                for (int i = 0; i < cs.size(); i++) {
                    if (usado[i]) continue; Analizador.Circulo q = cs.get(i);
                    float d = (float) Math.hypot(q.x - x * w, q.y - y * h), rr = q.r / corto;
                    if (d < mejor && rr > r * .45f && rr < r * 2.2f) { mejor = d; k = i; }
                }
                if (k >= 0) { Analizador.Circulo q = cs.get(k); usado[k] = true; o.x = q.x / w; o.y = q.y / h; o.r = q.r / corto; o.visto = true; }
            }
            p.controles.add(o);
        }
        int g = 0;
        for (Perfil.Control o : p.controles) if (o.clase == Perfil.BOTON && g < Perfil.ORDEN.length) o.gesto = Perfil.ORDEN[g++];
        if (p.tipo == Perfil.DOS_D || p.tipo == Perfil.TRES_D) { if (p.de(Perfil.PALANCA) == null) p.controles.add(0, new Perfil.Control(Perfil.PALANCA, "Caminar", .15f, .72f, .14f)); }
        if (p.tipo == Perfil.TRES_D && p.de(Perfil.MIRAR) == null) p.controles.add(1, new Perfil.Control(Perfil.MIRAR, "Mirar", .64f, .4f, .22f));
        p.completar();
        return p;
    }
}
