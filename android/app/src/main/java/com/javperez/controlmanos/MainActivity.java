package com.javperez.controlmanos;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public class MainActivity extends Activity {
    private LinearLayout caja;
    private Button bCalibrar, bCamara, bAcceso, bInfo, bPrincipal;
    private TextView estado;
    private SharedPreferences ajustes;
    private boolean pidio;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ajustes = getSharedPreferences("ajustes", MODE_PRIVATE);
        caja = new LinearLayout(this); caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding(dp(22), dp(30), dp(22), dp(40));
        ScrollView s = new ScrollView(this); s.addView(caja); setContentView(s);

        texto("Control con manos", 30, 0xFFEEF6EE, true, 0);
        estado = texto("", 16, 0xFFA5C2B8, false, 6);

        bPrincipal = boton("", true, v -> {
            if (CamaraService.actual != null) { CamaraService.actual.stopSelf(); v.postDelayed(this::pintar, 400); }
            else { CamaraService.iniciar(this); v.postDelayed(this::pintar, 600); }
        });
        bCamara = boton("1. Permitir la cámara", false, v -> pedirCamara());
        bAcceso = boton("2. Activar en Accesibilidad", false, v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        bInfo = boton("No me deja activarlo", false, v -> new android.app.AlertDialog.Builder(this)
                .setTitle("Permitir ajustes restringidos")
                .setMessage("Android frena este permiso en apps que no vienen de Play Store.\n\n1. Primero intentá activarlo en Accesibilidad.\n2. Tocá Abrir acá abajo.\n3. Arriba a la derecha tocá ⋮ y después \"Permitir ajustes restringidos\".\n4. Volvé y activalo.")
                .setPositiveButton("Abrir", (d, w) -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))))
                .setNegativeButton("Cerrar", null).show());

        bCalibrar = boton("Calibración automática", false, v -> { if (CamaraService.actual != null) CamaraService.actual.calibrar(); });

        titulo("Ajustes");
        barra("Velocidad del puntero", "velocidad", 50);
        barra("Facilidad para tocar", "facilidad", 45);

        titulo("Gestos");
        gesto("Mover", "Mové la mano frente a la cámara. El puntero va a donde la ponés.");
        gesto("Tocar", "Juntá pulgar e índice. Si los dejás juntos, mantiene apretado o arrastra.");
        gesto("Subir o bajar", "Apuntá con el índice solo, hacia arriba o hacia abajo, y mantenelo.");
        gesto("Atrás", "Juntá pulgar y dedo medio, con el índice separado.");
        gesto("Pasar al siguiente", "Juntá pulgar y anular. Desliza la pantalla hacia arriba.");
        gesto("Inicio", "Hacé la V y mantenela un segundo.");
        gesto("Apps recientes", "Levantá tres dedos, con el meñique doblado, un segundo.");
        gesto("Notificaciones", "Levantá solo el meñique un segundo.");
        titulo("Modo juego");
        gesto("1. Abrí el juego", "Entrá a una partida, hasta que se vean los botones en la pantalla.");
        gesto("2. Mantené apretada la pelotita", "Tocá Modo juego. La app mira la pantalla, busca los botones y les pone un gesto a cada uno.");
        gesto("3. Revisá y jugá", "Arrastrá lo que esté corrido, ponele nombre si querés y tocá Listo. Te muestra la lista de controles, y queda guardada para ese juego.");
        gesto("Manos", "La izquierda camina y la derecha mira. Los botones se usan juntando el pulgar con otro dedo, con la V o con tres dedos.");
        gesto("Botón Tarea", "Si a un botón le ponés el nombre Tarea, al usarlo pasa solo al puntero para que hagas la tarea con la mano.");
        gesto("Dos puños un segundo", "Cambia entre jugar y usar el puntero, por ejemplo para los menús del juego.");
        barra("Velocidad para mirar", "mirar", 50);
        texto("Ojo: algunos juegos en línea no permiten este tipo de ayudas y pueden bloquear la cuenta. Fijate sus reglas antes.", 14, 0xFFA5C2B8, false, 12);
        titulo("La pelotita");
        gesto("Un toque", "Pausa o sigue. En pausa la cámara se apaga.");
        gesto("Arrastrar", "La cambia de lugar.");
        gesto("Mantener apretada", "Abre el menú: modo juego, controles y esta pantalla.");
        texto("La imagen de la cámara y lo que mira de la pantalla se analizan en tu celu. La app no los envía a ningún lado. Solo guarda el dibujito de cada botón de tus juegos.", 14, 0xFFA5C2B8, false, 24);
    }
    @Override protected void onResume() { super.onResume(); pintar(); }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { pintar(); }

    private boolean camara() { return checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED; }
    private void pedirCamara() {
        if (pidio && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {   // Android ya no pregunta más
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); return; }
        pidio = true;
        requestPermissions(Build.VERSION.SDK_INT >= 33 ? new String[]{Manifest.permission.CAMERA, Manifest.permission.POST_NOTIFICATIONS}
                : new String[]{Manifest.permission.CAMERA}, 1);
    }
    private void pintar() {
        boolean c = camara(), a = ControlService.actual != null, on = CamaraService.actual != null;
        bCamara.setVisibility(c ? View.GONE : View.VISIBLE);
        bAcceso.setVisibility(a ? View.GONE : View.VISIBLE);
        bInfo.setVisibility(a || Build.VERSION.SDK_INT < 33 ? View.GONE : View.VISIBLE);
        bPrincipal.setVisibility(c && a ? View.VISIBLE : View.GONE);
        bCalibrar.setVisibility(on ? View.VISIBLE : View.GONE);
        bPrincipal.setText(on ? "Apagar" : "Prender la pelotita");
        estado.setText(!c || !a ? "Falta dar estos permisos, una sola vez:"
                : on ? "Está prendido. Ya podés ir a cualquier app." : "Todo listo para usarlo en cualquier app.");
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private TextView texto(String t, int sp, int color, boolean negrita, int arriba) {
        TextView v = new TextView(this); v.setText(t); v.setTextSize(sp); v.setTextColor(color);
        if (negrita) v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(0, dp(arriba), 0, 0); caja.addView(v); return v;
    }
    private void titulo(String t) { texto(t, 20, 0xFFFFC83D, true, 30); }
    private void gesto(String n, String d) { texto(n, 17, 0xFFEEF6EE, true, 14); texto(d, 15, 0xFFA5C2B8, false, 2); }
    private Button boton(String t, boolean fuerte, View.OnClickListener l) {
        Button b = new Button(this); b.setText(t); b.setAllCaps(false); b.setTextSize(18); b.setGravity(Gravity.CENTER);
        b.setStateListAnimator(null);
        b.setTextColor(fuerte ? 0xFF2A2000 : 0xFFEEF6EE);
        GradientDrawable f = new GradientDrawable(); f.setCornerRadius(dp(16)); f.setColor(fuerte ? 0xFFFFC83D : 0xFF2C4F47); b.setBackground(f);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(60)); p.topMargin = dp(14);
        b.setOnClickListener(l); caja.addView(b, p); return b;
    }
    private void barra(String t, String clave, int normal) {
        texto(t, 16, 0xFFEEF6EE, false, 14);
        SeekBar s = new SeekBar(this); s.setMax(100); s.setProgress(ajustes.getInt(clave, normal)); s.setContentDescription(t);
        s.setPadding(dp(14), dp(12), dp(14), dp(12));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int v, boolean u) { if (u) ajustes.edit().putInt(clave, v).apply(); }
            public void onStartTrackingTouch(SeekBar b) {} public void onStopTrackingTouch(SeekBar b) {}
        });
        caja.addView(s, new LinearLayout.LayoutParams(-1, -2));
    }
}
