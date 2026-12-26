package com.zepasa.game;

import android.content.Context;
import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * OpenGL ES 3.0 Forward Renderer tuned for Snapdragon 680 / Adreno 610 (30-60 FPS).
 * Features:
 * - Dynamic FBO Resolution Scaling (50% / 75% / 100%)
 * - Software FPS Cap (30 / 60 FPS) to keep mobile thermals cool
 * - Aggressive Sector Occlusion (only draws active floor + adjacent transition stairs)
 * - 100% Opaque scrolling Água-Cimento & Chemical Lakes (zero blending/refraction cost)
 * - Low-poly reusable dynamic meshes for Police, Snakes, Radiation Creatures, Teammates,
 *   Loot, Vacuum Chambers, Computers, Fragile Slabs, Collapsing Boulders & Particles.
 */
public final class GameRenderer implements GLSurfaceView.Renderer {
    private final Context context;
    private final GameWorld world;
    private final GameSettings settings;

    private final ShaderProgram shader = new ShaderProgram();
    private final TextureManager textures = new TextureManager();

    // Dynamic reusable low-poly meshes
    private GpuMesh unitBoxMesh;
    private GpuMesh slabMesh;
    private GpuMesh policeMesh;
    private GpuMesh snakeMesh;
    private GpuMesh creatureMesh;
    private GpuMesh teammateMesh;
    private GpuMesh vacuumGlassMesh;
    private GpuMesh computerMesh;
    private GpuMesh boulderMesh;
    private GpuMesh coneMesh;
    private GpuMesh particleMesh;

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
        buildDynamicMeshes();

        int[] vaos = new int[1];
        GLES30.glGenVertexArrays(1, vaos, 0);
        dummyVao = vaos[0];

