package com.javperez.controlmanos;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.util.Size;
import android.view.Display;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.camera.core.*;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleService;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.tasks.components.containers.Landmark;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.core.Delegate;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker;
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Mira la cámara y le pasa la mano al motor. Nada se guarda ni se envía. */
public class CamaraService extends LifecycleService implements MotorGestos.Salida {
    static volatile CamaraService actual;
    static final String TAG = "ControlManos";

    private final Handler principal = new Handler(Looper.getMainLooper());
    private final ExecutorService trabajo = Executors.newSingleThreadExecutor();
    final MotorGestos motor = new MotorGestos(this);   // se usa solo en el hilo principal
    private HandLandmarker detector;                    // se usa solo en el hilo "trabajo"
    private ProcessCameraProvider camara;
    private ImageAnalysis analisis;
    private Display display;
    private boolean pausado, cerrado;
    private long ultimo;
    private SharedPreferences ajustes;
    private final SharedPreferences.OnSharedPreferenceChangeListener cambio = (s, k) -> leerAjustes();

    static void iniciar(Context c) { ContextCompat.startForegroundService(c, new Intent(c, CamaraService.class)); }

    @Override public void onCreate() {
        super.onCreate();
        NotificationManager n = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        n.createNotificationChannel(new NotificationChannel("uso", "Control activo", NotificationManager.IMPORTANCE_LOW));
        Notification aviso = new Notification.Builder(this, "uso").setSmallIcon(R.drawable.aviso)
                .setContentTitle("Control con manos").setContentText("La cámara está en uso. Tocá para ajustar o apagar.")
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .setOngoing(true).build();
        try {
            ServiceCompat.startForeground(this, 1, aviso, ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA);
        } catch (Exception e) { falla("Android no dejó prender la cámara", e); return; }
        actual = this;
        ajustes = getSharedPreferences("ajustes", MODE_PRIVATE);
        ajustes.registerOnSharedPreferenceChangeListener(cambio); leerAjustes();
        display = ((DisplayManager) getSystemService(DISPLAY_SERVICE)).getDisplay(Display.DEFAULT_DISPLAY);
        if (ControlService.actual != null) ControlService.actual.mostrar();
        trabajo.execute(() -> {
            try { detector = crear(Delegate.GPU); }
            catch (Throwable e) {
                Log.w(TAG, "sin GPU, sigo con CPU", e);
                try { detector = crear(Delegate.CPU); }
                catch (Throwable f) { principal.post(() -> falla("No se pudo cargar el detector de manos", f)); return; }
            }
            Log.i(TAG, "detector listo");
            principal.post(this::prender);
        });
    }
    @Override public int onStartCommand(Intent i, int f, int id) { super.onStartCommand(i, f, id); return START_NOT_STICKY; }

