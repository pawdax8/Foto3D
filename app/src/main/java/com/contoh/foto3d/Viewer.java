package com.contoh.foto3d;

import android.content.Context;
import android.graphics.Bitmap;
import android.opengl.*;
import android.view.MotionEvent;
import java.nio.*;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class Viewer extends GLSurfaceView implements GLSurfaceView.Renderer {
    private volatile Mesh mesh;
    private volatile Bitmap photo;
    private volatile boolean dirty;
    private float rx = -20, ry = 25, lastX, lastY, aspect = 1;
    private int program, count;
    private FloatBuffer pos, uv;
    private ShortBuffer idx;

    public Viewer(Context c) {
        super(c);
        setEGLContextClientVersion(2);
        setRenderer(this);
        setRenderMode(RENDERMODE_WHEN_DIRTY);
    }

    public void show(Mesh m, Bitmap b) { mesh = m; photo = b; dirty = true; requestRender(); }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_MOVE) {
            ry += (e.getX() - lastX) * 0.4f;
            rx += (e.getY() - lastY) * 0.4f;
            requestRender();
        }
        lastX = e.getX(); lastY = e.getY();
        return true;
    }

    private static int shader(int type, String src) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        return s;
    }

    public void onSurfaceCreated(GL10 g, EGLConfig c) {
        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, shader(GLES20.GL_VERTEX_SHADER,
            "uniform mat4 m;attribute vec4 p;attribute vec2 t;varying vec2 v;void main(){v=t;gl_Position=m*p;}"));
        GLES20.glAttachShader(program, shader(GLES20.GL_FRAGMENT_SHADER,
            "precision mediump float;uniform sampler2D s;varying vec2 v;void main(){gl_FragColor=texture2D(s,v);}"));
        GLES20.glLinkProgram(program);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glClearColor(0.22f, 0.22f, 0.22f, 1);
        dirty = mesh != null;
    }

    public void onSurfaceChanged(GL10 g, int w, int h) {
        GLES20.glViewport(0, 0, w, h);
        aspect = w / (float) h;
    }

    public void onDrawFrame(GL10 g) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        if (dirty) upload();
        if (count == 0) return;
        float[] proj = new float[16], model = new float[16], mvp = new float[16];
        float top = aspect < 1 ? 0.5f / aspect : 0.5f;
        Matrix.frustumM(proj, 0, -top * aspect, top * aspect, -top, top, 1.5f, 20);
        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, 0, 0, -4);
        Matrix.rotateM(model, 0, rx, 1, 0, 0);
        Matrix.rotateM(model, 0, ry, 0, 1, 0);
        Matrix.multiplyMM(mvp, 0, proj, 0, model, 0);
        GLES20.glUseProgram(program);
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "m"), 1, false, mvp, 0);
        int p = GLES20.glGetAttribLocation(program, "p"), t = GLES20.glGetAttribLocation(program, "t");
        GLES20.glEnableVertexAttribArray(p);
        GLES20.glEnableVertexAttribArray(t);
        GLES20.glVertexAttribPointer(p, 3, GLES20.GL_FLOAT, false, 0, pos);
        GLES20.glVertexAttribPointer(t, 2, GLES20.GL_FLOAT, false, 0, uv);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, count, GLES20.GL_UNSIGNED_SHORT, idx);
    }

    private int texture;
    private void upload() {
        dirty = false;
        Mesh m = mesh;
        pos = floats(m.pos); uv = floats(m.uv);
        idx = ByteBuffer.allocateDirect(m.idx.length * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
        idx.put(m.idx).position(0);
        count = m.idx.length;
        int[] id = {texture};
        if (texture != 0) GLES20.glDeleteTextures(1, id, 0);
        GLES20.glGenTextures(1, id, 0);
        texture = id[0];
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, photo, 0);
    }

    private static FloatBuffer floats(float[] a) {
        FloatBuffer b = ByteBuffer.allocateDirect(a.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        b.put(a).position(0);
        return b;
    }
}
