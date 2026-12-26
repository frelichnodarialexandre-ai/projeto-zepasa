package com.zepasa.game;

import android.content.res.AssetManager;
import android.opengl.GLES30;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * Immutable OpenGL ES 3.0 VAO + VBO wrapper.
 * Supports two 36-byte vertex formats:
 * - World Textured Mesh: pos(3f), normal(3f), uv(2f), shade(1f)
 * - Real 3D ZMesh (.zmesh converted from glTF/GLB): pos(3f), normal(3f), color(3f)
 */
public final class GpuMesh {
    private static final String TAG = "ZepasaMesh";
    public static final int FLOATS_PER_VERTEX = 9;
    public static final int STRIDE_BYTES = FLOATS_PER_VERTEX * 4;

    public int vao;
    public int vbo;
    public int vertexCount;
    public int textureId;
    public boolean isVertexColor = false;

    public static GpuMesh upload(float[] data, int floatCount, int textureId) {
        GpuMesh m = new GpuMesh();
        m.textureId = textureId;
        m.vertexCount = floatCount / FLOATS_PER_VERTEX;
        if (m.vertexCount <= 0) return m;

        int[] ids = new int[1];
        GLES30.glGenVertexArrays(1, ids, 0);
        m.vao = ids[0];
        GLES30.glGenBuffers(1, ids, 0);
        m.vbo = ids[0];

        GLES30.glBindVertexArray(m.vao);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, m.vbo);

        FloatBuffer fb = ByteBuffer.allocateDirect(floatCount * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer();
        fb.put(data, 0, floatCount).position(0);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, floatCount * 4, fb, GLES30.GL_STATIC_DRAW);

        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 0);
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 12);
        GLES30.glEnableVertexAttribArray(2);
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, STRIDE_BYTES, 24);
        GLES30.glEnableVertexAttribArray(3);
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, STRIDE_BYTES, 32);

        GLES30.glBindVertexArray(0);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
        return m;
    }

    /** Load binary .zmesh (glTF/GLB converted vertex-color 3D model) straight into GPU VBO! */
    public static GpuMesh loadZMesh(AssetManager assets, String assetPath) {
        GpuMesh m = new GpuMesh();
        m.isVertexColor = true;
        try (InputStream is = assets.open(assetPath)) {
            byte[] header = new byte[8];
            int hr = 0;
            while (hr < 8) {
                int r = is.read(header, hr, 8 - hr);
                if (r < 0) throw new IOException("Truncated ZMSH header: " + assetPath);
                hr += r;
            }
            if (header[0] != 'Z' || header[1] != 'M' || header[2] != 'S' || header[3] != 'H') {
                throw new IOException("Bad ZMSH magic: " + assetPath);
            }
            int vCount = (header[4] & 0xFF)
                    | ((header[5] & 0xFF) << 8)
                    | ((header[6] & 0xFF) << 16)
                    | ((header[7] & 0xFF) << 24);
            int totalBytes = vCount * STRIDE_BYTES;
            byte[] raw = new byte[totalBytes];
            int off = 0;
            while (off < totalBytes) {
                int r = is.read(raw, off, totalBytes - off);
                if (r < 0) break;
                off += r;
            }

            ByteBuffer bb = ByteBuffer.allocateDirect(totalBytes).order(ByteOrder.nativeOrder());
            bb.put(raw, 0, off).position(0);

            m.vertexCount = off / STRIDE_BYTES;
            int[] ids = new int[1];
            GLES30.glGenVertexArrays(1, ids, 0);
            m.vao = ids[0];
            GLES30.glGenBuffers(1, ids, 0);
            m.vbo = ids[0];

            GLES30.glBindVertexArray(m.vao);
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, m.vbo);
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, off, bb, GLES30.GL_STATIC_DRAW);

            // loc 0: pos (3f), loc 1: normal (3f), loc 2: color RGB (3f)
            GLES30.glEnableVertexAttribArray(0);
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 0);
            GLES30.glEnableVertexAttribArray(1);
            GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 12);
            GLES30.glEnableVertexAttribArray(2);
            GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 24);

            GLES30.glBindVertexArray(0);
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
        } catch (IOException e) {
            Log.e(TAG, "Failed loading ZMesh: " + assetPath, e);
        }
        return m;
    }

    public void draw() {
        if (vertexCount <= 0 || vao == 0) return;
        GLES30.glBindVertexArray(vao);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount);
    }

    public void release() {
        if (vbo != 0) {
            int[] b = {vbo};
            GLES30.glDeleteBuffers(1, b, 0);
            vbo = 0;
        }
        if (vao != 0) {
            int[] a = {vao};
            GLES30.glDeleteVertexArrays(1, a, 0);
            vao = 0;
        }
    }
}
