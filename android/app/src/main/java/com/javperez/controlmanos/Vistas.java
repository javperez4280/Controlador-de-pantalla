package com.javperez.controlmanos;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class Vistas {
    static final int BUSCANDO = 0, MANO = 1, TOCANDO = 2, PAUSA = 3;
    static final int AMARILLO = 0xFFFFC83D, ROJO = 0xFFFF6B4A, GRIS = 0xFFA5C2B8;

    static class Bola extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Matrix m = new Matrix();
        private Bitmap foto; private int estado;
        Bola(Context c) { super(c); setContentDescription("Control con manos: tocá para pausar o seguir"); }
        void imagen(Bitmap b) { foto = b; invalidate(); }
        void estado(int e) { if (e != estado) { estado = e; invalidate(); } }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), r = w / 2, b = w * .055f;
            p.setStyle(Paint.Style.FILL); p.setShader(null); p.setColor(0xFF10231F);
            c.drawCircle(r, r, r - 1, p);
            if (foto != null && estado != PAUSA) {
                BitmapShader s = new BitmapShader(foto, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                float k = w / Math.min(foto.getWidth(), foto.getHeight());
                m.setScale(k, k); m.postTranslate((w - foto.getWidth() * k) / 2, (w - foto.getHeight() * k) / 2);
                s.setLocalMatrix(m); p.setShader(s); p.setColor(0xFFFFFFFF);
                c.drawCircle(r, r, r - b, p); p.setShader(null);
            }
            if (estado == PAUSA) {
                p.setColor(GRIS);
                Path t = new Path(); t.moveTo(w * .41f, w * .33f); t.lineTo(w * .41f, w * .67f); t.lineTo(w * .68f, w * .5f); t.close();
                c.drawPath(t, p);
            }
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(b);
            p.setColor(estado == MANO ? AMARILLO : estado == TOCANDO ? ROJO : GRIS);
            c.drawCircle(r, r, r - b / 2 - 1, p);
        }
    }

    static class Puntero extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean toca, frena;
        Puntero(Context c) { super(c); }
        void estado(boolean t, boolean f) { if (t != toca || f != frena) { toca = t; frena = f; invalidate(); } }
        @Override protected void onDraw(Canvas c) {
            float r = getWidth() / 2f, g = r * .16f, q = toca ? r * .62f : r - g;
            int col = toca ? ROJO : frena ? GRIS : AMARILLO;
            p.setStyle(Paint.Style.FILL); p.setColor(col & 0x55FFFFFF); c.drawCircle(r, r, q, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(g * 1.8f); p.setColor(0x66000000); c.drawCircle(r, r, q, p);
            p.setStrokeWidth(g); p.setColor(col); c.drawCircle(r, r, q, p);
            p.setStyle(Paint.Style.FILL); p.setColor(0x99000000); c.drawCircle(r, r, r * .17f, p);
            p.setColor(0xFFFFFFFF); c.drawCircle(r, r, r * .11f, p);
        }
    }
}