    private HandLandmarker crear(Delegate d) {
        return HandLandmarker.createFromOptions(this, HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath("hand_landmarker.task").setDelegate(d).build())
                .setRunningMode(RunningMode.VIDEO).setNumHands(1)
                .setMinHandDetectionConfidence(.45f).setMinTrackingConfidence(.4f).setMinHandPresenceConfidence(.45f).build());
    }
    private void leerAjustes() {
        motor.velocidad = (1f + ajustes.getInt("velocidad", 50) / 100f) / 1.5f;
        motor.cx = ajustes.getFloat("cx", .5f); motor.cy = ajustes.getFloat("cy", .55f);
        motor.gx = ajustes.getFloat("gx", 1.5f); motor.gy = ajustes.getFloat("gy", 1.5f);
        motor.calVertical = ajustes.getBoolean("calVertical", true);
        motor.facilidad = .234f + ajustes.getInt("facilidad", 45) / 100f * .28f;
    }
    private void falla(String t, Throwable e) {
        Log.e(TAG, t, e);
        Toast.makeText(this, t, Toast.LENGTH_LONG).show();
        stopSelf();
    }

    private void prender() {
        if (cerrado || pausado) return;
        var f = ProcessCameraProvider.getInstance(this);
        f.addListener(() -> {
            if (cerrado || pausado) return;
            try {
                camara = f.get();
                analisis = new ImageAnalysis.Builder()
                        .setResolutionSelector(new ResolutionSelector.Builder().setResolutionStrategy(new ResolutionStrategy(
                                new Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build())
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .setTargetRotation(display.getRotation()).build();
                analisis.setAnalyzer(trabajo, this::analizar);
                camara.unbindAll();
                camara.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, analisis);
                Log.i(TAG, "camara lista");
                if (!ajustes.getBoolean("calibrado", false)) calibrar();   // la primera vez, sola
            } catch (Exception e) { falla("No pude abrir la cámara frontal", e); }
        }, ContextCompat.getMainExecutor(this));
    }

    private void analizar(@NonNull ImageProxy img) {
        Bitmap b;
        try {
            Bitmap cruda = img.toBitmap();
            Matrix m = new Matrix();
            m.postRotate(img.getImageInfo().getRotationDegrees());
            m.postScale(-1, 1);                                        // espejo
            b = Bitmap.createBitmap(cruda, 0, 0, cruda.getWidth(), cruda.getHeight(), m, true);
        } finally { img.close(); }
        detectar(b);
    }

    /** Corre en el hilo "trabajo". Devuelve si vio una mano. */
    boolean detectar(Bitmap b) {
        if (detector == null) return false;
        long t = Math.max(ultimo + 1, SystemClock.uptimeMillis()); ultimo = t;
        float[] p = null, m = null;
        try {
            HandLandmarkerResult r = detector.detectForVideo(new BitmapImageBuilder(b).build(), t);
            if (!r.landmarks().isEmpty()) {
                List<NormalizedLandmark> l = r.landmarks().get(0);
                p = new float[42];
                for (int i = 0; i < 21; i++) { p[2 * i] = l.get(i).x(); p[2 * i + 1] = l.get(i).y(); }
                List<Landmark> d = r.worldLandmarks().get(0);
                m = new float[63];
                for (int i = 0; i < 21; i++) { m[3 * i] = d.get(i).x(); m[3 * i + 1] = d.get(i).y(); m[3 * i + 2] = d.get(i).z(); }
            }
        } catch (RuntimeException e) { Log.e(TAG, "detector", e); }
        final float[] q = p, w = m;
        final float aspecto = (float) b.getWidth() / b.getHeight();
        Bitmap mini = Bitmap.createScaledBitmap(b, Math.round(180 * Math.max(1, aspecto)), Math.round(180 * Math.max(1, 1 / aspecto)), true);
        principal.post(() -> {
            if (cerrado || pausado) return;
            ControlService c = ControlService.actual;
            if (c == null) return;
            if (analisis != null && analisis.getTargetRotation() != display.getRotation()) analisis.setTargetRotation(display.getRotation());
            Point s = c.tamano();
            motor.pantalla(s.x, s.y);
            c.imagen(mini);
            motor.cuadro(q, w, aspecto, t);
        });
        return q != null;
    }
    void enTrabajo(Runnable r) { trabajo.execute(r); }

    void calibrar() {
        if (pausado) pausar(false);
        ajustes.edit().putBoolean("calibrado", true).apply();
        motor.calibrar();
    }
    @Override public void calibracion(int paso, float avance, boolean bien) {
        if (paso == 0 && bien)
            ajustes.edit().putFloat("cx", motor.cx).putFloat("cy", motor.cy).putFloat("gx", motor.gx).putFloat("gy", motor.gy)
                    .putBoolean("calVertical", motor.calVertical).putInt("velocidad", 50)
                    .putInt("facilidad", Math.round((motor.facilidad - .234f) / .28f * 100)).apply();
        ControlService c = ControlService.actual; if (c != null) c.calibracion(paso, avance, bien);
    }

    boolean pausado() { return pausado; }
    void pausar(boolean v) {
        if (v == pausado || cerrado) return;
        pausado = v;
        ControlService c = ControlService.actual;
        if (v) {
            motor.finCalibrar(false); motor.reiniciar();
            if (camara != null) camara.unbindAll();
            if (c != null) { c.sinPuntero(); c.estado(Vistas.PAUSA); }
        } else {
            if (c != null) c.estado(Vistas.BUSCANDO);
            prender();
        }
    }

    @Override public void onDestroy() {
        cerrado = true;
        if (actual == this) actual = null;
        if (ajustes != null) ajustes.unregisterOnSharedPreferenceChangeListener(cambio);
        if (camara != null) camara.unbindAll();
        motor.finCalibrar(false); motor.reiniciar();
        if (ControlService.actual != null) ControlService.actual.ocultar();
        trabajo.execute(() -> { if (detector != null) { detector.close(); detector = null; } });
        trabajo.shutdown();
        super.onDestroy();
    }

    /* ---- Salida del motor ---- */
    @Override public void mover(float x, float y, boolean tocando, boolean frenado) {
        ControlService c = ControlService.actual; if (c == null) return;
        c.puntero(x, y, tocando, frenado); c.estado(tocando ? Vistas.TOCANDO : Vistas.MANO);
    }
    @Override public void bajar(float x, float y) { ControlService c = ControlService.actual; if (c != null) c.bajar(x, y); }
    @Override public void subir(float x, float y, boolean cancelado) { ControlService c = ControlService.actual; if (c != null) c.soltar(cancelado); }
    @Override public void gesto(MotorGestos.Gesto g, float x, float y) { ControlService c = ControlService.actual; if (c != null) c.gesto(g, x); }
    @Override public void perdida() {
        ControlService c = ControlService.actual; if (c == null) return;
        c.sinPuntero(); c.estado(Vistas.BUSCANDO);
    }
}
