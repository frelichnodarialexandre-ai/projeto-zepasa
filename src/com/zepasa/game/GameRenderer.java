package com.zepasa.game;

import android.content.Context;
import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * OpenGL ES 3.0 Forward Renderer (v1.2.0) rendering 21 real downloaded CC0 3D models
 * (Quaternius & Scitizia glTF/GLB -> binary .zmesh) alongside 512x512 HD industrial textures:
 * - SWAT Police Officers, Punk Teammates, Angry Cobras, Velociraptor & T-Rex Dinosaurs
 * - Distinct sculpted 3D models for every Loot & Equipment item + First-Person Torch/Item Viewmodel
 * - Real 3D Getaway Van, Abandoned Sedans, Sci-Fi Containment Pods, Supercomputer Mainframes,
 *   Cryogenic N2 Tanks, Half-Submerged Barrels, and 3D Overgrown Bushes!
 */
public final class GameRenderer implements GLSurfaceView.Renderer {
    private final Context context;
    private final GameWorld world;
    private final GameSettings settings;

    private final ShaderProgram shader = new ShaderProgram();
    private final TextureManager textures = new TextureManager();
    private final ModelLibrary models = new ModelLibrary();

    // Offscreen FBO for 50% / 75% resolution scaling
    private int screenW = 1280, screenH = 720;
    private int fboId = 0, fboColorTex = 0, fboDepthRb = 0;
    private int fboW = 0, fboH = 0;
    private float appliedResScale = -1f;
    private int dummyVao = 0;

    // Matrices & lighting buffers
    private final float[] projM = new float[16];
    private final float[] viewM = new float[16];
    private final float[] vpM = new float[16];
    private final float[] modelM = new float[16];
    private final float[] mvpM = new float[16];
    private final float[] identityM = new float[16];
    private final float[] extraLightPos = new float[12];
    private final float[] extraLightCol = new float[12];

    // Cached per-frame lighting values shared between worldProg and modelProg
    private float curAmbR, curAmbG, curAmbB;
    private float curSkyR, curSkyG, curSkyB;
    private float curDirR, curDirG, curDirB;
    private float curFogR, curFogG, curFogB, curFogEnd;
    private float curCamX, curCamY, curCamZ;
    private float curFlashX, curFlashY, curFlashZ, curFlashDX, curFlashDY, curFlashDZ;
    private float curFlashR, curFlashG, curFlashB;
    private int curLightCount;

    private long lastFrameNs = 0L;
    private float smoothedFps = 60f;
    public volatile int displayedFps = 60;
    private Runnable onFrameCallback;

    public GameRenderer(Context context, GameWorld world, GameSettings settings) {
        this.context = context;
        this.world = world;
        this.settings = settings;
        Matrix.setIdentityM(identityM, 0);
    }

    public void setOnFrameCallback(Runnable cb) {
        this.onFrameCallback = cb;
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glDepthFunc(GLES30.GL_LEQUAL);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glCullFace(GLES30.GL_BACK);
        GLES30.glDisable(GLES30.GL_BLEND);

        shader.init();
        textures.loadAll(context.getAssets());
        world.map.uploadGpuMeshes();
        models.loadAll(context.getAssets());

        int[] vaos = new int[1];
        GLES30.glGenVertexArrays(1, vaos, 0);
        dummyVao = vaos[0];

        lastFrameNs = System.nanoTime();
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        screenW = Math.max(1, width);
        screenH = Math.max(1, height);
        float aspect = (float) screenW / (float) screenH;
        Matrix.perspectiveM(projM, 0, 68f, aspect, 0.10f, 68.0f);
        rebuildFboIfNeeded();
    }

    private void rebuildFboIfNeeded() {
        float scale = settings.resolutionScale;
        int tw = Math.max(160, Math.round(screenW * scale));
        int th = Math.max(90, Math.round(screenH * scale));
        if (Math.abs(scale - appliedResScale) < 0.01f && tw == fboW && th == fboH) return;
        appliedResScale = scale;

        destroyFbo();
        if (scale >= 0.99f) {
            fboW = screenW;
            fboH = screenH;
            return;
        }
        fboW = tw;
        fboH = th;

        int[] ids = new int[1];
        GLES30.glGenFramebuffers(1, ids, 0);
        fboId = ids[0];
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId);

