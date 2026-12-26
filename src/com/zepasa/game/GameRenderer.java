package com.zepasa.game;

import android.content.Context;
import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Ultra-Realistic Mobile OpenGL ES 3.0 Renderer (v2.0.0):
 * - 17 photographic 512px diffuse textures + 17 Tangent-Space Normal Maps + ACES Filmic PBR
 * - 5 Real Skeletally-Animated GPU Morph Characters (.zanim): Police SWAT, Teammate, Cobra, Velociraptor, T-Rex
 * - 32 Real Downloaded Static CC0 3D Props, Vehicles, Loot & Equipment (.zmesh)
 * - Soft Ground Contact Shadows under every character/vehicle/prop + Volumetric Daylight Sunbeams
 * - Dynamic FBO Resolution Scaling (50%/75%/100%) + 30/60 FPS cap + Aggressive Sector Occlusion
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

    // Matrices & lighting buffers (zero per-frame allocations)
    private final float[] projM = new float[16];
    private final float[] viewM = new float[16];
    private final float[] vpM = new float[16];
    private final float[] modelM = new float[16];
    private final float[] mvpM = new float[16];
    private final float[] identityM = new float[16];
    private final float[] extraLightPos = new float[12];
    private final float[] extraLightCol = new float[12];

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
        Matrix.perspectiveM(projM, 0, 68f, aspect, 0.10f, 70.0f);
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
            curCamX = (float) Math.sin(world.worldTime * 0.18f) * 11.0f;
            curCamY = 3.6f;
            curCamZ = 27.2f;
            yaw = 180f - (float) Math.sin(world.worldTime * 0.18f) * 22f;
            pitch = 9f;
            camSector = FactoryMap.SECTOR_GROUND;
        } else {
            curCamX = lp.x;
            curCamY = lp.y + lp.getEyeHeight();
            curCamZ = lp.z;
            float spd = (float) Math.sqrt(lp.vx * lp.vx + lp.vz * lp.vz);
            if (lp.onGround && spd > 0.4f) {
                curCamY += (float) Math.sin(world.worldTime * (lp.sprinting ? 13f : 9f)) * 0.048f;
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

        float flickerMul = (world.floorPowerFlicker > 0f && ((int) (world.worldTime * 22f) % 3 == 0)) ? 0.32f : 1.0f;

        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            curFogR = 0.025f; curFogG = 0.038f; curFogB = 0.032f;
            curAmbR = 0.09f * flickerMul; curAmbG = 0.11f * flickerMul; curAmbB = 0.095f * flickerMul;
            curSkyR = 0.15f * flickerMul; curSkyG = 0.21f * flickerMul; curSkyB = 0.16f * flickerMul;
            curDirR = 0.11f; curDirG = 0.15f; curDirB = 0.11f;
        } else if (camSector == FactoryMap.SECTOR_UPPER) {
            curFogR = 0.22f; curFogG = 0.26f; curFogB = 0.30f;
            curAmbR = 0.24f * flickerMul; curAmbG = 0.25f * flickerMul; curAmbB = 0.28f * flickerMul;
            curSkyR = 0.38f * flickerMul; curSkyG = 0.45f * flickerMul; curSkyB = 0.52f * flickerMul;
            curDirR = 0.42f; curDirG = 0.40f; curDirB = 0.38f;
        } else {
            curFogR = 0.44f; curFogG = 0.48f; curFogB = 0.48f;
            curAmbR = 0.36f * flickerMul; curAmbG = 0.38f * flickerMul; curAmbB = 0.34f * flickerMul;
            curSkyR = 0.62f * flickerMul; curSkyG = 0.67f * flickerMul; curSkyB = 0.70f * flickerMul;
            curDirR = 0.80f; curDirG = 0.75f; curDirB = 0.64f;
        }
        curFogEnd = settings.getFogEndDistance(camSector) + 6.0f;

        if (!spectator && world.matchActive && lp.hasFlashlight && lp.flashlightOn) {
            curFlashX = curCamX; curFlashY = curCamY - 0.1f; curFlashZ = curCamZ;
            curFlashDX = dirX; curFlashDY = dirY; curFlashDZ = dirZ;
            curFlashR = 1.35f; curFlashG = 1.26f; curFlashB = 1.08f;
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
                    extraLightCol[curLightCount * 3] = 1.7f * dz.sparkFlash;
                    extraLightCol[curLightCount * 3 + 1] = 1.45f * dz.sparkFlash;
                    extraLightCol[curLightCount * 3 + 2] = 0.65f * dz.sparkFlash;
                    curLightCount++;
                }
            }
        }

        GLES30.glClearColor(curFogR, curFogG, curFogB, 1.0f);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);

        // === 0. OVERCAST INDUSTRIAL SKY DOME ===
        if (camSector == FactoryMap.SECTOR_GROUND && models.skyDomeMesh != null) {
            GLES30.glDepthMask(false);
            GLES30.glDisable(GLES30.GL_CULL_FACE);
            GLES30.glUseProgram(shader.skyProg);
            Math3D.buildModelMatrix(modelM, curCamX, curCamY - 2f, curCamZ, 0f, 1f, 1f, 1f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.skyMVP, 1, false, mvpM, 0);
            GLES30.glUniform3f(shader.skyHorizon, 0.56f, 0.60f, 0.60f);
            GLES30.glUniform3f(shader.skyZenith, 0.25f, 0.31f, 0.38f);
            models.skyDomeMesh.draw();
            GLES30.glEnable(GLES30.GL_CULL_FACE);
            GLES30.glDepthMask(true);
        }

        // === 1. NORMAL-MAPPED PHOTO-PBR ARCHITECTURE, WATER, SLABS & RUBBLE ===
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
                GLES30.glUniform1f(shader.uSpecPower, 0.45f);
                GLES30.glUniform1f(shader.uBumpStrength, 1.35f);
                GLES30.glUniform1f(shader.uWaterWave, 1.0f);
                GLES30.glUniform2f(shader.uUvOffset, world.worldTime * 0.015f, world.worldTime * 0.011f);
                bindTexPair(TextureManager.TEX_CEMENT_WATER);
                world.map.cementWaterMesh.draw();
            }
            if (world.map.chemLakeMesh != null) {
                GLES30.glUniform1f(shader.uSpecPower, 0.85f);
                GLES30.glUniform1f(shader.uBumpStrength, 1.45f);
                GLES30.glUniform1f(shader.uWaterWave, 2.0f);
                GLES30.glUniform2f(shader.uUvOffset, -world.worldTime * 0.022f, world.worldTime * 0.018f);
                bindTexPair(TextureManager.TEX_CHEM_LAKE);
                world.map.chemLakeMesh.draw();
            }
            GLES30.glUniform1f(shader.uWaterWave, 0f);
            GLES30.glUniform2f(shader.uUvOffset, 0f, 0f);
        }

        if (camSector == FactoryMap.SECTOR_UPPER || camSector == FactoryMap.SECTOR_GROUND) {
            GLES30.glUniform1f(shader.uSpecPower, 0.16f);
            GLES30.glUniform1f(shader.uBumpStrength, 1.4f);
            bindTexPair(TextureManager.TEX_FRAGILE);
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
            GLES30.glUniform1f(shader.uSpecPower, 0.22f);
            GLES30.glUniform1f(shader.uBumpStrength, 1.2f);
            bindTexPair(TextureManager.TEX_SUBSOIL);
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

        // === 2. ALL 32 REAL DOWNLOADED STATIC 3D PROPS, VEHICLES & LOOT ===
        setupModelShader();
        drawRealStaticPropsAndLoot(camSector);

        // === 3. ALL 5 REAL SKELETALLY-ANIMATED 3D CHARACTERS & DINOSAURS (GPU MORPH!) ===
        setupAnimShader();
        drawAnimatedCharacters(camSector);

        // === 4. SOFT GROUND CONTACT SHADOWS (Grounds every enemy, vehicle & prop!) ===
        drawContactShadows(camSector);

        // === 5. VOLUMETRIC WINDOW SUNBEAMS, FLASHLIGHT CONES, DRIPS & PARTICLES ===
        drawAdditiveFX(camSector);

        // === 6. FIRST-PERSON VIEWMODEL (Real 3D Torch & Held Loot/Geiger!) ===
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
        GLES30.glUniform1i(shader.uNormalTex, 1);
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

    private void setupAnimShader() {
        GLES30.glUseProgram(shader.animProg);
        GLES30.glUniform3f(shader.aAmbient, curAmbR, curAmbG, curAmbB);
        GLES30.glUniform3f(shader.aSkyBounce, curSkyR, curSkyG, curSkyB);
        GLES30.glUniform3f(shader.aDirLightDir, 0.38f, 0.82f, 0.44f);
        GLES30.glUniform3f(shader.aDirLightColor, curDirR, curDirG, curDirB);
        GLES30.glUniform3f(shader.aFogColor, curFogR, curFogG, curFogB);
        GLES30.glUniform1f(shader.aFogStart, 4.0f);
        GLES30.glUniform1f(shader.aFogEnd, curFogEnd);
        GLES30.glUniform3f(shader.aCamPos, curCamX, curCamY, curCamZ);
        GLES30.glUniform3f(shader.aFlashPos, curFlashX, curFlashY, curFlashZ);
        GLES30.glUniform3f(shader.aFlashDir, curFlashDX, curFlashDY, curFlashDZ);
        GLES30.glUniform3f(shader.aFlashColor, curFlashR, curFlashG, curFlashB);
        GLES30.glUniform1i(shader.aExtraLightCount, curLightCount);
        GLES30.glUniform3fv(shader.aExtraLightPos, 4, extraLightPos, 0);
        GLES30.glUniform3fv(shader.aExtraLightColor, 4, extraLightCol, 0);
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
                float spec = (t == TextureManager.TEX_FROST || t == TextureManager.TEX_GOLD) ? 0.65f
                        : ((t == TextureManager.TEX_SUBSOIL || t == TextureManager.TEX_RUST) ? 0.32f : 0.10f);
                float bump = (t == TextureManager.TEX_SIGN_ZEPASA || t == TextureManager.TEX_SIGN_LAB) ? 0.45f : 1.15f;
                GLES30.glUniform1f(shader.uSpecPower, spec);
                GLES30.glUniform1f(shader.uBumpStrength, bump);
                bindTexPair(t);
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

    private void drawRealStaticPropsAndLoot(int camSector) {
        final float YG = FactoryMap.Y_GROUND;
        final float YU = FactoryMap.Y_UPPER;
        final float YS = FactoryMap.Y_SUBSOIL;

        if (camSector == FactoryMap.SECTOR_GROUND) {
            // Vehicles in Safe Exterior Yard
            drawZMesh(models.van, 0.0f, YG, 25.4f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 0.40f);
            drawZMesh(models.car, -13.5f, YG, 21.0f, 18f, 1f, 1f, 1f, 0.95f, 0.82f, 0.72f, 0.28f);
            drawZMesh(models.car, 13.0f, YG, 21.5f, -155f, 1f, 1f, 1f, 0.88f, 0.78f, 0.70f, 0.28f);

            // Exterior Street Lamps & Security Fences
            drawZMesh(models.streetLamp, -7.2f, YG, 18.5f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 0.35f);
            drawZMesh(models.streetLamp, 7.2f, YG, 18.5f, 180f, 1f, 1f, 1f, 1f, 1f, 1f, 0.35f);
            for (float fx = -20f; fx <= 20f; fx += 4.5f) {
                if (Math.abs(fx) < 5f) continue;
                drawZMesh(models.indFence, fx, YG, 27.1f, 0f, 1.2f, 1f, 1f, 0.92f, 0.86f, 0.80f, 0.25f);
            }

            // Industrial Blast Doors framing Staircase entries & Locker Room
            drawZMesh(models.indDoor, -19.0f, YG, -1.8f, 0f, 1.15f, 1f, 1f, 1f, 0.92f, 0.85f, 0.35f);
            drawZMesh(models.indDoor, 19.0f, YG, -1.8f, 0f, 1.15f, 1f, 1f, 1.15f, 0.78f, 0.72f, 0.35f);

            // Ground Interior Steel Pillars, Ceiling Lamps, CCTV Monitors, Crates & Debris!
            drawZMesh(models.cctvMonitor, -2.5f, YG + 1.15f, 6.1f, 15f, 1f, 1f, 1f, 1f, 1.1f, 1f, 0.45f);
            drawZMesh(models.cctvMonitor, 2.2f, YG + 1.15f, 6.1f, -20f, 1f, 1f, 1f, 1f, 1.1f, 1f, 0.45f);
            drawZMesh(models.sciCrate, -14.2f, YG, 14.5f, 12f, 1f, 1f, 1f, 1f, 1f, 1f, 0.25f);
            drawZMesh(models.sciCrateLong, 6.5f, YG, 13.8f, 90f, 1f, 1f, 1f, 1f, 1f, 1f, 0.25f);
            drawZMesh(models.trashcan, -5.8f, YG, 14.5f, 0f, 1f, 1f, 1f, 1f, 1f, 1f, 0.3f);
            drawZMesh(models.gasCan, 5.2f, YG, 14.5f, 40f, 1f, 1f, 1f, 1.1f, 0.9f, 0.9f, 0.4f);
            drawZMesh(models.hazardSign, 16.2f, YG + 2.2f, -1.6f, 0f, 1f, 1f, 1f, 1.2f, 1.1f, 0.9f, 0.3f);
            drawZMesh(models.hazardSign, -16.2f, YG + 2.2f, -1.6f, 0f, 1f, 1f, 1f, 1.2f, 1.1f, 0.9f, 0.3f);
            for (float lz = -14f; lz <= 10f; lz += 12f) {
                drawZMesh(models.ceilLamp, -6f, YG + 5.9f, lz, 0f, 1.4f, 1f, 1.4f, 1.1f, 1.05f, 0.9f, 0.5f);
                drawZMesh(models.ceilLamp, 6f, YG + 5.9f, lz, 0f, 1.4f, 1f, 1.4f, 1.1f, 1.05f, 0.9f, 0.5f);
            }

            // Overgrown 3D Bushes + 3D Tall Grass clusters across Ground Floor!
            for (int i = 0; i < world.map.grassPatches.size(); i++) {
                FactoryMap.GrassPatch gp = world.map.grassPatches.get(i);
                float sway = gp.swayAmount * (float) Math.sin(world.worldTime * 18f + i) * 8f;
                drawZMesh(models.bush, gp.cx, gp.y, gp.cz, i * 47f + sway, 1.05f, 0.95f, 1.05f, 1f, 1f, 1f, 0.06f);
                drawZMesh(models.tallGrass, gp.cx + 1.2f, gp.y, gp.cz - 0.8f, i * 73f - sway, 1.2f, 1.1f, 1.2f, 1f, 1.05f, 0.9f, 0.05f);
                drawZMesh(models.tallGrass, gp.cx - 1.1f, gp.y, gp.cz + 0.9f, i * 111f + sway, 1.1f, 1.0f, 1.1f, 0.95f, 1f, 0.85f, 0.05f);
            }
        } else if (camSector == FactoryMap.SECTOR_UPPER) {
            // Cryogenic N2 Tanks, Overhead Pipes, Safety Railings, Shelves, Crates & Hazard Signs!
            drawZMesh(models.n2Tank, -11.5f, YU, -21.5f, 0f, 1f, 1f, 1f, 0.88f, 1.02f, 1.18f, 0.55f);
            drawZMesh(models.n2Tank, 11.5f, YU, -21.5f, 180f, 1f, 1f, 1f, 0.88f, 1.02f, 1.18f, 0.55f);
            drawZMesh(models.indPipe, -3.5f, YU + 3.2f, -18.5f, 90f, 1.2f, 1f, 1.2f, 0.85f, 0.98f, 1.15f, 0.5f);
            drawZMesh(models.indPipe, 3.5f, YU + 3.2f, -18.5f, 90f, 1.2f, 1f, 1.2f, 0.85f, 0.98f, 1.15f, 0.5f);
            drawZMesh(models.railLong, -8.1f, YU, -6.5f, 90f, 1.2f, 1f, 1f, 1f, 0.95f, 0.85f, 0.35f);
            drawZMesh(models.railLong, 8.1f, YU, -6.5f, 90f, 1.2f, 1f, 1f, 1f, 0.95f, 0.85f, 0.35f);
            drawZMesh(models.labShelf, -22.2f, YU, 6.5f, 90f, 1f, 1f, 1f, 1f, 1f, 1f, 0.3f);
            drawZMesh(models.labShelf, 22.2f, YU, -12.0f, -90f, 1f, 1f, 1f, 1f, 1f, 1f, 0.3f);
            drawZMesh(models.hazardSign, 11.2f, YU + 2.0f, 3.8f, -90f, 1f, 1f, 1f, 1.2f, 1.1f, 0.8f, 0.3f);
            drawZMesh(models.hazardSign, 0f, YU + 2.2f, -15.2f, 0f, 1f, 1f, 1f, 1.1f, 1.2f, 1.3f, 0.3f);
            drawZMesh(models.barrel, -18.5f, YU, 8.5f, 20f, 1f, 1f, 1f, 1f, 1f, 1f, 0.28f);
            drawZMesh(models.barrel, 19.5f, YU, -9.5f, 65f, 1f, 1f, 1f, 1f, 1f, 1f, 0.28f);
            drawZMesh(models.gasCan, -16.8f, YU, 10.2f, 15f, 1f, 1f, 1f, 1.1f, 0.9f, 0.9f, 0.4f);
            drawZMesh(models.steelPillar, -8.5f, YU, 4.2f, 0f, 1f, 1f, 1f, 1f, 0.95f, 0.9f, 0.3f);
            drawZMesh(models.steelPillar, 8.5f, YU, 4.2f, 0f, 1f, 1f, 1f, 1f, 0.95f, 0.9f, 0.3f);
        } else if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            // Subsoil Lab Blast Door, Vacuum Containment Pods, Chemical Lab Vessels, Shelves & Submerged Barrels!
            drawZMesh(models.indDoor, -11.3f, YS, 3.85f, 90f, 1.05f, 0.95f, 1f, 0.95f, 0.82f, 0.72f, 0.35f);
            for (FactoryMap.VacuumChamber vc : world.map.vacuumChambers) {
                drawZMesh(models.vacuumPod, vc.x, vc.y, vc.z, 90f,
                        1f, vc.sealed ? 1f : 0.35f, 1f,
                        vc.sealed ? 0.9f : 0.45f, vc.sealed ? 1.18f : 0.48f, vc.sealed ? 1.28f : 0.52f, 0.65f);
            }
            drawZMesh(models.labVessel, -22.2f, YS, 0.5f, 90f, 1f, 1f, 1f, 0.85f, 1.25f, 0.95f, 0.55f);
            drawZMesh(models.labVessel, -22.2f, YS, 11.2f, 90f, 1f, 1f, 1f, 0.85f, 1.25f, 0.95f, 0.55f);
            drawZMesh(models.labShelf, -16.8f, YS, 11.8f, 0f, 1f, 1f, 1f, 0.95f, 0.98f, 0.95f, 0.3f);
            drawZMesh(models.sciCrate, -17.5f, YS, -10.5f, 25f, 1f, 1f, 1f, 0.95f, 0.95f, 0.92f, 0.3f);
            drawZMesh(models.hazardSign, 8.8f, YS + 2.0f, -8.5f, 0f, 1f, 1f, 1f, 1.2f, 1.15f, 0.8f, 0.3f);
            drawZMesh(models.indPipe, -5.0f, YS + 3.0f, -15.0f, 0f, 1.2f, 1f, 1.2f, 0.95f, 0.88f, 0.82f, 0.35f);
            // Half-Submerged Industrial Barrels in Água-Cimento & Chemical Lake (Reference Photo 1!)
            drawZMesh(models.barrel, -6.5f, YS - 0.52f, -1.8f, 35f, 1.15f, 1.15f, 1.15f, 0.95f, 0.85f, 0.78f, 0.38f);
            drawZMesh(models.barrel, -1.5f, YS - 0.45f, 3.2f, 110f, 1.10f, 1.10f, 1.10f, 0.90f, 0.82f, 0.75f, 0.38f);
            drawZMesh(models.barrel, 16.5f, YS - 0.48f, -4.0f, 210f, 1.15f, 1.15f, 1.15f, 0.82f, 0.95f, 0.72f, 0.38f);
            drawZMesh(models.barrel, 9.2f, YS - 0.48f, 5.2f, 75f, 1.10f, 1.10f, 1.10f, 0.82f, 0.95f, 0.72f, 0.38f);
        }

        // Real 3D Preserved Supercomputer Mainframe Terminals
        for (FactoryMap.ComputerTerminal ct : world.map.terminals) {
            if (ct.sector != camSector) continue;
            float r = ct.damagedByWater ? 0.55f : (ct.poweredOn ? 0.88f : 1.0f);
            float g = ct.damagedByWater ? 0.46f : (ct.poweredOn ? 1.35f : 1.0f);
            float b = ct.damagedByWater ? 0.44f : (ct.poweredOn ? 0.95f : 1.0f);
            drawZMesh(models.terminalLarge, ct.x, ct.y, ct.z, 0f, 1f, 1f, 1f, r, g, b, 0.40f);
        }

        // All 9 Real 3D Loot & Equipment Models
        for (LootItem it : world.lootItems) {
            if (it.extracted || it.sunk || it.sector != camSector) continue;
            if (it.pickedUp && it.carrierId == world.localPlayerId && world.localPlayer().status == GameWorld.STATUS_ALIVE) continue;
            GpuMesh mesh = models.getLootMesh(it.type);
            float bob = it.pickedUp ? 0f : (float) Math.sin(world.worldTime * 2.4f + it.id) * 0.03f;
            float rot = it.pickedUp ? 0f : (world.worldTime * 28f + it.id * 45f);
            float spec = (it.type == LootItem.TYPE_RELOGIO_OURO || it.type == LootItem.TYPE_NUCLEO_VACUO) ? 0.85f : 0.32f;
            float tr = 1f, tg = 1f, tb = 1f;
            if (it.type == LootItem.TYPE_RELOGIO_OURO && it.alarmTimer > 0f) {
                tr = 1.45f + 0.45f * (float) Math.sin(world.worldTime * 24f);
            }
            drawZMesh(mesh, it.x, it.y + bob, it.z, rot, 1.15f, 1.15f, 1.15f, tr, tg, tb, spec);
        }
    }

    /** Renders all 5 REAL skeletally-animated characters & dinosaurs via GPU Morph Shader! */
    private void drawAnimatedCharacters(int camSector) {
        GameWorld.PlayerState lp = world.localPlayer();

        for (GameWorld.EnemyState e : world.enemies) {
            if (e.homeSector != camSector) continue;
            Math3D.buildModelMatrix(modelM, e.x, e.y, e.z, e.yawDeg, 1f, 1f, 1f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.aModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.aMVP, 1, false, mvpM, 0);

            if (e.kind == GameWorld.ENEMY_POLICE) {
                int clip = (e.aiState == GameWorld.AI_CHASE) ? 1 : (e.aiState == GameWorld.AI_INVESTIGATE ? 2 : 0);
                float animTime = world.worldTime * (clip == 1 ? 1.35f : 1.0f) + e.id * 1.7f;
                GLES30.glUniform3f(shader.aTint, e.aiState == GameWorld.AI_CHASE ? 1.18f : 1.0f, 1.0f, 1.05f);
                GLES30.glUniform1f(shader.aSpecPower, 0.35f);
                models.animPolice.draw(shader, clip, animTime);
            } else if (e.kind == GameWorld.ENEMY_SNAKE) {
                float d = Math3D.dist(e.x, e.y, e.z, lp.x, lp.y, lp.z);
                int clip = (e.aiState == GameWorld.AI_FROZEN) ? 2 : (d < 2.6f ? 1 : 0);
                float animTime = (e.aiState == GameWorld.AI_FROZEN) ? 0.0f : (world.worldTime * 1.25f + e.id);
                if (e.aiState == GameWorld.AI_FROZEN) {
                    GLES30.glUniform3f(shader.aTint, 0.58f, 0.92f, 1.45f);
                    GLES30.glUniform1f(shader.aSpecPower, 0.75f);
                } else {
                    GLES30.glUniform3f(shader.aTint, 1.05f, 1.02f, 0.88f);
                    GLES30.glUniform1f(shader.aSpecPower, 0.42f);
                }
                models.animSnake.draw(shader, clip, animTime);
            } else {
                // Velociraptor (#20) & Giant T-Rex (#21) switching smoothly between Walk (0), Run (1), Attack (2)!
                float d = Math3D.dist(e.x, e.y, e.z, lp.x, lp.y, lp.z);
                int clip = (d < 3.2f) ? 2 : (e.aiState == GameWorld.AI_CHASE ? 1 : 0);
                float animTime = world.worldTime * (clip == 1 ? 1.35f : 1.0f) + e.id * 2.1f;
                GLES30.glUniform3f(shader.aTint, 0.95f, 1.22f, 0.85f);
                GLES30.glUniform1f(shader.aSpecPower, 0.48f);
                AnimatedMesh dino = (e.id % 2 == 0) ? models.animCreature : models.animCreatureBoss;
                dino.draw(shader, clip, animTime);
            }
        }

        // Animated Multiplayer Teammates (Walk / Run / Idle)
        for (GameWorld.PlayerState p : world.players) {
            if (!p.active || p.id == world.localPlayerId || p.status != GameWorld.STATUS_ALIVE) continue;
            if (p.getSector() != camSector) continue;
            float spd = (float) Math.sqrt(p.vx * p.vx + p.vz * p.vz);
            int clip = (spd > 4.8f) ? 1 : (spd > 0.35f ? 0 : 2);
            Math3D.buildModelMatrix(modelM, p.x, p.y, p.z, p.yawDeg, 1f, p.crouching ? 0.68f : 1f, 1f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.aModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.aMVP, 1, false, mvpM, 0);
            GLES30.glUniform3f(shader.aTint, 1f, 1f, 1f);
            GLES30.glUniform1f(shader.aSpecPower, 0.28f);
            models.animTeammate.draw(shader, clip, world.worldTime + p.id);
        }
    }

    /** Soft dark contact shadow disks under every character, dinosaur, vehicle & prop for realism! */
    private void drawContactShadows(int camSector) {
        GLES30.glUseProgram(shader.fxProg);
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA);
        GLES30.glDepthMask(false);
        GLES30.glUniform4f(shader.fxColor, 0.02f, 0.02f, 0.02f, 0.46f);

        for (GameWorld.EnemyState e : world.enemies) {
            if (e.homeSector != camSector) continue;
            float r = (e.kind == GameWorld.ENEMY_CREATURE) ? 1.45f : (e.kind == GameWorld.ENEMY_POLICE ? 0.65f : 0.45f);
            drawShadowDisk(e.x, e.y, e.z, r, r);
        }
        for (GameWorld.PlayerState p : world.players) {
            if (!p.active || p.id == world.localPlayerId || p.status != GameWorld.STATUS_ALIVE || p.getSector() != camSector) continue;
            drawShadowDisk(p.x, p.y, p.z, 0.62f, 0.62f);
        }
        if (camSector == FactoryMap.SECTOR_GROUND) {
            drawShadowDisk(0.0f, FactoryMap.Y_GROUND, 25.4f, 3.1f, 1.55f);
            drawShadowDisk(-13.5f, FactoryMap.Y_GROUND, 21.0f, 2.5f, 1.25f);
            drawShadowDisk(13.0f, FactoryMap.Y_GROUND, 21.5f, 2.5f, 1.25f);
        }
        for (FactoryMap.ComputerTerminal ct : world.map.terminals) {
            if (ct.sector == camSector) drawShadowDisk(ct.x, ct.y, ct.z, 0.85f, 0.65f);
        }

        GLES30.glDepthMask(true);
        GLES30.glDisable(GLES30.GL_BLEND);
    }

    private void drawShadowDisk(float x, float y, float z, float rx, float rz) {
        Math3D.buildModelMatrix(modelM, x, y, z, 0f, rx, 1f, rz);
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
        GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
        models.shadowDiskMesh.draw();
    }

    private void drawFirstPersonViewmodel(GameWorld.PlayerState lp) {
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT);
        setupModelShader();
        GLES30.glUniform1f(shader.mFogStart, 50f);
        GLES30.glUniform1f(shader.mFogEnd, 100f);
        GLES30.glUniform3f(shader.mAmbient, 0.55f, 0.56f, 0.54f);
        GLES30.glUniform3f(shader.mSkyBounce, 0.76f, 0.78f, 0.76f);

        float spd = (float) Math.sqrt(lp.vx * lp.vx + lp.vz * lp.vz);
        float swayX = (lp.onGround && spd > 0.3f) ? (float) Math.cos(world.worldTime * 8.0f) * 0.016f : 0f;
        float swayY = (lp.onGround && spd > 0.3f) ? (float) Math.sin(world.worldTime * 16.0f) * 0.012f : 0f;

        if (lp.hasFlashlight && models.eqFlashlight != null) {
            Matrix.setIdentityM(modelM, 0);
            Matrix.translateM(modelM, 0, 0.27f + swayX, -0.25f + swayY, -0.46f);
            Matrix.rotateM(modelM, 0, -76f, 1f, 0f, 0f);
            Matrix.rotateM(modelM, 0, -8f, 0f, 0f, 1f);
            Matrix.scaleM(modelM, 0, 0.78f, 0.78f, 0.78f);
            Matrix.multiplyMM(mvpM, 0, projM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.mModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.mMVP, 1, false, mvpM, 0);
            GLES30.glUniform3f(shader.mTint, lp.flashlightOn ? 1.25f : 0.75f, lp.flashlightOn ? 1.25f : 0.75f, lp.flashlightOn ? 1.15f : 0.78f);
            GLES30.glUniform1f(shader.mSpecPower, 0.60f);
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
                GLES30.glUniform1f(shader.mSpecPower, 0.50f);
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
            GLES30.glUniform1f(shader.mSpecPower, 0.50f);
            models.eqGeiger.draw();
        }
    }

    private void drawAdditiveFX(int camSector) {
        GLES30.glUseProgram(shader.fxProg);
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE);
        GLES30.glDepthMask(false);
        GLES30.glDisable(GLES30.GL_CULL_FACE);

        // 1. Soft Volumetric Daylight Sunbeams streaming through Ground Floor broken windows!
        if (camSector == FactoryMap.SECTOR_GROUND && models.sunbeamMesh != null) {
            GLES30.glUniform4f(shader.fxColor, 0.20f, 0.21f, 0.17f, 0.14f);
            for (float sx : new float[]{-8.5f, 0.0f, 8.5f}) {
                Math3D.buildModelMatrix(modelM, sx, FactoryMap.Y_GROUND, 13.8f, 0f, 1f, 1f, 1f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                models.sunbeamMesh.draw();
            }
        }

        // 2. Police flashlight cones
        for (GameWorld.EnemyState e : world.enemies) {
            if (e.kind == GameWorld.ENEMY_POLICE && camSector == FactoryMap.SECTOR_GROUND) {
                Math3D.buildModelMatrix(modelM, e.x, e.y + 1.28f, e.z, e.yawDeg + 180f, 1f, 1f, 1f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                GLES30.glUniform4f(shader.fxColor,
                        e.aiState == GameWorld.AI_CHASE ? 0.42f : 0.24f,
                        e.aiState == GameWorld.AI_CHASE ? 0.12f : 0.23f,
                        e.aiState == GameWorld.AI_CHASE ? 0.10f : 0.16f, 0.26f);
                models.coneMesh.draw();
            }
        }

        // 3. Teammate flashlight cones
        for (GameWorld.PlayerState p : world.players) {
            if (!p.active || p.id == world.localPlayerId || p.status != GameWorld.STATUS_ALIVE || !p.flashlightOn) continue;
            if (p.getSector() != camSector) continue;
            Math3D.buildModelMatrix(modelM, p.x, p.y + p.getEyeHeight() - 0.1f, p.z, p.yawDeg + 180f, 0.8f, 0.8f, 0.8f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
            GLES30.glUniform4f(shader.fxColor, 0.24f, 0.24f, 0.18f, 0.24f);
            models.coneMesh.draw();
        }

        // 4. Subsoil ceiling drips
        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            for (FactoryMap.DripZone dz : world.map.dripZones) {
                Math3D.buildModelMatrix(modelM, dz.x, dz.dropY, dz.z, 0f, 0.08f, 0.28f, 0.08f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                GLES30.glUniform4f(shader.fxColor, 0.55f, 0.78f, 0.85f, 0.80f);
                models.particleMesh.draw();
            }
        }

        // 5. Vault radar beacons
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

        // 6. Particles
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

    private void bindTexPair(int texIndex) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.get(texIndex));
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.getNormal(texIndex));
    }

    public void release() {
        destroyFbo();
        world.map.releaseGpuMeshes();
        models.release();
        textures.release();
        shader.release();
    }
}
