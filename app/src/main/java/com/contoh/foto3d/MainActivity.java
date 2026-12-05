package com.contoh.foto3d;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.*;
import java.io.*;
import java.util.zip.*;

public class MainActivity extends Activity {
    private static final int CAMERA = 1, GALLERY = 2, SAVE = 3;
    private Viewer viewer;
    private Bitmap photo;
    private Mesh mesh;
    private Uri cameraUri;
    private float depth = 0.5f;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) cameraUri = state.getParcelable("uri");
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        viewer = new Viewer(this);
        root.addView(viewer, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView label = new TextView(this);
        label.setText("Kedalaman 3D (geser model untuk memutar)");
        root.addView(label);
        SeekBar bar = new SeekBar(this);
        bar.setProgress(50);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean u) { depth = v / 100f; }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) { rebuild(); }
        });
        root.addView(bar);
        LinearLayout row = new LinearLayout(this);
        button(row, "Kamera", () -> {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, "foto3d_" + System.currentTimeMillis() + ".jpg");
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            cameraUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            start(new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, cameraUri), CAMERA);
        });
        button(row, "Galeri", () -> start(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), GALLERY));
        button(row, "Ekspor", () -> {
            if (mesh == null) { toast("Pilih foto dulu"); return; }
            start(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/zip").putExtra(Intent.EXTRA_TITLE, "model3d.zip"), SAVE);
        });
        root.addView(row);
        setContentView(root);
    }

    private void button(LinearLayout row, String text, Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(v -> action.run());
        row.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private void start(Intent i, int code) {
        try { startActivityForResult(i, code); } catch (Exception e) { toast("Tidak ada aplikasi yang mendukung"); }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putParcelable("uri", cameraUri); }
    @Override protected void onResume() { super.onResume(); viewer.onResume(); }
    @Override protected void onPause() { viewer.onPause(); super.onPause(); }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (result != RESULT_OK) return;
        try {
            if (code == SAVE) { export(data.getData()); return; }
            Uri uri = code == CAMERA ? cameraUri : data.getData();
            // ImageDecoder otomatis mengikuti orientasi EXIF
            photo = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), uri), (d, info, src) -> {
                int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                float s = Math.min(1f, 1024f / Math.max(w, h));
                d.setTargetSize(Math.max(1, Math.round(w * s)), Math.max(1, Math.round(h * s)));
                d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
            rebuild();
        } catch (Exception e) { toast("Gagal: " + e.getMessage()); }
    }

    private void rebuild() {
        if (photo == null) return;
        float s = 180f / Math.max(photo.getWidth(), photo.getHeight()); // maks 180x180 titik (batas indeks 16-bit)
        int w = Math.max(2, Math.round(photo.getWidth() * s)), h = Math.max(2, Math.round(photo.getHeight() * s));
        Bitmap small = Bitmap.createScaledBitmap(photo, w, h, true);
        int[] px = new int[w * h];
        small.getPixels(px, 0, w, 0, 0, w, h);
        mesh = new Mesh(px, w, h, depth);
        viewer.show(mesh, photo);
    }

    private void export(Uri uri) throws IOException {
        if (mesh == null) { toast("Foto hilang, pilih lagi"); return; }
        try (ZipOutputStream zip = new ZipOutputStream(getContentResolver().openOutputStream(uri))) {
            PrintWriter out = new PrintWriter(new OutputStreamWriter(zip, "UTF-8"));
            zip.putNextEntry(new ZipEntry("model.obj"));
            mesh.writeObj(out);
            zip.putNextEntry(new ZipEntry("model.mtl"));
            out.print("newmtl foto\nKd 1 1 1\nmap_Kd foto.jpg\n");
            out.flush();
            zip.putNextEntry(new ZipEntry("foto.jpg"));
            photo.compress(Bitmap.CompressFormat.JPEG, 92, zip);
        }
        toast("Tersimpan. Ekstrak ZIP lalu impor model.obj di Blender");
    }
}
