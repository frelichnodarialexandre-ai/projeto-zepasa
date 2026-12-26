package com.zepasa.game;

import android.content.res.AssetManager;
import android.opengl.GLES30;
import android.util.Log;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Loads pre-compressed mipmapped ETC2 (.zpkm) textures directly into OpenGL ES 3.0 VRAM
 * using GL_COMPRESSED_RGB8_ETC2 for minimal bandwidth on Adreno 610 / entry mobile GPUs.
 */
public final class TextureManager {
    private static final String TAG = "ZepasaTex";

    public static final int TEX_CONCRETE = 0;
    public static final int TEX_BRICK = 1;
    public static final int TEX_RUST = 2;
    public static final int TEX_FROST = 3;
    public static final int TEX_FRAGILE = 4;
    public static final int TEX_CEMENT_WATER = 5;
    public static final int TEX_CHEM_LAKE = 6;
    public static final int TEX_GRASS = 7;
    public static final int TEX_SIGN_ZEPASA = 8;
    public static final int TEX_SIGN_LAB = 9;
    public static final int TEX_COMPUTER = 10;
    public static final int TEX_GOLD = 11;
    public static final int TEX_CREATURE = 12;
    public static final int TEX_POLICE = 13;
    public static final int TEX_SUBSOIL = 14;
    public static final int TEX_COUNT = 15;

    private static final String[] NAMES = {
            "concrete_dirty",
            "brick_factory",
            "rust_metal",
            "frost_pipe",
            "fragile_floor",
            "cement_water",
            "chem_lake",
            "grass_overgrown",
            "sign_zepasa",
            "sign_lab",
            "computer_rack",
            "gold_loot",
            "creature_skin",
            "police_uniform",
            "subsoil_concrete"
    };

    private final int[] glIds = new int[TEX_COUNT];

    public void loadAll(AssetManager assets) {
        GLES30.glGenTextures(TEX_COUNT, glIds, 0);
        for (int i = 0; i < TEX_COUNT; i++) {
            loadZpkm(assets, "textures/" + NAMES[i] + ".zpkm", glIds[i]);
        }
    }

    private void loadZpkm(AssetManager assets, String path, int texId) {
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_NEAREST);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);

        try (InputStream is = assets.open(path);
             DataInputStream dis = new DataInputStream(is)) {
            byte[] magic = new byte[4];
            dis.readFully(magic);
            if (magic[0] != 'Z' || magic[1] != 'P' || magic[2] != 'K' || magic[3] != 'M') {
                throw new IOException("Invalid ZPKM header: " + path);
            }
            // Little-endian uint16 w, h, levels
            int w0 = readU16LE(dis);
            int h0 = readU16LE(dis);
            int levels = readU16LE(dis);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_BASE_LEVEL, 0);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAX_LEVEL, Math.max(0, levels - 1));

            for (int lvl = 0; lvl < levels; lvl++) {
                int lw = readU16LE(dis);
                int lh = readU16LE(dis);
                int dataLen = readI32LE(dis);
                byte[] bytes = new byte[dataLen];
                dis.readFully(bytes);
                ByteBuffer bb = ByteBuffer.allocateDirect(dataLen).order(ByteOrder.nativeOrder());
                bb.put(bytes).position(0);
                GLES30.glCompressedTexImage2D(
                        GLES30.GL_TEXTURE_2D,
                        lvl,
                        GLES30.GL_COMPRESSED_RGB8_ETC2,
                        lw, lh, 0,
                        dataLen, bb);
            }
        } catch (IOException e) {
            Log.e(TAG, "Failed loading texture " + path, e);
            // Solid fallback 2x2 RGB8 texture
            ByteBuffer fb = ByteBuffer.allocateDirect(12).order(ByteOrder.nativeOrder());
            for (int k = 0; k < 12; k++) fb.put((byte) 128);
            fb.position(0);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAX_LEVEL, 0);
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGB8, 2, 2, 0,
                    GLES30.GL_RGB, GLES30.GL_UNSIGNED_BYTE, fb);
        }
    }

    private static int readU16LE(DataInputStream dis) throws IOException {
        int b0 = dis.readUnsignedByte();
        int b1 = dis.readUnsignedByte();
        return b0 | (b1 << 8);
    }

    private static int readI32LE(DataInputStream dis) throws IOException {
        int b0 = dis.readUnsignedByte();
        int b1 = dis.readUnsignedByte();
        int b2 = dis.readUnsignedByte();
        int b3 = dis.readUnsignedByte();
        return b0 | (b1 << 8) | (b2 << 16) | (b3 << 24);
    }

    public int get(int texIndex) {
        if (texIndex < 0 || texIndex >= TEX_COUNT) return glIds[0];
        return glIds[texIndex];
    }

    public void release() {
        GLES30.glDeleteTextures(TEX_COUNT, glIds, 0);
    }
}
