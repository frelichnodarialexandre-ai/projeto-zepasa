package com.zepasa.game;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLES30;
import android.opengl.GLUtils;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;

/**
 * Loads all 17 crisp 512x512 photographic/industrial Diffuse textures AND
 * all 17 matching 256x256 Tangent-Space Normal Maps (*_nrm.png) with GPU mipmaps
 * and 4x anisotropic filtering for photorealistic normal-mapped flashlight shading!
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
    public static final int TEX_FOSSIL = 15;
    public static final int TEX_WINDOW_WALL = 16;
    public static final int TEX_COUNT = 17;

    private static final String[] NAMES = {
            "concrete_dirty", "brick_factory", "rust_metal", "frost_pipe",
            "fragile_floor", "cement_water", "chem_lake", "grass_overgrown",
            "sign_zepasa", "sign_lab", "computer_rack", "gold_loot",
            "creature_skin", "police_uniform", "subsoil_concrete",
            "fossil_stone", "window_wall"
    };

    private static final int GL_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FE;
    private final int[] glIds = new int[TEX_COUNT];
    private final int[] nrmIds = new int[TEX_COUNT];

    public void loadAll(AssetManager assets) {
        GLES30.glGenTextures(TEX_COUNT, glIds, 0);
        GLES30.glGenTextures(TEX_COUNT, nrmIds, 0);
        String exts = GLES30.glGetString(GLES30.GL_EXTENSIONS);
        boolean hasAniso = exts != null && exts.contains("GL_EXT_texture_filter_anisotropic");

        BitmapFactory.Options diffOpts = new BitmapFactory.Options();
        diffOpts.inScaled = false;
        diffOpts.inPreferredConfig = Bitmap.Config.RGB_565;

        BitmapFactory.Options nrmOpts = new BitmapFactory.Options();
        nrmOpts.inScaled = false;
        nrmOpts.inPreferredConfig = Bitmap.Config.ARGB_8888; // Full 8-bit tangent-space normal precision!

        for (int i = 0; i < TEX_COUNT; i++) {
            loadPng(assets, "textures/" + NAMES[i] + ".png", glIds[i], diffOpts, hasAniso);
            loadPng(assets, "textures/" + NAMES[i] + "_nrm.png", nrmIds[i], nrmOpts, hasAniso);
        }
    }

    private void loadPng(AssetManager assets, String path, int texId, BitmapFactory.Options opts, boolean hasAniso) {
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        if (hasAniso) {
            GLES30.glTexParameterf(GLES30.GL_TEXTURE_2D, GL_TEXTURE_MAX_ANISOTROPY_EXT, 4.0f);
        }

        try (InputStream is = assets.open(path)) {
            Bitmap bmp = BitmapFactory.decodeStream(is, null, opts);
            if (bmp != null) {
                GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0);
                GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D);
                bmp.recycle();
            }
        } catch (IOException e) {
            Log.e(TAG, "Failed loading PNG " + path, e);
        }
    }

    public int get(int texIndex) {
        if (texIndex < 0 || texIndex >= TEX_COUNT) return glIds[0];
        return glIds[texIndex];
    }

    public int getNormal(int texIndex) {
        if (texIndex < 0 || texIndex >= TEX_COUNT) return nrmIds[0];
        return nrmIds[texIndex];
    }

    public void release() {
        GLES30.glDeleteTextures(TEX_COUNT, glIds, 0);
        GLES30.glDeleteTextures(TEX_COUNT, nrmIds, 0);
    }
}