        lastFrameNs = System.nanoTime();
    }

    private void buildDynamicMeshes() {
        MeshBuilder mb;

        // Generic unit crate/loot box
        mb = new MeshBuilder();
        mb.addBoxExactUV(-0.35f, 0f, -0.35f, 0.35f, 0.55f, 0.35f, 1.0f);
        unitBoxMesh = mb.build(TextureManager.TEX_GOLD);

        // Fragile floor slab (scaled to each slab's bounds)
        mb = new MeshBuilder();
        mb.addBox(0f, -0.35f, 0f, 1f, 0f, 1f, 0.5f, 1.0f);
        slabMesh = mb.build(TextureManager.TEX_FRAGILE);

        // Police Officer low-poly model (legs, tactical torso, head, cap, flashlight arm)
        mb = new MeshBuilder();
        mb.addBoxExactUV(-0.30f, 0.0f, -0.18f, -0.05f, 0.85f, 0.18f, 0.85f); // left leg
        mb.addBoxExactUV(0.05f, 0.0f, -0.18f, 0.30f, 0.85f, 0.18f, 0.85f);   // right leg
        mb.addBoxExactUV(-0.34f, 0.85f, -0.22f, 0.34f, 1.52f, 0.22f, 1.0f);  // vest torso
        mb.addBoxExactUV(-0.20f, 1.54f, -0.20f, 0.20f, 1.92f, 0.20f, 0.95f); // head/helmet
        mb.addBoxExactUV(0.32f, 1.05f, 0.0f, 0.48f, 1.32f, 0.55f, 0.95f);    // arm holding torch
        policeMesh = mb.build(TextureManager.TEX_POLICE);

        // Coiled industrial Snake low-poly model
        mb = new MeshBuilder();
        mb.addBox(-0.45f, 0.0f, -0.45f, 0.45f, 0.18f, 0.45f, 1.0f, 0.9f);
        mb.addBox(-0.22f, 0.16f, -0.10f, 0.22f, 0.42f, 0.48f, 1.0f, 1.0f);   // raised striking head
        snakeMesh = mb.build(TextureManager.TEX_CREATURE);

        // Deformed Irradiated Dinosaur Creature (Subsoil boss horror model!)
        mb = new MeshBuilder();
        mb.addBox(-0.55f, 0.0f, -0.30f, -0.18f, 1.05f, 0.30f, 0.8f, 0.85f);  // left heavy leg
        mb.addBox(0.18f, 0.0f, -0.30f, 0.55f, 1.05f, 0.30f, 0.8f, 0.85f);    // right heavy leg
        mb.addBox(-0.52f, 0.95f, -0.75f, 0.52f, 1.95f, 0.75f, 0.8f, 1.0f);   // hunched mutant torso
        mb.addBox(-0.32f, 1.55f, 0.65f, 0.32f, 2.25f, 1.48f, 0.8f, 1.05f);   // deformed snout/jaw
        mb.addBox(-0.24f, 1.10f, -1.75f, 0.24f, 1.52f, -0.70f, 0.8f, 0.82f); // thick tail
        mb.addBox(-0.75f, 1.05f, 0.15f, -0.45f, 1.50f, 0.65f, 0.8f, 0.92f);  // twisted claw L
        mb.addBox(0.45f, 1.05f, 0.15f, 0.75f, 1.50f, 0.65f, 0.8f, 0.92f);    // twisted claw R
        creatureMesh = mb.build(TextureManager.TEX_CREATURE);

        // Multiplayer Teammate Thief model
        mb = new MeshBuilder();
        mb.addBoxExactUV(-0.26f, 0.0f, -0.16f, 0.26f, 0.85f, 0.16f, 0.85f);
        mb.addBoxExactUV(-0.32f, 0.85f, -0.22f, 0.32f, 1.48f, 0.22f, 0.95f);
        mb.addBoxExactUV(-0.20f, 1.50f, -0.20f, 0.20f, 1.84f, 0.20f, 1.0f);
        mb.addBoxExactUV(-0.24f, 0.88f, -0.42f, 0.24f, 1.42f, -0.22f, 0.9f); // loot backpack
        teammateMesh = mb.build(TextureManager.TEX_RUST);

        // Vacuum Chamber frame/cylinder
        mb = new MeshBuilder();
        mb.addCylinderY(0f, 0f, 0f, 0.95f, 2.6f, 8, 1.0f);
        vacuumGlassMesh = mb.build(TextureManager.TEX_FROST);

        // Preserved Computer Terminal cabinet
        mb = new MeshBuilder();
        mb.addBoxExactUV(-0.55f, 0f, -0.45f, 0.55f, 1.75f, 0.45f, 1.0f);
        computerMesh = mb.build(TextureManager.TEX_COMPUTER);

        // Collapsed Ceiling Boulder pile
        mb = new MeshBuilder();
        mb.addBox(-2.2f, 0f, -2.0f, 2.2f, 2.8f, 2.0f, 0.4f, 0.85f);
        mb.addBox(-1.4f, 2.6f, -1.3f, 1.6f, 4.0f, 1.5f, 0.4f, 0.80f);
        boulderMesh = mb.build(TextureManager.TEX_SUBSOIL);

        // Flashlight additive cone (used by Police & Teammates)
        mb = new MeshBuilder();
        mb.addConeNegZ(9.5f, 2.2f, 8);
        coneMesh = mb.build(0);

        // Simple cube particle for dust, N2 mist, sparks, bubbles, drips
        mb = new MeshBuilder();
        mb.addBox(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 1f, 1f);
        particleMesh = mb.build(0);
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        screenW = Math.max(1, width);
        screenH = Math.max(1, height);
        float aspect = (float) screenW / (float) screenH;
        Matrix.perspectiveM(projM, 0, 68f, aspect, 0.15f, 48.0f);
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

        // Frame pacing for 30 / 60 FPS lock
        long targetNs = (settings.targetFps <= 30) ? 33_333_333L : 16_666_666L;
        long elapsed = nowNs - lastFrameNs;
        if (elapsed < targetNs - 1_500_000L) {
            try {
                Thread.sleep((targetNs - elapsed) / 1_000_000L);
            } catch (InterruptedException ignored) {}
            nowNs = System.nanoTime();
            dt = (nowNs - lastFrameNs) / 1_000_000_000.0f;
        }
        lastFrameNs = nowNs;
        if (dt > 0.001f) {
            smoothedFps = Math3D.lerp(smoothedFps, 1.0f / dt, 0.1f);
            displayedFps = Math.round(smoothedFps);
        }

        // Step game world simulation
        world.update(dt);
        rebuildFboIfNeeded();

        // Bind offscreen FBO (50%/75%) or default screen (100%)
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

        // Camera setup: live first-person OR vintage CCTV Spectator camera!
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
            // Atmospheric menu fly-by outside the Zepasa facade!
            camX = (float) Math.sin(world.worldTime * 0.22f) * 9.0f;
            camY = 3.2f;
            camZ = 25.5f;
            yaw = 180f - (float) Math.sin(world.worldTime * 0.22f) * 18f;
            pitch = 4f;
            camSector = FactoryMap.SECTOR_GROUND;
        } else {
            camX = lp.x;
            camY = lp.y + lp.getEyeHeight();
            camZ = lp.z;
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

        // Sector atmosphere palette (Fog & Baked Ambient Lighting)
        float fogR, fogG, fogB, ambR, ambG, ambB, dirR, dirG, dirB;
        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            // Pitch dark corroded concrete subsoil!
            fogR = 0.03f; fogG = 0.04f; fogB = 0.035f;
            ambR = 0.09f; ambG = 0.10f; ambB = 0.095f;
            dirR = 0.08f; dirG = 0.10f; dirB = 0.09f;
        } else if (camSector == FactoryMap.SECTOR_UPPER) {
            // Dry rust & cold N2 white haze
            fogR = 0.22f; fogG = 0.25f; fogB = 0.27f;
            ambR = 0.22f; ambG = 0.23f; ambB = 0.25f;
            dirR = 0.28f; dirG = 0.26f; dirB = 0.24f;
        } else {
            // Ground floor overcast daylight streaming through broken windows
            fogR = 0.32f; fogG = 0.35f; fogB = 0.33f;
            ambR = 0.44f; ambG = 0.46f; ambB = 0.42f;
            dirR = 0.52f; dirG = 0.50f; dirB = 0.44f;
        }

        // Power flicker when a Preserved Computer is turned ON!
        float flickerMul = 1.0f;
        if (world.floorPowerFlicker > 0f) {
            flickerMul = ((int) (world.worldTime * 22f) % 3 == 0) ? 0.35f : 1.0f;
        }

        GLES30.glClearColor(fogR, fogG, fogB, 1.0f);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);

        GLES30.glUseProgram(shader.worldProg);
        GLES30.glUniform3f(shader.uAmbient, ambR * flickerMul, ambG * flickerMul, ambB * flickerMul);
        GLES30.glUniform3f(shader.uDirLightDir, 0.35f, 0.85f, 0.40f);
        GLES30.glUniform3f(shader.uDirLightColor, dirR, dirG, dirB);
        GLES30.glUniform3f(shader.uFogColor, fogR, fogG, fogB);
        GLES30.glUniform1f(shader.uFogStart, 3.2f);
        GLES30.glUniform1f(shader.uFogEnd, settings.getFogEndDistance(camSector));
        GLES30.glUniform3f(shader.uCamPos, camX, camY, camZ);
        GLES30.glUniform1f(shader.uTime, world.worldTime);
        GLES30.glUniform1i(shader.uTex, 0);

        // Player Flashlight spotlight
        if (!spectator && world.matchActive && lp.hasFlashlight && lp.flashlightOn) {
            GLES30.glUniform3f(shader.uFlashPos, camX, camY - 0.1f, camZ);
            GLES30.glUniform3f(shader.uFlashDir, dirX, dirY, dirZ);
            GLES30.glUniform3f(shader.uFlashColor, 1.15f, 1.10f, 0.96f);
        } else {
            GLES30.glUniform3f(shader.uFlashColor, 0f, 0f, 0f);
        }

        // Gather up to 4 nearest active point lights for the current sector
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
        // Dynamic spark lights from Subsoil infiltration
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

        // === 1. AGGRESSIVE SECTOR OCCLUSION STATIC BATCH DRAWING ===
        // Draw active sector; only draw adjacent sector if player is physically inside a staircase transition!
        drawStaticSector(camSector);
        if (camY > 2.2f && camY < 5.5f) {
            drawStaticSector(camSector == FactoryMap.SECTOR_GROUND ? FactoryMap.SECTOR_UPPER : FactoryMap.SECTOR_GROUND);
        } else if (camY < -1.0f && camY > -5.5f) {
            drawStaticSector(camSector == FactoryMap.SECTOR_GROUND ? FactoryMap.SECTOR_SUBSOIL : FactoryMap.SECTOR_GROUND);
        }

        // === 2. ULTRA-LIGHTWEIGHT 100% OPAQUE ÁGUA-CIMENTO & CHEMICAL LAKES (Subsoil ONLY) ===
        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            GLES30.glDisable(GLES30.GL_BLEND); // STRICTLY OPAQUE! Zero transparency / refraction!
            GLES30.glUniformMatrix4fv(shader.uModel, 1, false, identityM, 0);
            GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, vpM, 0);
            GLES30.glUniform3f(shader.uTint, 1f, 1f, 1f);

            if (world.map.cementWaterMesh != null) {
                GLES30.glUniform1f(shader.uWaterWave, 1.0f);
                GLES30.glUniform2f(shader.uUvOffset, world.worldTime * 0.015f, world.worldTime * 0.011f);
                bindTex(TextureManager.TEX_CEMENT_WATER);
                world.map.cementWaterMesh.draw();
            }
            if (world.map.chemLakeMesh != null) {
                GLES30.glUniform1f(shader.uWaterWave, 2.0f);
                GLES30.glUniform2f(shader.uUvOffset, -world.worldTime * 0.022f, world.worldTime * 0.018f);
                bindTex(TextureManager.TEX_CHEM_LAKE);
                world.map.chemLakeMesh.draw();
            }
            GLES30.glUniform1f(shader.uWaterWave, 0.0f);
            GLES30.glUniform2f(shader.uUvOffset, 0f, 0f);
        }

        // === 3. DYNAMIC OBJECTS IN ACTIVE SECTOR ===
        drawDynamicObjects(camSector);

        // === 4. ADDITIVE LIGHTWEIGHT FX (Police flashlight cones, N2 mist, sparks, drips, bubbles) ===
        drawAdditiveFX(camSector);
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
                bindTex(t);
                batch[t].draw();
            }
        }
    }

    private void drawDynamicObjects(int camSector) {
        GLES30.glUniform2f(shader.uUvOffset, 0f, 0f);
        GLES30.glUniform1f(shader.uWaterWave, 0f);

        // Fragile Floor Slabs (Upper Floor, also visible from Ground Atrium looking up!)
        if (camSector == FactoryMap.SECTOR_UPPER || camSector == FactoryMap.SECTOR_GROUND) {
            bindTex(TextureManager.TEX_FRAGILE);
            for (FactoryMap.FragileSlab slab : world.map.fragileSlabs) {
                if (slab.collapsed) continue;
                float shakeY = (slab.warningStage == 2) ? ((float) Math.sin(world.worldTime * 45f) * 0.04f) : 0f;
                Math3D.buildModelMatrix(modelM, slab.minX, slab.y + shakeY, slab.minZ, 0f,
                        slab.maxX - slab.minX, 1f, slab.maxZ - slab.minZ);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
                if (slab.warningStage == 2) {
                    GLES30.glUniform3f(shader.uTint, 1.2f, 0.65f, 0.55f); // Stress red-crack tint!
                } else if (slab.nearNitrogen) {
                    GLES30.glUniform3f(shader.uTint, 0.80f, 0.92f, 1.15f); // Frosted brittle tint!
                } else {
                    GLES30.glUniform3f(shader.uTint, 1f, 1f, 1f);
                }
                slabMesh.draw();
            }
        }

        // Subsoil Collapsed Ceiling Boulders & Sealed Vacuum Chambers
        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            bindTex(TextureManager.TEX_SUBSOIL);
            GLES30.glUniform3f(shader.uTint, 0.88f, 0.85f, 0.82f);
            for (FactoryMap.CollapseZone cz : world.map.collapseZones) {
                if (!cz.collapsed) continue;
                Math3D.buildModelMatrix(modelM, cz.cx, cz.y, cz.cz, 0f, 1f, 1f, 1f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
                boulderMesh.draw();
            }

            bindTex(TextureManager.TEX_FROST);
            for (FactoryMap.VacuumChamber vc : world.map.vacuumChambers) {
                Math3D.buildModelMatrix(modelM, vc.x, vc.y, vc.z, 0f, 1f, vc.sealed ? 1f : 0.25f, 1f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
                GLES30.glUniform3f(shader.uTint, vc.sealed ? 0.8f : 0.4f, vc.sealed ? 1.15f : 0.45f, vc.sealed ? 1.25f : 0.5f);
                vacuumGlassMesh.draw();
            }
        }

        // Preserved Computer Terminals in active sector
        bindTex(TextureManager.TEX_COMPUTER);
        for (FactoryMap.ComputerTerminal ct : world.map.terminals) {
            if (ct.sector != camSector) continue;
            Math3D.buildModelMatrix(modelM, ct.x, ct.y, ct.z, 0f, 1f, 1f, 1f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
            if (ct.damagedByWater) {
                GLES30.glUniform3f(shader.uTint, 0.55f, 0.45f, 0.42f);
            } else if (ct.poweredOn) {
                GLES30.glUniform3f(shader.uTint, 0.85f, 1.35f, 0.90f);
            } else {
                GLES30.glUniform3f(shader.uTint, 0.95f, 0.95f, 0.95f);
            }
            computerMesh.draw();
        }

        // Loot & Equipment items in active sector
        for (LootItem it : world.lootItems) {
            if (it.extracted || it.sunk || it.sector != camSector) continue;
            if (it.pickedUp && it.carrierId == world.localPlayerId && world.localPlayer().status == GameWorld.STATUS_ALIVE) continue;
            bindTex(it.getTextureId());
            float sc = it.supportsDualCarry() ? 1.35f : (it.type == LootItem.TYPE_RELOGIO_OURO ? 0.55f : 0.85f);
            float bob = (it.pickedUp) ? 0f : (float) Math.sin(world.worldTime * 2.5f + it.id) * 0.04f;
            Math3D.buildModelMatrix(modelM, it.x, it.y + bob, it.z, world.worldTime * 25f + it.id * 40f, sc, sc, sc);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
            if (it.type == LootItem.TYPE_RELOGIO_OURO) {
                float pulse = it.alarmTimer > 0f ? (1.4f + 0.5f * (float) Math.sin(world.worldTime * 22f)) : 1.15f;
                GLES30.glUniform3f(shader.uTint, pulse, 0.95f, 0.35f);
            } else if (it.type == LootItem.TYPE_FOSSIL_RARO) {
                GLES30.glUniform3f(shader.uTint, 1.25f, 1.18f, 0.85f);
            } else if (it.type == LootItem.TYPE_NUCLEO_VACUO) {
                GLES30.glUniform3f(shader.uTint, 0.6f, 1.25f, 1.4f);
            } else if (it.type == LootItem.TYPE_EQ_GEIGER) {
                GLES30.glUniform3f(shader.uTint, 1.35f, 1.15f, 0.25f);
            } else {
                GLES30.glUniform3f(shader.uTint, 1f, 1f, 1f);
            }
            unitBoxMesh.draw();
        }

        // Enemies in active sector
        for (GameWorld.EnemyState e : world.enemies) {
            if (e.homeSector != camSector) continue;
            float bob = (e.aiState == GameWorld.AI_FROZEN) ? 0f : Math.abs((float) Math.sin(e.animPhase)) * 0.08f;
            Math3D.buildModelMatrix(modelM, e.x, e.y + bob, e.z, e.yawDeg, 1f, 1f, 1f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);

            if (e.kind == GameWorld.ENEMY_POLICE) {
                bindTex(TextureManager.TEX_POLICE);
                GLES30.glUniform3f(shader.uTint, e.aiState == GameWorld.AI_CHASE ? 1.25f : 1.0f, 1.0f, 1.05f);
                policeMesh.draw();
            } else if (e.kind == GameWorld.ENEMY_SNAKE) {
                bindTex(TextureManager.TEX_CREATURE);
                if (e.aiState == GameWorld.AI_FROZEN) {
                    GLES30.glUniform3f(shader.uTint, 0.65f, 0.92f, 1.35f); // Frozen blue snake!
                } else {
                    GLES30.glUniform3f(shader.uTint, 0.95f, 0.85f, 0.45f);
                }
                snakeMesh.draw();
            } else {
                bindTex(TextureManager.TEX_CREATURE);
                GLES30.glUniform3f(shader.uTint, 0.9f, 1.25f, 0.78f); // Irradiated mutant dinosaur!
                creatureMesh.draw();
            }
        }

        // Remote Multiplayer Teammates
        bindTex(TextureManager.TEX_RUST);
        for (GameWorld.PlayerState p : world.players) {
            if (!p.active || p.id == world.localPlayerId || p.status != GameWorld.STATUS_ALIVE) continue;
            if (p.getSector() != camSector) continue;
            Math3D.buildModelMatrix(modelM, p.x, p.y, p.z, p.yawDeg, 1f, p.crouching ? 0.65f : 1f, 1f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
            GLES30.glUniform3f(shader.uTint, 0.85f, 0.95f, 1.05f);
            teammateMesh.draw();
        }
    }

    private void drawAdditiveFX(int camSector) {
        GLES30.glUseProgram(shader.fxProg);
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE);
        GLES30.glDepthMask(false);
        GLES30.glDisable(GLES30.GL_CULL_FACE);

        // 1. Police & Teammate visible flashlight cones
        for (GameWorld.EnemyState e : world.enemies) {
            if (e.kind == GameWorld.ENEMY_POLICE && camSector == FactoryMap.SECTOR_GROUND) {
                Math3D.buildModelMatrix(modelM, e.x, e.y + 1.25f, e.z, e.yawDeg + 180f, 1f, 1f, 1f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                GLES30.glUniform4f(shader.fxColor,
                        e.aiState == GameWorld.AI_CHASE ? 0.40f : 0.25f,
                        e.aiState == GameWorld.AI_CHASE ? 0.14f : 0.24f,
                        e.aiState == GameWorld.AI_CHASE ? 0.12f : 0.18f, 0.28f);
                coneMesh.draw();
            }
        }
        for (GameWorld.PlayerState p : world.players) {
            if (!p.active || p.id == world.localPlayerId || p.status != GameWorld.STATUS_ALIVE || !p.flashlightOn) continue;
            if (p.getSector() != camSector) continue;
            Math3D.buildModelMatrix(modelM, p.x, p.y + p.getEyeHeight() - 0.1f, p.z, p.yawDeg + 180f, 0.8f, 0.8f, 0.8f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
            GLES30.glUniform4f(shader.fxColor, 0.24f, 0.24f, 0.18f, 0.24f);
            coneMesh.draw();
        }

        // 2. Subsoil ceiling infiltration water drops
        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            for (FactoryMap.DripZone dz : world.map.dripZones) {
                Math3D.buildModelMatrix(modelM, dz.x, dz.dropY, dz.z, 0f, 0.08f, 0.26f, 0.08f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                GLES30.glUniform4f(shader.fxColor, 0.5f, 0.72f, 0.78f, 0.75f);
                particleMesh.draw();
            }
        }

        // 3. Vault radar beacons (glowing golden markers when player unlocked vault map via Computer!)
        if (world.vaultMapRevealed) {
            for (LootItem it : world.lootItems) {
                if (it.extracted || it.pickedUp || it.sunk || it.sector != camSector) continue;
                if (it.type == LootItem.TYPE_RELOGIO_OURO || it.type == LootItem.TYPE_FOSSIL_RARO || it.type == LootItem.TYPE_NUCLEO_VACUO) {
                    Math3D.buildModelMatrix(modelM, it.x, it.y + 1.2f, it.z, world.worldTime * 60f, 0.14f, 1.8f, 0.14f);
                    Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                    GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                    GLES30.glUniform4f(shader.fxColor, 0.85f, 0.68f, 0.12f, 0.45f);
                    particleMesh.draw();
                }
            }
        }

        // 4. Active Particles (dust, N2 mist, sparks, bubbles, chemical vapor)
        for (GameWorld.Particle pt : world.particles) {
            if (!pt.active || pt.sector != camSector) continue;
            float fade = 1f - (pt.life / pt.maxLife);
            Math3D.buildModelMatrix(modelM, pt.x, pt.y, pt.z, 0f, pt.size, pt.size, pt.size);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
            GLES30.glUniform4f(shader.fxColor, pt.r, pt.g, pt.b, pt.a * fade);
            particleMesh.draw();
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
        if (unitBoxMesh != null) unitBoxMesh.release();
        if (slabMesh != null) slabMesh.release();
        if (policeMesh != null) policeMesh.release();
        if (snakeMesh != null) snakeMesh.release();
        if (creatureMesh != null) creatureMesh.release();
        if (teammateMesh != null) teammateMesh.release();
        if (vacuumGlassMesh != null) vacuumGlassMesh.release();
        if (computerMesh != null) computerMesh.release();
        if (boulderMesh != null) boulderMesh.release();
        if (coneMesh != null) coneMesh.release();
        if (particleMesh != null) particleMesh.release();
        textures.release();
        shader.release();
    }
}