        GLES30.glGenTextures(1, ids, 0);
        fboColorTex = ids[0];
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fboColorTex);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGB8, fboW, fboH, 0,
                GLES30.GL_RGB, GLES30.GL_UNSIGNED_BYTE, null);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, fboColorTex, 0);

        GLES30.glGenRenderbuffers(1, ids, 0);
        fboDepthRb = ids[0];
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, fboDepthRb);
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT24, fboW, fboH);
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT,
                GLES30.GL_RENDERBUFFER, fboDepthRb);

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
    }

    private void destroyFbo() {
        if (fboId != 0) { int[] a = {fboId}; GLES30.glDeleteFramebuffers(1, a, 0); fboId = 0; }
        if (fboColorTex != 0) { int[] a = {fboColorTex}; GLES30.glDeleteTextures(1, a, 0); fboColorTex = 0; }
        if (fboDepthRb != 0) { int[] a = {fboDepthRb}; GLES30.glDeleteRenderbuffers(1, a, 0); fboDepthRb = 0; }
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        long nowNs = System.nanoTime();
        float dt = (nowNs - lastFrameNs) / 1_000_000_000.0f;

        long targetNs = (settings.targetFps <= 30) ? 33_333_333L : 16_666_666L;
        long elapsed = nowNs - lastFrameNs;
        if (elapsed < targetNs - 1_500_000L) {
            try { Thread.sleep((targetNs - elapsed) / 1_000_000L); } catch (InterruptedException ignored) {}
            nowNs = System.nanoTime();
            dt = (nowNs - lastFrameNs) / 1_000_000_000.0f;
        }
        lastFrameNs = nowNs;
        if (dt > 0.001f) {
            smoothedFps = Math3D.lerp(smoothedFps, 1.0f / dt, 0.1f);
            displayedFps = Math.round(smoothedFps);
        }

        world.update(dt);
        rebuildFboIfNeeded();

        boolean useFbo = (fboId != 0 && settings.resolutionScale < 0.99f);
        if (useFbo) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId);
            GLES30.glViewport(0, 0, fboW, fboH);
        } else {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
            GLES30.glViewport(0, 0, screenW, screenH);
        }

        renderScene();

        if (useFbo) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
            GLES30.glViewport(0, 0, screenW, screenH);
            GLES30.glDisable(GLES30.GL_DEPTH_TEST);
            GLES30.glUseProgram(shader.blitProg);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, fboColorTex);
            GLES30.glUniform1i(shader.blitTex, 0);
            GLES30.glBindVertexArray(dummyVao);
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3);
            GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        }

        if (onFrameCallback != null) onFrameCallback.run();
    }

    private void renderScene() {
        GameWorld.PlayerState lp = world.localPlayer();

        float yaw, pitch;
        int camSector;
        boolean spectator = (lp.status != GameWorld.STATUS_ALIVE && world.matchActive);
        if (spectator) {
            FactoryMap.SecurityCamera cam = world.map.cctvCameras.get(lp.spectatorCamIndex % world.map.cctvCameras.size());
            curCamX = cam.x; curCamY = cam.y; curCamZ = cam.z;
            yaw = cam.yawDeg + (float) Math.sin(world.worldTime * 0.45f) * 16f;
            pitch = cam.pitchDeg;
            camSector = cam.sector;
        } else if (!world.matchActive) {
            curCamX = (float) Math.sin(world.worldTime * 0.20f) * 10.0f;
            curCamY = 3.8f;
            curCamZ = 27.0f;
            yaw = 180f - (float) Math.sin(world.worldTime * 0.20f) * 20f;
            pitch = 8f;
            camSector = FactoryMap.SECTOR_GROUND;
        } else {
            curCamX = lp.x;
            curCamY = lp.y + lp.getEyeHeight();
            curCamZ = lp.z;
            float spd = (float) Math.sqrt(lp.vx * lp.vx + lp.vz * lp.vz);
            if (lp.onGround && spd > 0.4f) {
                curCamY += (float) Math.sin(world.worldTime * (lp.sprinting ? 13f : 9f)) * 0.045f;
            }
            if (world.screenShake > 0.01f) {
                curCamX += (float) Math.sin(world.worldTime * 55f) * world.screenShake * 0.12f;
                curCamY += (float) Math.cos(world.worldTime * 48f) * world.screenShake * 0.12f;
            }
            yaw = lp.yawDeg;
            pitch = lp.pitchDeg;
            camSector = lp.getSector();
        }

        float yr = yaw * Math3D.DEG2RAD;
        float pr = pitch * Math3D.DEG2RAD;
        float dirX = (float) (Math.sin(yr) * Math.cos(pr));
        float dirY = (float) Math.sin(pr);
        float dirZ = (float) (Math.cos(yr) * Math.cos(pr));

        Matrix.setLookAtM(viewM, 0, curCamX, curCamY, curCamZ, curCamX + dirX, curCamY + dirY, curCamZ + dirZ, 0f, 1f, 0f);
        Matrix.multiplyMM(vpM, 0, projM, 0, viewM, 0);

        float flickerMul = (world.floorPowerFlicker > 0f && ((int) (world.worldTime * 22f) % 3 == 0)) ? 0.35f : 1.0f;

        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            curFogR = 0.03f; curFogG = 0.045f; curFogB = 0.038f;
            curAmbR = 0.10f * flickerMul; curAmbG = 0.12f * flickerMul; curAmbB = 0.105f * flickerMul;
            curSkyR = 0.15f * flickerMul; curSkyG = 0.20f * flickerMul; curSkyB = 0.16f * flickerMul;
            curDirR = 0.12f; curDirG = 0.16f; curDirB = 0.12f;
        } else if (camSector == FactoryMap.SECTOR_UPPER) {
            curFogR = 0.24f; curFogG = 0.28f; curFogB = 0.31f;
            curAmbR = 0.25f * flickerMul; curAmbG = 0.26f * flickerMul; curAmbB = 0.28f * flickerMul;
            curSkyR = 0.38f * flickerMul; curSkyG = 0.44f * flickerMul; curSkyB = 0.50f * flickerMul;
            curDirR = 0.40f; curDirG = 0.38f; curDirB = 0.36f;
        } else {
            curFogR = 0.46f; curFogG = 0.50f; curFogB = 0.50f;
            curAmbR = 0.40f * flickerMul; curAmbG = 0.42f * flickerMul; curAmbB = 0.38f * flickerMul;
            curSkyR = 0.64f * flickerMul; curSkyG = 0.68f * flickerMul; curSkyB = 0.70f * flickerMul;
            curDirR = 0.74f; curDirG = 0.70f; curDirB = 0.62f;
        }
        curFogEnd = settings.getFogEndDistance(camSector) + 5.0f;

        if (!spectator && world.matchActive && lp.hasFlashlight && lp.flashlightOn) {
            curFlashX = curCamX; curFlashY = curCamY - 0.1f; curFlashZ = curCamZ;
            curFlashDX = dirX; curFlashDY = dirY; curFlashDZ = dirZ;
            curFlashR = 1.28f; curFlashG = 1.20f; curFlashB = 1.04f;
        } else {
            curFlashR = 0f; curFlashG = 0f; curFlashB = 0f;
        }

        int maxLights = settings.getMaxExtraLights();
        curLightCount = 0;
        for (FactoryMap.PointLight pl : world.map.staticLights) {
            if (pl.sector != camSector || curLightCount >= maxLights) continue;
            float f = pl.flickersOnPowerDraw ? flickerMul : 1.0f;
            extraLightPos[curLightCount * 3] = pl.x;
            extraLightPos[curLightCount * 3 + 1] = pl.y;
            extraLightPos[curLightCount * 3 + 2] = pl.z;
            extraLightCol[curLightCount * 3] = pl.r * f;
            extraLightCol[curLightCount * 3 + 1] = pl.g * f;
            extraLightCol[curLightCount * 3 + 2] = pl.b * f;
            curLightCount++;
        }
        if (camSector == FactoryMap.SECTOR_SUBSOIL && curLightCount < maxLights) {
            for (FactoryMap.DripZone dz : world.map.dripZones) {
                if (dz.sparkFlash > 0.1f && curLightCount < maxLights) {
                    extraLightPos[curLightCount * 3] = dz.x;
                    extraLightPos[curLightCount * 3 + 1] = dz.floorY + 1.2f;
                    extraLightPos[curLightCount * 3 + 2] = dz.z;
                    extraLightCol[curLightCount * 3] = 1.6f * dz.sparkFlash;
                    extraLightCol[curLightCount * 3 + 1] = 1.4f * dz.sparkFlash;
                    extraLightCol[curLightCount * 3 + 2] = 0.6f * dz.sparkFlash;
                    curLightCount++;
                }
            }
        }

        GLES30.glClearColor(curFogR, curFogG, curFogB, 1.0f);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);

        // === 0. SKY DOME ===
        if (camSector == FactoryMap.SECTOR_GROUND && models.skyDomeMesh != null) {
            GLES30.glDepthMask(false);
            GLES30.glDisable(GLES30.GL_CULL_FACE);
            GLES30.glUseProgram(shader.skyProg);
            Math3D.buildModelMatrix(modelM, curCamX, curCamY - 2f, curCamZ, 0f, 1f, 1f, 1f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.skyMVP, 1, false, mvpM, 0);
            GLES30.glUniform3f(shader.skyHorizon, 0.54f, 0.58f, 0.58f);
            GLES30.glUniform3f(shader.skyZenith, 0.28f, 0.34f, 0.40f);
            models.skyDomeMesh.draw();
            GLES30.glEnable(GLES30.GL_CULL_FACE);
            GLES30.glDepthMask(true);
        }

        // === 1. TEXTURED STATIC ARCHITECTURE + WATER + SLABS + RUBBLE ===
        setupWorldShader();
        drawStaticSector(camSector);
        if (curCamY > 2.2f && curCamY < 5.5f) {
            drawStaticSector(camSector == FactoryMap.SECTOR_GROUND ? FactoryMap.SECTOR_UPPER : FactoryMap.SECTOR_GROUND);
        } else if (curCamY < -1.0f && curCamY > -5.5f) {
            drawStaticSector(camSector == FactoryMap.SECTOR_GROUND ? FactoryMap.SECTOR_SUBSOIL : FactoryMap.SECTOR_GROUND);
        }

        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            GLES30.glDisable(GLES30.GL_BLEND);
            GLES30.glUniformMatrix4fv(shader.uModel, 1, false, identityM, 0);
            GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, vpM, 0);
            GLES30.glUniform3f(shader.uTint, 1f, 1f, 1f);
            if (world.map.cementWaterMesh != null) {
                GLES30.glUniform1f(shader.uSpecPower, 0.35f);
                GLES30.glUniform1f(shader.uWaterWave, 1.0f);
                GLES30.glUniform2f(shader.uUvOffset, world.worldTime * 0.015f, world.worldTime * 0.011f);
                bindTex(TextureManager.TEX_CEMENT_WATER);
                world.map.cementWaterMesh.draw();
            }
            if (world.map.chemLakeMesh != null) {
                GLES30.glUniform1f(shader.uSpecPower, 0.65f);
                GLES30.glUniform1f(shader.uWaterWave, 2.0f);
                GLES30.glUniform2f(shader.uUvOffset, -world.worldTime * 0.022f, world.worldTime * 0.018f);
                bindTex(TextureManager.TEX_CHEM_LAKE);
                world.map.chemLakeMesh.draw();
            }
            GLES30.glUniform1f(shader.uWaterWave, 0f);
            GLES30.glUniform2f(shader.uUvOffset, 0f, 0f);
        }

        // Fragile Slabs & Collapsed Boulders (textured)
        if (camSector == FactoryMap.SECTOR_UPPER || camSector == FactoryMap.SECTOR_GROUND) {
            GLES30.glUniform1f(shader.uSpecPower, 0.12f);
            bindTex(TextureManager.TEX_FRAGILE);
            for (FactoryMap.FragileSlab slab : world.map.fragileSlabs) {
                if (slab.collapsed) continue;
                float shakeY = (slab.warningStage == 2) ? ((float) Math.sin(world.worldTime * 45f) * 0.04f) : 0f;
                Math3D.buildModelMatrix(modelM, slab.minX, slab.y + shakeY, slab.minZ, 0f,
                        slab.maxX - slab.minX, 1f, slab.maxZ - slab.minZ);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
                if (slab.warningStage == 2) GLES30.glUniform3f(shader.uTint, 1.35f, 0.58f, 0.48f);
                else if (slab.nearNitrogen) GLES30.glUniform3f(shader.uTint, 0.80f, 0.94f, 1.18f);
                else GLES30.glUniform3f(shader.uTint, 1f, 1f, 1f);
                models.slabMesh.draw();
            }
        }
        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            GLES30.glUniform1f(shader.uSpecPower, 0.18f);
            bindTex(TextureManager.TEX_SUBSOIL);
            GLES30.glUniform3f(shader.uTint, 0.88f, 0.85f, 0.82f);
            for (FactoryMap.CollapseZone cz : world.map.collapseZones) {
                if (!cz.collapsed) continue;
                Math3D.buildModelMatrix(modelM, cz.cx, cz.y, cz.cz, 0f, 1f, 1f, 1f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
                models.boulderMesh.draw();
            }
        }

        // === 2. ALL 21 REAL DOWNLOADED CC0 3D MODELS (Quaternius & Scitizia!) ===
        setupModelShader();
        drawReal3DModels(camSector);

        // === 3. ADDITIVE FX (Police flashlight cones, Drips, Mist, Sparks, Beacons) ===
        drawAdditiveFX(camSector);

        // === 4. FIRST-PERSON VIEWMODEL (Real Quaternius 3D Flashlight & Loot in hand!) ===
        if (!spectator && world.matchActive && lp.status == GameWorld.STATUS_ALIVE) {
            drawFirstPersonViewmodel(lp);
        }
    }

    private void setupWorldShader() {
        GLES30.glUseProgram(shader.worldProg);
        GLES30.glUniform3f(shader.uAmbient, curAmbR, curAmbG, curAmbB);
        GLES30.glUniform3f(shader.uSkyBounce, curSkyR, curSkyG, curSkyB);
        GLES30.glUniform3f(shader.uDirLightDir, 0.38f, 0.82f, 0.44f);
        GLES30.glUniform3f(shader.uDirLightColor, curDirR, curDirG, curDirB);
        GLES30.glUniform3f(shader.uFogColor, curFogR, curFogG, curFogB);
        GLES30.glUniform1f(shader.uFogStart, 4.0f);
        GLES30.glUniform1f(shader.uFogEnd, curFogEnd);
        GLES30.glUniform3f(shader.uCamPos, curCamX, curCamY, curCamZ);
        GLES30.glUniform1f(shader.uTime, world.worldTime);
        GLES30.glUniform1i(shader.uTex, 0);
        GLES30.glUniform3f(shader.uFlashPos, curFlashX, curFlashY, curFlashZ);
        GLES30.glUniform3f(shader.uFlashDir, curFlashDX, curFlashDY, curFlashDZ);
        GLES30.glUniform3f(shader.uFlashColor, curFlashR, curFlashG, curFlashB);
        GLES30.glUniform1i(shader.uExtraLightCount, curLightCount);
        GLES30.glUniform3fv(shader.uExtraLightPos, 4, extraLightPos, 0);
        GLES30.glUniform3fv(shader.uExtraLightColor, 4, extraLightCol, 0);
    }

    private void setupModelShader() {
        GLES30.glUseProgram(shader.modelProg);
        GLES30.glUniform3f(shader.mAmbient, curAmbR, curAmbG, curAmbB);
        GLES30.glUniform3f(shader.mSkyBounce, curSkyR, curSkyG, curSkyB);
        GLES30.glUniform3f(shader.mDirLightDir, 0.38f, 0.82f, 0.44f);
        GLES30.glUniform3f(shader.mDirLightColor, curDirR, curDirG, curDirB);
        GLES30.glUniform3f(shader.mFogColor, curFogR, curFogG, curFogB);
        GLES30.glUniform1f(shader.mFogStart, 4.0f);
        GLES30.glUniform1f(shader.mFogEnd, curFogEnd);
        GLES30.glUniform3f(shader.mCamPos, curCamX, curCamY, curCamZ);
        GLES30.glUniform3f(shader.mFlashPos, curFlashX, curFlashY, curFlashZ);
        GLES30.glUniform3f(shader.mFlashDir, curFlashDX, curFlashDY, curFlashDZ);
        GLES30.glUniform3f(shader.mFlashColor, curFlashR, curFlashG, curFlashB);
        GLES30.glUniform1i(shader.mExtraLightCount, curLightCount);
        GLES30.glUniform3fv(shader.mExtraLightPos, 4, extraLightPos, 0);
        GLES30.glUniform3fv(shader.mExtraLightColor, 4, extraLightCol, 0);
    }

    private void drawStaticSector(int sector) {
        GLES30.glUniformMatrix4fv(shader.uModel, 1, false, identityM, 0);
        GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, vpM, 0);
        GLES30.glUniform2f(shader.uUvOffset, 0f, 0f);
        GLES30.glUniform3f(shader.uTint, 1f, 1f, 1f);
        GLES30.glUniform1f(shader.uWaterWave, 0f);

        GpuMesh[] batch = world.map.sectorMeshes[sector];
        for (int t = 0; t < TextureManager.TEX_COUNT; t++) {
            if (batch[t] != null) {
                float spec = (t == TextureManager.TEX_FROST || t == TextureManager.TEX_GOLD) ? 0.55f
                        : ((t == TextureManager.TEX_SUBSOIL || t == TextureManager.TEX_RUST) ? 0.22f : 0.04f);
                GLES30.glUniform1f(shader.uSpecPower, spec);
                bindTex(t);
                batch[t].draw();
            }
        }
    }

    private void drawZMesh(GpuMesh mesh, float x, float y, float z, float yawDeg, float sx, float sy, float sz,
                           float r, float g, float b, float spec) {
        if (mesh == null) return;
        Math3D.buildModelMatrix(modelM, x, y, z, yawDeg, sx, sy, sz);
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
        GLES30.glUniformMatrix4fv(shader.mModel, 1, false, modelM, 0);
        GLES30.glUniformMatrix4fv(shader.mMVP, 1, false, mvpM, 0);
        GLES30.glUniform3f(shader.mTint, r, g, b);
        GLES30.glUniform1f(shader.mSpecPower, spec);
        mesh.draw();
    }

    private void drawReal3DModels(int camSector) {
        // 1. Sector-specific real 3D Vehicles, Foliage, Tanks, Barrels & Pods
        if (camSector == FactoryMap.SECTOR_GROUND) {
            // Real 3D Scitizia Extraction Van & 2 Abandoned Sedans in the Yard!
            drawZMesh(models.van, 0.0f, FactoryMap.Y_GROUND, 25.4f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 0.35f);
            drawZMesh(models.car, -13.5f, FactoryMap.Y_GROUND, 21.0f, 18f, 1f, 1f, 1f, 0.95f, 0.82f, 0.72f, 0.25f);
            drawZMesh(models.car, 13.0f, FactoryMap.Y_GROUND, 21.5f, -155f, 1f, 1f, 1f, 0.88f, 0.78f, 0.70f, 0.25f);

            // Real 3D Quaternius Overgrown Bushes across tall grass patches (swaying when player runs!)
            for (int i = 0; i < world.map.grassPatches.size(); i++) {
                FactoryMap.GrassPatch gp = world.map.grassPatches.get(i);
                float sway = gp.swayAmount * (float) Math.sin(world.worldTime * 18f + i) * 8f;
                drawZMesh(models.bush, gp.cx, gp.y, gp.cz, i * 47f + sway, 1.1f, 1.0f, 1.1f, 1f, 1f, 1f, 0.05f);
                drawZMesh(models.bush, gp.cx + 1.1f, gp.y, gp.cz - 0.9f, i * 95f - sway, 0.85f, 0.9f, 0.85f, 0.92f, 1.0f, 0.88f, 0.05f);
            }
        } else if (camSector == FactoryMap.SECTOR_UPPER) {
            // Real 3D Cryogenic N2 Tanks in Nitrogen Division!
            drawZMesh(models.n2Tank, -11.5f, FactoryMap.Y_UPPER, -21.5f, 0f, 1f, 1f, 1f, 0.88f, 1.0f, 1.15f, 0.50f);
            drawZMesh(models.n2Tank, 11.5f, FactoryMap.Y_UPPER, -21.5f, 180f, 1f, 1f, 1f, 0.88f, 1.0f, 1.15f, 0.50f);
            drawZMesh(models.barrel, -18.5f, FactoryMap.Y_UPPER, 8.5f, 20f, 1f, 1f, 1f, 1f, 1f, 1f, 0.25f);
            drawZMesh(models.barrel, 19.5f, FactoryMap.Y_UPPER, -9.5f, 65f, 1f, 1f, 1f, 1f, 1f, 1f, 0.25f);
        } else if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            // Real 3D Sci-Fi Containment Vacuum Pods in Subsoil Lab!
            for (FactoryMap.VacuumChamber vc : world.map.vacuumChambers) {
                drawZMesh(models.vacuumPod, vc.x, vc.y, vc.z, 90f,
                        1f, vc.sealed ? 1f : 0.35f, 1f,
                        vc.sealed ? 0.9f : 0.45f, vc.sealed ? 1.15f : 0.48f, vc.sealed ? 1.25f : 0.52f, 0.60f);
            }
            // Real 3D Half-Submerged Industrial Barrels in Água-Cimento & Chemical Lake (Reference Photo 1!)
            drawZMesh(models.barrel, -6.5f, FactoryMap.Y_SUBSOIL - 0.52f, -1.8f, 35f, 1.15f, 1.15f, 1.15f, 0.95f, 0.85f, 0.78f, 0.35f);
            drawZMesh(models.barrel, -1.5f, FactoryMap.Y_SUBSOIL - 0.45f, 3.2f, 110f, 1.10f, 1.10f, 1.10f, 0.90f, 0.82f, 0.75f, 0.35f);
            drawZMesh(models.barrel, 16.5f, FactoryMap.Y_SUBSOIL - 0.48f, -4.0f, 210f, 1.15f, 1.15f, 1.15f, 0.82f, 0.95f, 0.72f, 0.35f);
            drawZMesh(models.barrel, 9.2f, FactoryMap.Y_SUBSOIL - 0.48f, 5.2f, 75f, 1.10f, 1.10f, 1.10f, 0.82f, 0.95f, 0.72f, 0.35f);
        }

        // 2. Real 3D Preserved Supercomputer Mainframe Terminals
        for (FactoryMap.ComputerTerminal ct : world.map.terminals) {
            if (ct.sector != camSector) continue;
            float r = ct.damagedByWater ? 0.55f : (ct.poweredOn ? 0.88f : 1.0f);
            float g = ct.damagedByWater ? 0.46f : (ct.poweredOn ? 1.32f : 1.0f);
            float b = ct.damagedByWater ? 0.44f : (ct.poweredOn ? 0.95f : 1.0f);
            drawZMesh(models.terminalLarge, ct.x, ct.y, ct.z, 0f, 1f, 1f, 1f, r, g, b, 0.35f);
        }

        // 3. Real 3D Models for EVERY Loot & Equipment Item!
        for (LootItem it : world.lootItems) {
            if (it.extracted || it.sunk || it.sector != camSector) continue;
            if (it.pickedUp && it.carrierId == world.localPlayerId && world.localPlayer().status == GameWorld.STATUS_ALIVE) continue;
            GpuMesh mesh = models.getLootMesh(it.type);
            float bob = it.pickedUp ? 0f : (float) Math.sin(world.worldTime * 2.4f + it.id) * 0.035f;
            float rot = it.pickedUp ? 0f : (world.worldTime * 30f + it.id * 45f);
            float spec = (it.type == LootItem.TYPE_RELOGIO_OURO || it.type == LootItem.TYPE_NUCLEO_VACUO) ? 0.80f : 0.30f;
            float tr = 1f, tg = 1f, tb = 1f;
            if (it.type == LootItem.TYPE_RELOGIO_OURO && it.alarmTimer > 0f) {
                tr = 1.45f + 0.45f * (float) Math.sin(world.worldTime * 24f);
            }
            drawZMesh(mesh, it.x, it.y + bob, it.z, rot, 1.15f, 1.15f, 1.15f, tr, tg, tb, spec);
        }

        // 4. Real 3D Quaternius Enemies (SWAT Police, Angry Cobras, Velociraptor & T-Rex!)
        for (GameWorld.EnemyState e : world.enemies) {
            if (e.homeSector != camSector) continue;
            float walkBob = (e.aiState == GameWorld.AI_FROZEN) ? 0f : Math.abs((float) Math.sin(e.animPhase * 1.6f)) * 0.09f;
            float swayYaw = (e.aiState == GameWorld.AI_FROZEN) ? 0f : (float) Math.sin(e.animPhase * 1.6f) * 6.5f;

            if (e.kind == GameWorld.ENEMY_POLICE) {
                float r = (e.aiState == GameWorld.AI_CHASE) ? 1.22f : 1.0f;
                drawZMesh(models.police, e.x, e.y + walkBob, e.z, e.yawDeg + swayYaw, 1f, 1f, 1f, r, 1f, 1.05f, 0.32f);
            } else if (e.kind == GameWorld.ENEMY_SNAKE) {
                if (e.aiState == GameWorld.AI_FROZEN) {
                    drawZMesh(models.snake, e.x, e.y, e.z, e.yawDeg, 1.1f, 1.1f, 1.1f, 0.58f, 0.92f, 1.42f, 0.65f);
                } else {
                    drawZMesh(models.snake, e.x, e.y, e.z, e.yawDeg + swayYaw * 2.2f, 1.1f, 1.1f, 1.1f, 1.05f, 1.0f, 0.85f, 0.40f);
                }
            } else {
                // Enemy #20 = Irradiated Velociraptor, Enemy #21 = Giant Irradiated T-Rex Boss!
                GpuMesh dino = (e.id % 2 == 0) ? models.creature : models.creatureBoss;
                drawZMesh(dino, e.x, e.y + walkBob * 1.4f, e.z, e.yawDeg + swayYaw, 1f, 1f, 1f, 0.95f, 1.22f, 0.85f, 0.45f);
            }
        }

        // 5. Real 3D Quaternius Multiplayer Teammates (Punk.glb!)
        for (GameWorld.PlayerState p : world.players) {
            if (!p.active || p.id == world.localPlayerId || p.status != GameWorld.STATUS_ALIVE) continue;
            if (p.getSector() != camSector) continue;
            drawZMesh(models.teammate, p.x, p.y, p.z, p.yawDeg, 1f, p.crouching ? 0.68f : 1f, 1f, 1f, 1f, 1f, 0.25f);
        }
    }

    /** First-Person Viewmodel using real Quaternius 3D Flashlight & Held Loot/Geiger models! */
    private void drawFirstPersonViewmodel(GameWorld.PlayerState lp) {
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT);
        setupModelShader();
        GLES30.glUniform1f(shader.mFogStart, 50f);
        GLES30.glUniform1f(shader.mFogEnd, 100f);
        GLES30.glUniform3f(shader.mAmbient, 0.52f, 0.54f, 0.52f);
        GLES30.glUniform3f(shader.mSkyBounce, 0.72f, 0.74f, 0.72f);

        float spd = (float) Math.sqrt(lp.vx * lp.vx + lp.vz * lp.vz);
        float swayX = (lp.onGround && spd > 0.3f) ? (float) Math.cos(world.worldTime * 8.0f) * 0.016f : 0f;
        float swayY = (lp.onGround && spd > 0.3f) ? (float) Math.sin(world.worldTime * 16.0f) * 0.012f : 0f;

        if (lp.hasFlashlight && models.eqFlashlight != null) {
            Matrix.setIdentityM(modelM, 0);
            Matrix.translateM(modelM, 0, 0.27f + swayX, -0.25f + swayY, -0.46f);
            Matrix.rotateM(modelM, 0, -76f, 1f, 0f, 0f); // Tilt vertical Torch.glb forward!
            Matrix.rotateM(modelM, 0, -8f, 0f, 0f, 1f);
            Matrix.scaleM(modelM, 0, 0.78f, 0.78f, 0.78f);
            Matrix.multiplyMM(mvpM, 0, projM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.mModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.mMVP, 1, false, mvpM, 0);
            GLES30.glUniform3f(shader.mTint, lp.flashlightOn ? 1.25f : 0.75f, lp.flashlightOn ? 1.25f : 0.75f, lp.flashlightOn ? 1.15f : 0.78f);
            GLES30.glUniform1f(shader.mSpecPower, 0.55f);
            models.eqFlashlight.draw();
        }

        LootItem held = lp.heldItemId >= 0 ? world.findLoot(lp.heldItemId) : null;
        if (held != null) {
            GpuMesh hm = models.getLootMesh(held.type);
            if (hm != null) {
                Matrix.setIdentityM(modelM, 0);
                Matrix.translateM(modelM, 0, -0.30f - swayX, -0.34f + swayY, -0.58f);
                Matrix.rotateM(modelM, 0, 26f, 0f, 1f, 0f);
                Matrix.scaleM(modelM, 0, 0.42f, 0.42f, 0.42f);
                Matrix.multiplyMM(mvpM, 0, projM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.mModel, 1, false, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.mMVP, 1, false, mvpM, 0);
                GLES30.glUniform3f(shader.mTint, 1.1f, 1.1f, 1.1f);
                GLES30.glUniform1f(shader.mSpecPower, 0.45f);
                hm.draw();
            }
        } else if (lp.hasGeiger && lp.geigerOn && models.eqGeiger != null) {
            Matrix.setIdentityM(modelM, 0);
            Matrix.translateM(modelM, 0, -0.28f - swayX, -0.30f + swayY, -0.50f);
            Matrix.rotateM(modelM, 0, 24f, 0f, 1f, 0f);
            Matrix.scaleM(modelM, 0, 0.65f, 0.65f, 0.65f);
            Matrix.multiplyMM(mvpM, 0, projM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.mModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.mMVP, 1, false, mvpM, 0);
            GLES30.glUniform3f(shader.mTint, 1.2f, 1.15f, 0.9f);
            GLES30.glUniform1f(shader.mSpecPower, 0.45f);
            models.eqGeiger.draw();
        }
    }

    private void drawAdditiveFX(int camSector) {
        GLES30.glUseProgram(shader.fxProg);
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE);
        GLES30.glDepthMask(false);
        GLES30.glDisable(GLES30.GL_CULL_FACE);

        // 1. Police flashlight cones
        for (GameWorld.EnemyState e : world.enemies) {
            if (e.kind == GameWorld.ENEMY_POLICE && camSector == FactoryMap.SECTOR_GROUND) {
                Math3D.buildModelMatrix(modelM, e.x, e.y + 1.28f, e.z, e.yawDeg + 180f, 1f, 1f, 1f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                GLES30.glUniform4f(shader.fxColor,
                        e.aiState == GameWorld.AI_CHASE ? 0.42f : 0.24f,
                        e.aiState == GameWorld.AI_CHASE ? 0.12f : 0.23f,
                        e.aiState == GameWorld.AI_CHASE ? 0.10f : 0.16f, 0.28f);
                models.coneMesh.draw();
            }
        }

        // 2. Teammate flashlight cones
        for (GameWorld.PlayerState p : world.players) {
            if (!p.active || p.id == world.localPlayerId || p.status != GameWorld.STATUS_ALIVE || !p.flashlightOn) continue;
            if (p.getSector() != camSector) continue;
            Math3D.buildModelMatrix(modelM, p.x, p.y + p.getEyeHeight() - 0.1f, p.z, p.yawDeg + 180f, 0.8f, 0.8f, 0.8f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
            GLES30.glUniform4f(shader.fxColor, 0.24f, 0.24f, 0.18f, 0.24f);
            models.coneMesh.draw();
        }

        // 3. Subsoil ceiling drips
        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            for (FactoryMap.DripZone dz : world.map.dripZones) {
                Math3D.buildModelMatrix(modelM, dz.x, dz.dropY, dz.z, 0f, 0.08f, 0.28f, 0.08f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                GLES30.glUniform4f(shader.fxColor, 0.55f, 0.78f, 0.85f, 0.80f);
                models.particleMesh.draw();
            }
        }

        // 4. Vault radar beacons
        if (world.vaultMapRevealed) {
            for (LootItem it : world.lootItems) {
                if (it.extracted || it.pickedUp || it.sunk || it.sector != camSector) continue;
                if (it.type == LootItem.TYPE_RELOGIO_OURO || it.type == LootItem.TYPE_FOSSIL_RARO || it.type == LootItem.TYPE_NUCLEO_VACUO) {
                    Math3D.buildModelMatrix(modelM, it.x, it.y + 1.2f, it.z, world.worldTime * 60f, 0.14f, 1.8f, 0.14f);
                    Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                    GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                    GLES30.glUniform4f(shader.fxColor, 0.88f, 0.72f, 0.14f, 0.48f);
                    models.particleMesh.draw();
                }
            }
        }

        // 5. Particles
        for (GameWorld.Particle pt : world.particles) {
            if (!pt.active || pt.sector != camSector) continue;
            float fade = 1f - (pt.life / pt.maxLife);
            Math3D.buildModelMatrix(modelM, pt.x, pt.y, pt.z, 0f, pt.size, pt.size, pt.size);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
            GLES30.glUniform4f(shader.fxColor, pt.r, pt.g, pt.b, pt.a * fade);
            models.particleMesh.draw();
        }

        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glDepthMask(true);
        GLES30.glDisable(GLES30.GL_BLEND);
    }

    private void bindTex(int texIndex) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.get(texIndex));
    }

    public void release() {
        destroyFbo();
        world.map.releaseGpuMeshes();
        models.release();
        textures.release();
        shader.release();
    }
}
