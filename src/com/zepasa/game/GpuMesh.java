package com.zepasa.game;

import android.opengl.GLES30;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * Immutable OpenGL ES 3.0 VAO + VBO wrapper.
 * Vertex stride: 9 floats (pos3, normal3, uv2, shade1) = 36 bytes.
 */
public final class GpuMesh {
    public static final int FLOATS_PER_VERTEX = 9;
    public static final int STRIDE_BYTES = FLOATS_PER_VERTEX * 4;

    public int vao;
    public int vbo;
    public int vertexCount;
    public int textureId;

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

        // loc 0: pos (3f)
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 0);
        // loc 1: normal (3f)
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, STRIDE_BYTES, 12);
        // loc 2: uv (2f)
        GLES30.glEnableVertexAttribArray(2);
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, STRIDE_BYTES, 24);
        // loc 3: shade / baked AO (1f)
        GLES30.glEnableVertexAttribArray(3);
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, STRIDE_BYTES, 32);

        GLES30.glBindVertexArray(0);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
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
