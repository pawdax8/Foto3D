package com.contoh.foto3d;

import java.io.PrintWriter;
import java.util.Locale;

/** Membentuk relief 3D: tinggi tiap titik diambil dari tingkat terang foto. */
public class Mesh {
    public final int w, h;
    public final float[] pos, uv;
    public final short[] idx;

    public Mesh(int[] argb, int w, int h, float depth) {
        this.w = w; this.h = h;
        float[] z = new float[w * h];
        for (int i = 0; i < z.length; i++) {
            int c = argb[i];
            z[i] = (0.299f * ((c >> 16) & 255) + 0.587f * ((c >> 8) & 255) + 0.114f * (c & 255)) / 255f;
        }
        for (int n = 0; n < 3; n++) z = blur(z, w, h);
        pos = new float[w * h * 3];
        uv = new float[w * h * 2];
        float s = 2f / (Math.max(w, h) - 1);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = y * w + x;
            pos[i * 3] = (x - (w - 1) / 2f) * s;
            pos[i * 3 + 1] = ((h - 1) / 2f - y) * s;
            pos[i * 3 + 2] = (z[i] - 0.5f) * depth;
            uv[i * 2] = x / (float) (w - 1);
            uv[i * 2 + 1] = y / (float) (h - 1);
        }
        idx = new short[(w - 1) * (h - 1) * 6];
        int k = 0;
        for (int y = 0; y < h - 1; y++) for (int x = 0; x < w - 1; x++) {
            int a = y * w + x, b = a + 1, c = a + w, d = c + 1;
            for (int v : new int[]{a, c, b, b, c, d}) idx[k++] = (short) v;
        }
    }

    private static float[] blur(float[] in, int w, int h) {
        float[] out = new float[in.length];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            float sum = 0; int n = 0;
            for (int j = Math.max(0, y - 1); j <= Math.min(h - 1, y + 1); j++)
                for (int i = Math.max(0, x - 1); i <= Math.min(w - 1, x + 1); i++) { sum += in[j * w + i]; n++; }
            out[y * w + x] = sum / n;
        }
        return out;
    }

    public void writeObj(PrintWriter o) {
        o.println("mtllib model.mtl\nusemtl foto");
        for (int i = 0; i < w * h; i++)
            o.printf(Locale.US, "v %.5f %.5f %.5f%n", pos[i * 3], pos[i * 3 + 1], pos[i * 3 + 2]);
        for (int i = 0; i < w * h; i++)
            o.printf(Locale.US, "vt %.5f %.5f%n", uv[i * 2], 1 - uv[i * 2 + 1]);
        for (int i = 0; i < idx.length; i += 3) {
            int a = (idx[i] & 0xffff) + 1, b = (idx[i + 1] & 0xffff) + 1, c = (idx[i + 2] & 0xffff) + 1;
            o.printf("f %d/%d %d/%d %d/%d%n", a, a, b, b, c, c);
        }
        o.flush();
    }
}
