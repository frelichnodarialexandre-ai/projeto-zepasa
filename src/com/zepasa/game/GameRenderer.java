package com.zepasa.game;

import android.content.Context;
import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Upgraded OpenGL ES 3.0 Forward Renderer (v1.1.0):
 * - Crisp 512x512 mipmapped industrial textures + 4x anisotropic filtering
 * - Hemisphere lighting + Blinn-Phong specular sheen + Sky Dome gradient
 * - Distinct multi-part 3D models from ModelLibrary with animated limbs & glowing eyes
 * - First-person held flashlight & held item viewmodel with smooth walk bob
 * - Dynamic FBO Resolution Scaling (50%/75%/100%) + 30/60 FPS cap + sector occlusion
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

    // Matrices & scratch arrays (zero per-frame allocations!)
    private final float[] projM = new float[16];
    private final float[] viewM = new float[16];
    private final float[] vpM = new float[16];
    private final float[] modelM = new float[16];
    private final float[] mvpM = new float[16];
    private final float[] identityM = new float[16];
    private final float[] extraLightPos = new float[12];
    private final float[] extraLightCol = new float[12];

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
        models.buildAll();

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
        if (fboId != 0) {
            int[] a = {fboId}; GLES30.glDeleteFramebuffers(1, a, 0); fboId = 0;
        }
        if (fboColorTex != 0) {
            int[] a = {fboColorTex}; GLES30.glDeleteTextures(1, a, 0); fboColorTex = 0;
        }
        if (fboDepthRb != 0) {
            int[] a = {fboDepthRb}; GLES30.glDeleteRenderbuffers(1, a, 0); fboDepthRb = 0;
        }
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

        float camX, camY, camZ, yaw, pitch;
        int camSector;
        boolean spectator = (lp.status != GameWorld.STATUS_ALIVE && world.matchActive);
        if (spectator) {
            FactoryMap.SecurityCamera cam = world.map.cctvCameras.get(lp.spectatorCamIndex % world.map.cctvCameras.size());
            camX = cam.x; camY = cam.y; camZ = cam.z;
            yaw = cam.yawDeg + (float) Math.sin(world.worldTime * 0.45f) * 16f;
            pitch = cam.pitchDeg;
            camSector = cam.sector;
        } else if (!world.matchActive) {
            // Cinematic hero camera panning in front of the 3-story ZEPASA facade!
            camX = (float) Math.sin(world.worldTime * 0.20f) * 10.0f;
            camY = 3.8f;
            camZ = 27.0f;
            yaw = 180f - (float) Math.sin(world.worldTime * 0.20f) * 20f;
            pitch = 10f;
            camSector = FactoryMap.SECTOR_GROUND;
        } else {
            camX = lp.x;
            camY = lp.y + lp.getEyeHeight();
            camZ = lp.z;
            // Subtle first-person walk bob
            float spd = (float) Math.sqrt(lp.vx * lp.vx + lp.vz * lp.vz);
            if (lp.onGround && spd > 0.4f) {
                camY += (float) Math.sin(world.worldTime * (lp.sprinting ? 13f : 9f)) * 0.045f;
            }
            if (world.screenShake > 0.01f) {
                camX += (float) Math.sin(world.worldTime * 55f) * world.screenShake * 0.12f;
                camY += (float) Math.cos(world.worldTime * 48f) * world.screenShake * 0.12f;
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

        Matrix.setLookAtM(viewM, 0, camX, camY, camZ, camX + dirX, camY + dirY, camZ + dirZ, 0f, 1f, 0f);
        Matrix.multiplyMM(vpM, 0, projM, 0, viewM, 0);

        // Sector atmospheric lighting palette (Hemisphere Sky + Ground Ambient + Fog)
        float fogR, fogG, fogB, ambR, ambG, ambB, skyR, skyG, skyB, dirR, dirG, dirB;
        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            fogR = 0.03f; fogG = 0.045f; fogB = 0.038f;
            ambR = 0.09f; ambG = 0.11f; ambB = 0.095f;
            skyR = 0.14f; skyG = 0.18f; skyB = 0.15f;
            dirR = 0.10f; dirG = 0.14f; dirB = 0.11f;
        } else if (camSector == FactoryMap.SECTOR_UPPER) {
            fogR = 0.24f; fogG = 0.28f; fogB = 0.31f;
            ambR = 0.24f; ambG = 0.24f; ambB = 0.26f;
            skyR = 0.36f; skyG = 0.42f; skyB = 0.48f;
            dirR = 0.38f; dirG = 0.36f; dirB = 0.34f;
        } else {
            // Moody overcast industrial daylight (Reference Photo 2!)
            fogR = 0.46f; fogG = 0.50f; fogB = 0.50f;
            ambR = 0.38f; ambG = 0.40f; ambB = 0.36f;
            skyR = 0.62f; skyG = 0.66f; skyB = 0.68f;
            dirR = 0.72f; dirG = 0.68f; dirB = 0.60f;
        }

        float flickerMul = 1.0f;
        if (world.floorPowerFlicker > 0f) {
            flickerMul = ((int) (world.worldTime * 22f) % 3 == 0) ? 0.35f : 1.0f;
        }

        GLES30.glClearColor(fogR, fogG, fogB, 1.0f);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);

        // === 0. OVERCAST SKY DOME ON GROUND FLOOR ===
        if (camSector == FactoryMap.SECTOR_GROUND && models.skyDomeMesh != null) {
            GLES30.glDepthMask(false);
            GLES30.glDisable(GLES30.GL_CULL_FACE);
            GLES30.glUseProgram(shader.skyProg);
            Math3D.buildModelMatrix(modelM, camX, camY - 2f, camZ, 0f, 1f, 1f, 1f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.skyMVP, 1, false, mvpM, 0);
            GLES30.glUniform3f(shader.skyHorizon, 0.54f, 0.58f, 0.58f);
            GLES30.glUniform3f(shader.skyZenith, 0.28f, 0.34f, 0.40f);
            models.skyDomeMesh.draw();
            GLES30.glEnable(GLES30.GL_CULL_FACE);
            GLES30.glDepthMask(true);
        }

        GLES30.glUseProgram(shader.worldProg);
        GLES30.glUniform3f(shader.uAmbient, ambR * flickerMul, ambG * flickerMul, ambB * flickerMul);
        GLES30.glUniform3f(shader.uSkyBounce, skyR * flickerMul, skyG * flickerMul, skyB * flickerMul);
        GLES30.glUniform3f(shader.uDirLightDir, 0.38f, 0.82f, 0.44f);
        GLES30.glUniform3f(shader.uDirLightColor, dirR, dirG, dirB);
        GLES30.glUniform3f(shader.uFogColor, fogR, fogG, fogB);
        GLES30.glUniform1f(shader.uFogStart, 4.0f);
        GLES30.glUniform1f(shader.uFogEnd, settings.getFogEndDistance(camSector) + 4.0f);
        GLES30.glUniform3f(shader.uCamPos, camX, camY, camZ);
        GLES30.glUniform1f(shader.uTime, world.worldTime);
        GLES30.glUniform1i(shader.uTex, 0);

        if (!spectator && world.matchActive && lp.hasFlashlight && lp.flashlightOn) {
            GLES30.glUniform3f(shader.uFlashPos, camX, camY - 0.1f, camZ);
            GLES30.glUniform3f(shader.uFlashDir, dirX, dirY, dirZ);
            GLES30.glUniform3f(shader.uFlashColor, 1.25f, 1.18f, 1.02f);
        } else {
            GLES30.glUniform3f(shader.uFlashColor, 0f, 0f, 0f);
        }

        int maxLights = settings.getMaxExtraLights();
        int lightCount = 0;
        for (FactoryMap.PointLight pl : world.map.staticLights) {
            if (pl.sector != camSector || lightCount >= maxLights) continue;
            float f = pl.flickersOnPowerDraw ? flickerMul : 1.0f;
            extraLightPos[lightCount * 3] = pl.x;
            extraLightPos[lightCount * 3 + 1] = pl.y;
            extraLightPos[lightCount * 3 + 2] = pl.z;
            extraLightCol[lightCount * 3] = pl.r * f;
            extraLightCol[lightCount * 3 + 1] = pl.g * f;
            extraLightCol[lightCount * 3 + 2] = pl.b * f;
            lightCount++;
        }
        if (camSector == FactoryMap.SECTOR_SUBSOIL && lightCount < maxLights) {
            for (FactoryMap.DripZone dz : world.map.dripZones) {
                if (dz.sparkFlash > 0.1f && lightCount < maxLights) {
                    extraLightPos[lightCount * 3] = dz.x;
                    extraLightPos[lightCount * 3 + 1] = dz.floorY + 1.2f;
                    extraLightPos[lightCount * 3 + 2] = dz.z;
                    extraLightCol[lightCount * 3] = 1.6f * dz.sparkFlash;
                    extraLightCol[lightCount * 3 + 1] = 1.4f * dz.sparkFlash;
                    extraLightCol[lightCount * 3 + 2] = 0.6f * dz.sparkFlash;
                    lightCount++;
                }
            }
        }
        GLES30.glUniform1i(shader.uExtraLightCount, lightCount);
        GLES30.glUniform3fv(shader.uExtraLightPos, 4, extraLightPos, 0);
        GLES30.glUniform3fv(shader.uExtraLightColor, 4, extraLightCol, 0);

        // === 1. STATIC SECTOR BATCHES ===
        drawStaticSector(camSector);
        if (camY > 2.2f && camY < 5.5f) {
            drawStaticSector(camSector == FactoryMap.SECTOR_GROUND ? FactoryMap.SECTOR_UPPER : FactoryMap.SECTOR_GROUND);
        } else if (camY < -1.0f && camY > -5.5f) {
            drawStaticSector(camSector == FactoryMap.SECTOR_GROUND ? FactoryMap.SECTOR_SUBSOIL : FactoryMap.SECTOR_GROUND);
        }

        // === 2. 100% OPAQUE SCROLLING ÁGUA-CIMENTO & CHEMICAL LAKES ===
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
            GLES30.glUniform1f(shader.uWaterWave, 0.0f);
            GLES30.glUniform2f(shader.uUvOffset, 0f, 0f);
        }

        // === 3. DYNAMIC 3D MODELS (Articulated Enemies, Distinct Loot, Fixtures) ===
        drawDynamicObjects(camSector);

        // === 4. ADDITIVE FX (Flashlight cones, Dinosaur glowing eyes, Drips, Mist, Sparks) ===
        drawAdditiveFX(camSector);

        // === 5. FIRST-PERSON VIEWMODEL (Held Flashlight & Held Loot/Geiger in hands!) ===
        if (!spectator && world.matchActive && lp.status == GameWorld.STATUS_ALIVE) {
            drawFirstPersonViewmodel(lp);
        }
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
                // Wet subsoil concrete, frosted pipes, and rusted metal get subtle specular sheen!
                float spec = (t == TextureManager.TEX_FROST || t == TextureManager.TEX_GOLD) ? 0.55f
                        : ((t == TextureManager.TEX_SUBSOIL || t == TextureManager.TEX_RUST) ? 0.22f : 0.04f);
                GLES30.glUniform1f(shader.uSpecPower, spec);
                bindTex(t);
                batch[t].draw();
            }
        }
    }

    private void drawDynamicObjects(int camSector) {
        GLES30.glUniform2f(shader.uUvOffset, 0f, 0f);
        GLES30.glUniform1f(shader.uWaterWave, 0f);

        // Fragile Floor Slabs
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

        // Subsoil Collapsed Rubble & Vacuum Chambers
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

            GLES30.glUniform1f(shader.uSpecPower, 0.65f);
            bindTex(TextureManager.TEX_FROST);
            for (FactoryMap.VacuumChamber vc : world.map.vacuumChambers) {
                Math3D.buildModelMatrix(modelM, vc.x, vc.y, vc.z, 0f, 1f, vc.sealed ? 1f : 0.22f, 1f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
                GLES30.glUniform3f(shader.uTint, vc.sealed ? 0.78f : 0.42f, vc.sealed ? 1.18f : 0.45f, vc.sealed ? 1.32f : 0.50f);
                models.vacuumChamberOuter.draw();
            }
        }

        // Preserved Supercomputer Terminals
        GLES30.glUniform1f(shader.uSpecPower, 0.28f);
        bindTex(TextureManager.TEX_COMPUTER);
        for (FactoryMap.ComputerTerminal ct : world.map.terminals) {
            if (ct.sector != camSector) continue;
            Math3D.buildModelMatrix(modelM, ct.x, ct.y, ct.z, 0f, 1f, 1f, 1f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
            if (ct.damagedByWater) GLES30.glUniform3f(shader.uTint, 0.52f, 0.44f, 0.42f);
            else if (ct.poweredOn) GLES30.glUniform3f(shader.uTint, 0.88f, 1.38f, 0.92f);
            else GLES30.glUniform3f(shader.uTint, 0.95f, 0.95f, 0.95f);
            models.computerTerminal.draw();
        }

        // Distinct 3D Models for EVERY Loot & Equipment Item!
        for (LootItem it : world.lootItems) {
            if (it.extracted || it.sunk || it.sector != camSector) continue;
            if (it.pickedUp && it.carrierId == world.localPlayerId && world.localPlayer().status == GameWorld.STATUS_ALIVE) continue;
            GpuMesh mesh = models.getLootMesh(it.type);
            bindTex(it.getTextureId());
            float spec = (it.type == LootItem.TYPE_RELOGIO_OURO || it.type == LootItem.TYPE_NUCLEO_VACUO) ? 0.85f : 0.25f;
            GLES30.glUniform1f(shader.uSpecPower, spec);
            float bob = it.pickedUp ? 0f : (float) Math.sin(world.worldTime * 2.2f + it.id) * 0.03f;
            float rot = it.pickedUp ? 0f : (world.worldTime * 28f + it.id * 45f);
            Math3D.buildModelMatrix(modelM, it.x, it.y + bob, it.z, rot, 1.15f, 1.15f, 1.15f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
            if (it.type == LootItem.TYPE_RELOGIO_OURO) {
                float pulse = it.alarmTimer > 0f ? (1.45f + 0.5f * (float) Math.sin(world.worldTime * 22f)) : 1.15f;
                GLES30.glUniform3f(shader.uTint, pulse, 0.98f, 0.42f);
            } else if (it.type == LootItem.TYPE_NUCLEO_VACUO) {
                GLES30.glUniform3f(shader.uTint, 0.65f, 1.28f, 1.45f);
            } else {
                GLES30.glUniform3f(shader.uTint, 1.05f, 1.05f, 1.05f);
            }
            mesh.draw();
        }

        // Articulated 3D Enemies with walking leg animation!
        for (GameWorld.EnemyState e : world.enemies) {
            if (e.homeSector != camSector) continue;
            float swing = (e.aiState == GameWorld.AI_FROZEN) ? 0f : (float) Math.sin(e.animPhase * 1.4f) * 28f;
            float bob = (e.aiState == GameWorld.AI_FROZEN) ? 0f : Math.abs((float) Math.sin(e.animPhase * 1.4f)) * 0.06f;

            if (e.kind == GameWorld.ENEMY_POLICE) {
                GLES30.glUniform1f(shader.uSpecPower, 0.30f);
                bindTex(TextureManager.TEX_POLICE);
                GLES30.glUniform3f(shader.uTint, e.aiState == GameWorld.AI_CHASE ? 1.22f : 1.0f, 1.0f, 1.05f);
                drawModel(models.policeBody, e.x, e.y + bob, e.z, e.yawDeg, 0f, 1f);
                drawLimb(models.policeLeg, e.x, e.y + 0.80f + bob, e.z, e.yawDeg, -0.15f, swing);
                drawLimb(models.policeLeg, e.x, e.y + 0.80f + bob, e.z, e.yawDeg, 0.15f, -swing);
            } else if (e.kind == GameWorld.ENEMY_SNAKE) {
                GLES30.glUniform1f(shader.uSpecPower, 0.42f);
                bindTex(TextureManager.TEX_CREATURE);
                if (e.aiState == GameWorld.AI_FROZEN) GLES30.glUniform3f(shader.uTint, 0.62f, 0.94f, 1.38f);
                else GLES30.glUniform3f(shader.uTint, 0.98f, 0.88f, 0.48f);
                float slither = (e.aiState == GameWorld.AI_FROZEN) ? 0f : (float) Math.sin(e.animPhase * 2.2f) * 14f;
                drawModel(models.snakeMesh, e.x, e.y, e.z, e.yawDeg + slither, 0f, 1.15f);
            } else {
                GLES30.glUniform1f(shader.uSpecPower, 0.45f);
                bindTex(TextureManager.TEX_CREATURE);
                GLES30.glUniform3f(shader.uTint, 0.92f, 1.28f, 0.82f);
                drawModel(models.creatureBody, e.x, e.y + bob, e.z, e.yawDeg, 0f, 1f);
                drawLimb(models.creatureLeg, e.x, e.y + 1.08f + bob, e.z, e.yawDeg, -0.34f, swing * 1.15f);
                drawLimb(models.creatureLeg, e.x, e.y + 1.08f + bob, e.z, e.yawDeg, 0.34f, -swing * 1.15f);
            }
        }

        // Articulated Remote Multiplayer Teammates
        GLES30.glUniform1f(shader.uSpecPower, 0.22f);
        for (GameWorld.PlayerState p : world.players) {
            if (!p.active || p.id == world.localPlayerId || p.status != GameWorld.STATUS_ALIVE) continue;
            if (p.getSector() != camSector) continue;
            bindTex(TextureManager.TEX_RUST);
            GLES30.glUniform3f(shader.uTint, 0.88f, 0.98f, 1.08f);
            drawModel(models.teammateBody, p.x, p.y, p.z, p.yawDeg, 0f, p.crouching ? 0.72f : 1f);
            bindTex(TextureManager.TEX_SUBSOIL);
            drawLimb(models.teammateLeg, p.x, p.y + 0.82f, p.z, p.yawDeg, -0.14f, 0f);
            drawLimb(models.teammateLeg, p.x, p.y + 0.82f, p.z, p.yawDeg, 0.14f, 0f);
        }
    }

    private void drawModel(GpuMesh mesh, float x, float y, float z, float yawDeg, float pitchDeg, float scale) {
        Math3D.buildModelMatrixPitchYaw(modelM, x, y, z, yawDeg, pitchDeg, scale, scale, scale);
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
        GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
        GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
        mesh.draw();
    }

    private void drawLimb(GpuMesh limb, float x, float hipY, float z, float yawDeg, float sideOffset, float swingDeg) {
        Matrix.setIdentityM(modelM, 0);
        Matrix.translateM(modelM, 0, x, hipY, z);
        Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f);
        Matrix.translateM(modelM, 0, sideOffset, 0f, 0f);
        Matrix.rotateM(modelM, 0, swingDeg, 1f, 0f, 0f);
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
        GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
        GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
        limb.draw();
    }

    /** First-person held tactical flashlight (right hand) & held loot/Geiger (left hand) with walk sway! */
    private void drawFirstPersonViewmodel(GameWorld.PlayerState lp) {
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT);
        GLES30.glUseProgram(shader.worldProg);
        GLES30.glUniform1f(shader.uFogStart, 50f);
        GLES30.glUniform1f(shader.uFogEnd, 100f);
        GLES30.glUniform1f(shader.uSpecPower, 0.45f);
        GLES30.glUniform3f(shader.uAmbient, 0.42f, 0.44f, 0.42f);
        GLES30.glUniform3f(shader.uSkyBounce, 0.65f, 0.68f, 0.65f);

        float spd = (float) Math.sqrt(lp.vx * lp.vx + lp.vz * lp.vz);
        float swayX = (lp.onGround && spd > 0.3f) ? (float) Math.cos(world.worldTime * 8.0f) * 0.018f : 0f;
        float swayY = (lp.onGround && spd > 0.3f) ? (float) Math.sin(world.worldTime * 16.0f) * 0.014f : 0f;

        // Right hand: Tactical Flashlight
        if (lp.hasFlashlight) {
            Matrix.setIdentityM(modelM, 0);
            Matrix.translateM(modelM, 0, 0.30f + swayX, -0.26f + swayY, -0.48f);
            Matrix.rotateM(modelM, 0, -90f, 0f, 1f, 0f);
            Matrix.rotateM(modelM, 0, -6f, 0f, 0f, 1f);
            Matrix.scaleM(modelM, 0, 0.85f, 0.85f, 0.85f);
            Matrix.multiplyMM(mvpM, 0, projM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
            GLES30.glUniform3f(shader.uTint, lp.flashlightOn ? 1.15f : 0.65f, lp.flashlightOn ? 1.15f : 0.65f, lp.flashlightOn ? 1.05f : 0.68f);
            bindTex(TextureManager.TEX_RUST);
            models.eqFlashlight.draw();
        }

        // Left hand: Held Loot Item OR active Geiger Counter!
        LootItem held = lp.heldItemId >= 0 ? world.findLoot(lp.heldItemId) : null;
        if (held != null) {
            Matrix.setIdentityM(modelM, 0);
            Matrix.translateM(modelM, 0, -0.32f - swayX, -0.30f + swayY, -0.58f);
            Matrix.rotateM(modelM, 0, 22f, 0f, 1f, 0f);
            Matrix.scaleM(modelM, 0, 0.45f, 0.45f, 0.45f);
            Matrix.multiplyMM(mvpM, 0, projM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
            GLES30.glUniform3f(shader.uTint, 1.05f, 1.05f, 1.05f);
            bindTex(held.getTextureId());
            models.getLootMesh(held.type).draw();
        } else if (lp.hasGeiger && lp.geigerOn) {
            Matrix.setIdentityM(modelM, 0);
            Matrix.translateM(modelM, 0, -0.30f - swayX, -0.28f + swayY, -0.50f);
            Matrix.rotateM(modelM, 0, 18f, 0f, 1f, 0f);
            Matrix.scaleM(modelM, 0, 0.72f, 0.72f, 0.72f);
            Matrix.multiplyMM(mvpM, 0, projM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
            GLES30.glUniform3f(shader.uTint, 1.15f, 1.12f, 0.92f);
            bindTex(TextureManager.TEX_SIGN_LAB);
            models.eqGeiger.draw();
        }
    }

    private void drawAdditiveFX(int camSector) {
        GLES30.glUseProgram(shader.fxProg);
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE);
        GLES30.glDepthMask(false);
        GLES30.glDisable(GLES30.GL_CULL_FACE);

        // 1. Police flashlight cones & Irradiated Dinosaur glowing green eyes!
        for (GameWorld.EnemyState e : world.enemies) {
            if (e.kind == GameWorld.ENEMY_POLICE && camSector == FactoryMap.SECTOR_GROUND) {
                Math3D.buildModelMatrix(modelM, e.x, e.y + 1.24f, e.z, e.yawDeg + 180f, 1f, 1f, 1f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                GLES30.glUniform4f(shader.fxColor,
                        e.aiState == GameWorld.AI_CHASE ? 0.42f : 0.24f,
                        e.aiState == GameWorld.AI_CHASE ? 0.12f : 0.23f,
                        e.aiState == GameWorld.AI_CHASE ? 0.10f : 0.16f, 0.28f);
                models.coneMesh.draw();
            } else if (e.kind == GameWorld.ENEMY_CREATURE && camSector == FactoryMap.SECTOR_SUBSOIL) {
                Math3D.buildModelMatrix(modelM, e.x, e.y, e.z, e.yawDeg, 1f, 1f, 1f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                GLES30.glUniform4f(shader.fxColor, 0.35f, 1.0f, 0.22f, 0.92f);
                models.creatureEyes.draw();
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

        // 3. Subsoil infiltration drips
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
