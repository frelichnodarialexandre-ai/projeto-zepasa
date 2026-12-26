package com.zepasa.game;

import android.content.res.AssetManager;
import android.opengl.GLES30;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * GPU Keyframe-Morph Skeletal Animation Mesh (.zanim) for OpenGL ES 3.0.
 * Stores quantized int16 positions + int8 normals per baked skeletal keyframe in GPU VBOs,
 * shared RGB8 colors, and uint16 EBO indices — interpolating smoothly at 60 FPS on GPU
 * with ZERO per-frame CPU skinning overhead!
 */
public final class AnimatedMesh {
    private static final String TAG = "ZepasaAnim";
    private static final int FRAME_STRIDE = 9; // 3 * int16 (6B) + 3 * int8 (3B)

    public static final class Clip {
        public int startFrame;
        public int numFrames;
        public float duration;
    }

    public int vertexCount;
    public int indexCount;
    public int frameCount;
    public float posScale;
    public Clip[] clips;

    private int ebo;
    private int colorVbo;
    private int[] frameVbos;

    public static AnimatedMesh load(AssetManager assets, String path) {
        AnimatedMesh am = new AnimatedMesh();
        try (InputStream is = assets.open(path)) {
            byte[] all = readAllBytes(is);
            ByteBuffer bb = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
            if (bb.get() != 'Z' || bb.get() != 'A' || bb.get() != 'N' || bb.get() != 'M') {
                throw new IOException("Invalid ZANM header: " + path);
            }
            am.vertexCount = bb.getInt();
            am.indexCount = bb.getInt();
            am.frameCount = bb.getShort() & 0xFFFF;
            int clipCount = bb.getShort() & 0xFFFF;
            am.posScale = bb.getFloat();

            am.clips = new Clip[clipCount];
            for (int i = 0; i < clipCount; i++) {
                Clip c = new Clip();
                c.startFrame = bb.getShort() & 0xFFFF;
                c.numFrames = bb.getShort() & 0xFFFF;
                c.duration = bb.getFloat();
                am.clips[i] = c;
            }

            // Upload uint16 index buffer (EBO)
            int idxBytes = am.indexCount * 2;
            ByteBuffer ib = ByteBuffer.allocateDirect(idxBytes).order(ByteOrder.nativeOrder());
            ib.put(all, bb.position(), idxBytes).position(0);
            bb.position(bb.position() + idxBytes);
            int[] ids = new int[1];
            GLES30.glGenBuffers(1, ids, 0);
            am.ebo = ids[0];
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, am.ebo);
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, idxBytes, ib, GLES30.GL_STATIC_DRAW);
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0);

            // Upload shared uint8 RGB color VBO
            int colBytes = am.vertexCount * 3;
            ByteBuffer cb = ByteBuffer.allocateDirect(colBytes).order(ByteOrder.nativeOrder());
            cb.put(all, bb.position(), colBytes).position(0);
            bb.position(bb.position() + colBytes);
            GLES30.glGenBuffers(1, ids, 0);
            am.colorVbo = ids[0];
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, am.colorVbo);
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, colBytes, cb, GLES30.GL_STATIC_DRAW);

            // Upload per-frame quantized pos+normal VBOs
            int frameBytes = am.vertexCount * FRAME_STRIDE;
            am.frameVbos = new int[am.frameCount];
            GLES30.glGenBuffers(am.frameCount, am.frameVbos, 0);
            ByteBuffer fb = ByteBuffer.allocateDirect(frameBytes).order(ByteOrder.nativeOrder());
            for (int f = 0; f < am.frameCount; f++) {
                fb.clear();
                fb.put(all, bb.position(), frameBytes).position(0);
                bb.position(bb.position() + frameBytes);
                GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, am.frameVbos[f]);
                GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, frameBytes, fb, GLES30.GL_STATIC_DRAW);
            }
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
        } catch (IOException e) {
            Log.e(TAG, "Failed loading ZAnim " + path, e);
        }
        return am;
    }

    private static byte[] readAllBytes(InputStream is) throws IOException {
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        byte[] tmp = new byte[16384];
        int r;
        while ((r = is.read(tmp)) != -1) bos.write(tmp, 0, r);
        return bos.toByteArray();
    }

    /** Draw with smooth GPU interpolation between frameA and frameB inside clipIndex! */
    public void draw(ShaderProgram shader, int clipIndex, float timeSec) {
        if (frameVbos == null || clips == null || clips.length == 0 || indexCount <= 0) return;
        Clip c = clips[Math.max(0, Math.min(clipIndex, clips.length - 1))];
        float dur = Math.max(c.duration, 0.05f);
        float phase = ((timeSec % dur) + dur) % dur;
        float fFloat = (phase / dur) * c.numFrames;
        int i0 = ((int) fFloat) % c.numFrames;
        int i1 = (i0 + 1) % c.numFrames;
        float morphT = fFloat - (int) fFloat;

        int fA = c.startFrame + i0;
        int fB = c.startFrame + i1;

        GLES30.glUniform1f(shader.aMorphT, morphT);
        GLES30.glUniform1f(shader.aPosScale, posScale);

        GLES30.glBindVertexArray(0);
        // Frame A -> loc 0 (pos0), loc 1 (norm0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, frameVbos[fA]);
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_SHORT, true, FRAME_STRIDE, 0);
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_BYTE, true, FRAME_STRIDE, 6);

        // Frame B -> loc 2 (pos1), loc 3 (norm1)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, frameVbos[fB]);
        GLES30.glEnableVertexAttribArray(2);
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_SHORT, true, FRAME_STRIDE, 0);
        GLES30.glEnableVertexAttribArray(3);
        GLES30.glVertexAttribPointer(3, 3, GLES30.GL_BYTE, true, FRAME_STRIDE, 6);

        // Shared RGB8 vertex color -> loc 4
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, colorVbo);
        GLES30.glEnableVertexAttribArray(4);
        GLES30.glVertexAttribPointer(4, 3, GLES30.GL_UNSIGNED_BYTE, true, 3, 0);

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ebo);
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_SHORT, 0);

        GLES30.glDisableVertexAttribArray(4);
        GLES30.glDisableVertexAttribArray(3);
        GLES30.glDisableVertexAttribArray(2);
        GLES30.glDisableVertexAttribArray(1);
        GLES30.glDisableVertexAttribArray(0);
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
    }

    public void release() {
        if (ebo != 0) { int[] a = {ebo}; GLES30.glDeleteBuffers(1, a, 0); ebo = 0; }
        if (colorVbo != 0) { int[] a = {colorVbo}; GLES30.glDeleteBuffers(1, a, 0); colorVbo = 0; }
        if (frameVbos != null) { GLES30.glDeleteBuffers(frameVbos.length, frameVbos, 0); frameVbos = null; }
    }
}
