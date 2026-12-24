package com.javperez.controlmanos;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.util.Log;

/** Solo en la compilación de prueba: simula la mano para probar en el emulador. */
public class PruebaReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, Intent i) {
        ControlService c = ControlService.actual; CamaraService k = CamaraService.actual;
        String que = i.getStringExtra("que");
        float x = i.getFloatExtra("x", 0), y = i.getFloatExtra("y", 0), y2 = i.getFloatExtra("y2", y);
        Log.i("ControlManos", "prueba " + que + " control=" + (c != null) + " camara=" + (k != null));
        Handler h = new Handler(Looper.getMainLooper());
        if ("toque".equals(que)) { c.puntero(x, y, true, false); c.bajar(x, y); h.postDelayed(() -> c.soltar(false), 150); }
        else if ("arrastre".equals(que)) {
            c.puntero(x, y, true, false); c.bajar(x, y);
            for (int n = 1; n <= 20; n++) { float yy = y + (y2 - y) * n / 20; h.postDelayed(() -> c.puntero(x, yy, true, false), 60 + n * 35L); }
            h.postDelayed(() -> c.soltar(false), 900);
        } else if ("gesto".equals(que)) c.gesto(MotorGestos.Gesto.valueOf(i.getStringExtra("g")), 300);
        else if ("menu".equals(que)) c.juego.menu();
        else if ("analizar".equals(que)) c.juego.empezar(true);
        else if ("juego".equals(que)) c.juego.empezar(false);
        else if ("editor".equals(que)) c.juego.editor(null);
        else if ("controles".equals(que)) c.juego.controles();
        else if ("nombrar".equals(que)) c.juego.nombrar(i.getIntExtra("n", 0), i.getStringExtra("nombre"));
        else if ("fingir".equals(que)) ModoJuego.fingir = i.getStringExtra("p");
        else if ("jugar".equals(que)) c.juego.jugar();
        else if ("salir".equals(que)) c.juego.salir();
        else if ("manos".equals(que)) ManosFalsas.mostrar(i.getStringExtra("i"), i.getStringExtra("d"), i.getIntExtra("ms", 1000));
        else if ("pausa".equals(que)) k.pausar(!k.pausado());
        else if ("foto".equals(que)) k.enTrabajo(() -> {
            try { Bitmap b = BitmapFactory.decodeStream(ctx.getAssets().open("mano.jpg")).copy(Bitmap.Config.ARGB_8888, false);
                boolean v = false; long t = SystemClock.uptimeMillis(); for (int n = 0; n < 5; n++) v = k.detectar(b);
                Log.i("ControlManos", "foto mano=" + v + " ms=" + (SystemClock.uptimeMillis() - t) / 5);
            } catch (Exception e) { Log.e("ControlManos", "foto", e); }
        });
    }
}
