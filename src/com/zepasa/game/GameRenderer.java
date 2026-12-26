package com.zepasa.game;

import android.content.Context;
import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Horror-Grade Ultra-Realistic OpenGL ES 3.0 Renderer (v3.0.0):
 * - Stormy midnight lighting + blinding lightning flashes + eerie dying industrial lights
 * - Full-screen Bodycam Post-Processing FBO (film grain, creeping terror vignette, chromatic aberration, glitch)
 * - 17 photographic 512px textures + 17 Tangent-Space Normal Maps + ACES Filmic PBR
 * - 5 GPU-Animated Skeletal Characters + 38 Real Downloaded 3D Props driven by Procedural FactoryMap!
 * - Piercing glowing Dinosaur eyes in pitch-black Subsoil + Soft Contact Shadows + Moonlight Shafts!
 */
public final class GameRenderer implements GLSurfaceView.Renderer {
    private final Context context;
    private final GameWorld world;
    private final GameSettings settings;

    private final ShaderProgram shader = new ShaderProgram();
    private final TextureManager textures = new TextureManager();
    private final ModelLibrary models = new ModelLibrary();

    // Offscreen FBO ALWAYS active (scales 50%/75%/100% + applies Bodycam Horror Post-Process!)
    private int screenW = 1280, screenH = 720;
    private int fboId = 0, fboColorTex = 0, fboDepthRb = 0;
    private int fboW = 0, fboH = 0;
    private float appliedResScale = -1f;
    private int dummyVao = 0;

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
        Matrix.perspectiveM(projM, 0, 68f, aspect, 0.10f, 75.0f);
        rebuildFboIfNeeded();
    }

    private void rebuildFboIfNeeded() {
        float scale = settings.resolutionScale;
        int tw = Math.max(160, Math.round(screenW * scale));
        int th = Math.max(90, Math.round(screenH * scale));
        if (Math.abs(scale - appliedResScale) < 0.01f && tw == fboW && th == fboH && fboId != 0) return;
        appliedResScale = scale;
        destroyFbo();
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

        // Re-upload static VBOs whenever a new procedural map seed is generated!
        world.map.uploadGpuMeshesIfNeeded();
        world.update(dt);
        rebuildFboIfNeeded();

        boolean useFbo = (fboId != 0);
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
            GLES30.glUniform1f(shader.blitTime, world.worldTime);
            GLES30.glUniform1f(shader.blitTerror, world.matchActive ? world.terrorLevel : 0.25f);
            float glitch = world.glitchFlash + (world.localPlayer().radiation > 60f ? (world.localPlayer().radiation - 60f) / 80f : 0f);
            GLES30.glUniform1f(shader.blitGlitch, Math3D.clamp(glitch, 0f, 1.0f));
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
            curCamX = (float) Math.sin(world.worldTime * 0.16f) * 10.5f;
            curCamY = 3.5f;
            curCamZ = 26.8f;
            yaw = 180f - (float) Math.sin(world.worldTime * 0.16f) * 20f;
            pitch = 10f;
            camSector = FactoryMap.SECTOR_GROUND;
        } else {
            curCamX = lp.x;
            curCamY = lp.y + lp.getEyeHeight();
            curCamZ = lp.z;
            float spd = (float) Math.sqrt(lp.vx * lp.vx + lp.vz * lp.vz);
            if (lp.onGround && spd > 0.4f) {
                curCamY += (float) Math.sin(world.worldTime * (lp.sprinting ? 13f : 9f)) * 0.050f;
            }
            if (world.screenShake > 0.01f) {
                curCamX += (float) Math.sin(world.worldTime * 55f) * world.screenShake * 0.14f;
                curCamY += (float) Math.cos(world.worldTime * 48f) * world.screenShake * 0.14f;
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

        // Creepy random industrial fluorescent sputter + computer power flicker!
        float flickerMul = 1.0f;
        if (world.floorPowerFlicker > 0f && ((int) (world.worldTime * 24f) % 3 == 0)) flickerMul = 0.22f;
        else if (camSector != FactoryMap.SECTOR_GROUND && Math.sin(world.worldTime * 19.0f) * Math.sin(world.worldTime * 7.3f) > 0.92f) {
            flickerMul = 0.40f;
        }

        float bolt = (camSector == FactoryMap.SECTOR_GROUND) ? world.lightningFlash : 0f;

        // === OPPRESSIVE SURVIVAL-HORROR LIGHTING PER ZONE ===
        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            // Pitch-black claustrophobic radioactive abyss!
            curFogR = 0.012f; curFogG = 0.020f; curFogB = 0.016f;
            curAmbR = 0.028f * flickerMul; curAmbG = 0.038f * flickerMul; curAmbB = 0.030f * flickerMul;
            curSkyR = 0.055f * flickerMul; curSkyG = 0.082f * flickerMul; curSkyB = 0.060f * flickerMul;
            curDirR = 0.045f; curDirG = 0.065f; curDirB = 0.048f;
            curFogEnd = Math.min(15.5f, settings.getFogEndDistance(camSector));
        } else if (camSector == FactoryMap.SECTOR_UPPER) {
            // Dark rusted cryogenic nightmare with cold cyan fog!
            curFogR = 0.045f; curFogG = 0.065f; curFogB = 0.085f;
            curAmbR = 0.062f * flickerMul; curAmbG = 0.070f * flickerMul; curAmbB = 0.086f * flickerMul;
            curSkyR = 0.11f * flickerMul; curSkyG = 0.16f * flickerMul; curSkyB = 0.22f * flickerMul;
            curDirR = 0.12f; curDirG = 0.14f; curDirB = 0.18f;
            curFogEnd = Math.min(19.0f, settings.getFogEndDistance(camSector));
        } else {
            // STORMY MIDNIGHT RAID! Deep blue-black night sky suddenly lit up by blinding lightning flashes!
            curFogR = 0.045f + bolt * 0.42f;
            curFogG = 0.060f + bolt * 0.48f;
            curFogB = 0.078f + bolt * 0.56f;
            curAmbR = 0.085f + bolt * 0.38f;
            curAmbG = 0.100f + bolt * 0.42f;
            curAmbB = 0.118f + bolt * 0.48f;
            curSkyR = 0.14f + bolt * 0.65f;
            curSkyG = 0.18f + bolt * 0.72f;
            curSkyB = 0.23f + bolt * 0.85f;
            curDirR = 0.16f + bolt * 0.95f;
            curDirG = 0.20f + bolt * 1.02f;
            curDirB = 0.26f + bolt * 1.15f;
            curFogEnd = settings.getFogEndDistance(camSector);
        }

        // Player tactical flashlight with electromagnetic Dinosaur interference flicker!
        if (!spectator && world.matchActive && lp.hasFlashlight && lp.flashlightOn) {
            float fl = world.flashlightFlickerMul;
            curFlashX = curCamX; curFlashY = curCamY - 0.1f; curFlashZ = curCamZ;
            curFlashDX = dirX; curFlashDY = dirY; curFlashDZ = dirZ;
            curFlashR = 1.65f * fl; curFlashG = 1.54f * fl; curFlashB = 1.32f * fl;
        } else {
            curFlashR = 0f; curFlashG = 0f; curFlashB = 0f;
        }

        int maxLights = settings.getMaxExtraLights();
        curLightCount = 0;
        for (FactoryMap.PointLight pl : world.map.staticLights) {
            if (pl.sector != camSector || curLightCount >= maxLights) continue;
            float pulse = pl.flickersOnPowerDraw ? flickerMul : (0.78f + 0.22f * (float) Math.sin(world.worldTime * 3.5f + pl.x));
            extraLightPos[curLightCount * 3] = pl.x;
            extraLightPos[curLightCount * 3 + 1] = pl.y;
            extraLightPos[curLightCount * 3 + 2] = pl.z;
            extraLightCol[curLightCount * 3] = pl.r * pulse;
            extraLightCol[curLightCount * 3 + 1] = pl.g * pulse;
            extraLightCol[curLightCount * 3 + 2] = pl.b * pulse;
            curLightCount++;
        }
        if (camSector == FactoryMap.SECTOR_SUBSOIL && curLightCount < maxLights) {
            for (FactoryMap.DripZone dz : world.map.dripZones) {
                if (dz.sparkFlash > 0.1f && curLightCount < maxLights) {
                    extraLightPos[curLightCount * 3] = dz.x;
                    extraLightPos[curLightCount * 3 + 1] = dz.floorY + 1.2f;
                    extraLightPos[curLightCount * 3 + 2] = dz.z;
                    extraLightCol[curLightCount * 3] = 1.9f * dz.sparkFlash;
                    extraLightCol[curLightCount * 3 + 1] = 1.6f * dz.sparkFlash;
                    extraLightCol[curLightCount * 3 + 2] = 0.7f * dz.sparkFlash;
                    curLightCount++;
                }
            }
        }

        GLES30.glClearColor(curFogR, curFogG, curFogB, 1.0f);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);

        // === 0. STORMY NIGHT SKY DOME WITH LIGHTNING FLASH ===
        if (camSector == FactoryMap.SECTOR_GROUND && models.skyDomeMesh != null) {
            GLES30.glDepthMask(false);
            GLES30.glDisable(GLES30.GL_CULL_FACE);
            GLES30.glUseProgram(shader.skyProg);
            Math3D.buildModelMatrix(modelM, curCamX, curCamY - 2f, curCamZ, 0f, 1f, 1f, 1f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.skyMVP, 1, false, mvpM, 0);
            GLES30.glUniform3f(shader.skyHorizon, 0.08f + bolt * 0.55f, 0.11f + bolt * 0.60f, 0.15f + bolt * 0.72f);
            GLES30.glUniform3f(shader.skyZenith, 0.015f + bolt * 0.25f, 0.025f + bolt * 0.30f, 0.045f + bolt * 0.42f);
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
                GLES30.glUniform1f(shader.uSpecPower, 0.55f);
                GLES30.glUniform1f(shader.uBumpStrength, 1.45f);
                GLES30.glUniform1f(shader.uWaterWave, 1.0f);
                GLES30.glUniform2f(shader.uUvOffset, world.worldTime * 0.015f, world.worldTime * 0.011f);
                bindTexPair(TextureManager.TEX_CEMENT_WATER);
                world.map.cementWaterMesh.draw();
            }
            if (world.map.chemLakeMesh != null) {
                GLES30.glUniform1f(shader.uSpecPower, 0.90f);
                GLES30.glUniform1f(shader.uBumpStrength, 1.55f);
                GLES30.glUniform1f(shader.uWaterWave, 2.0f);
                GLES30.glUniform2f(shader.uUvOffset, -world.worldTime * 0.022f, world.worldTime * 0.018f);
                bindTexPair(TextureManager.TEX_CHEM_LAKE);
                world.map.chemLakeMesh.draw();
            }
            GLES30.glUniform1f(shader.uWaterWave, 0f);
            GLES30.glUniform2f(shader.uUvOffset, 0f, 0f);
        }

        if (camSector == FactoryMap.SECTOR_UPPER || camSector == FactoryMap.SECTOR_GROUND) {
            GLES30.glUniform1f(shader.uSpecPower, 0.18f);
            GLES30.glUniform1f(shader.uBumpStrength, 1.45f);
            bindTexPair(TextureManager.TEX_FRAGILE);
            for (FactoryMap.FragileSlab slab : world.map.fragileSlabs) {
                if (slab.collapsed) continue;
                float shakeY = (slab.warningStage == 2) ? ((float) Math.sin(world.worldTime * 45f) * 0.04f) : 0f;
                Math3D.buildModelMatrix(modelM, slab.minX, slab.y + shakeY, slab.minZ, 0f,
                        slab.maxX - slab.minX, 1f, slab.maxZ - slab.minZ);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
                if (slab.warningStage == 2) GLES30.glUniform3f(shader.uTint, 1.35f, 0.52f, 0.42f);
                else if (slab.nearNitrogen) GLES30.glUniform3f(shader.uTint, 0.78f, 0.94f, 1.22f);
                else GLES30.glUniform3f(shader.uTint, 0.92f, 0.92f, 0.92f);
                models.slabMesh.draw();
            }
        }
        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            GLES30.glUniform1f(shader.uSpecPower, 0.25f);
            GLES30.glUniform1f(shader.uBumpStrength, 1.3f);
            bindTexPair(TextureManager.TEX_SUBSOIL);
            GLES30.glUniform3f(shader.uTint, 0.85f, 0.82f, 0.80f);
            for (FactoryMap.CollapseZone cz : world.map.collapseZones) {
                if (!cz.collapsed) continue;
                Math3D.buildModelMatrix(modelM, cz.cx, cz.y, cz.cz, 0f, 1f, 1f, 1f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uModel, 1, false, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.uMVP, 1, false, mvpM, 0);
                models.boulderMesh.draw();
            }
        }

        // === 2. ALL 38 PROCEDURAL STATIC 3D PROPS, VEHICLES & LOOT ===
        setupModelShader();
        drawProceduralPropsAndLoot(camSector);

        // === 3. ALL 5 SKELETALLY-ANIMATED CHARACTERS & DINOSAURS ===
        setupAnimShader();
        drawAnimatedCharacters(camSector);

        // === 4. SOFT CONTACT SHADOWS ===
        drawContactShadows(camSector);

        // === 5. VOLUMETRIC MOONBEAMS, FLASHLIGHT CONES, GLOWING PREDATOR EYES & PARTICLES ===
        drawAdditiveFX(camSector);

        // === 6. FIRST-PERSON VIEWMODEL ===
        if (!spectator && world.matchActive && lp.status == GameWorld.STATUS_ALIVE) {
            drawFirstPersonViewmodel(lp);
        }
    }

    private void setupWorldShader() {
        GLES30.glUseProgram(shader.worldProg);
        GLES30.glUniform3f(shader.uAmbient, curAmbR, curAmbG, curAmbB);
        GLES30.glUniform3f(shader.uSkyBounce, curSkyR, curSkyG, curSkyB);
        GLES30.glUniform3f(shader.uDirLightDir, 0.35f, 0.85f, 0.42f);
        GLES30.glUniform3f(shader.uDirLightColor, curDirR, curDirG, curDirB);
        GLES30.glUniform3f(shader.uFogColor, curFogR, curFogG, curFogB);
        GLES30.glUniform1f(shader.uFogStart, 2.6f);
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
        GLES30.glUniform3f(shader.mDirLightDir, 0.35f, 0.85f, 0.42f);
        GLES30.glUniform3f(shader.mDirLightColor, curDirR, curDirG, curDirB);
        GLES30.glUniform3f(shader.mFogColor, curFogR, curFogG, curFogB);
        GLES30.glUniform1f(shader.mFogStart, 2.6f);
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
        GLES30.glUniform3f(shader.aDirLightDir, 0.35f, 0.85f, 0.42f);
        GLES30.glUniform3f(shader.aDirLightColor, curDirR, curDirG, curDirB);
        GLES30.glUniform3f(shader.aFogColor, curFogR, curFogG, curFogB);
        GLES30.glUniform1f(shader.aFogStart, 2.6f);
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
        GLES30.glUniform3f(shader.uTint, 0.92f, 0.92f, 0.92f);
        GLES30.glUniform1f(shader.uWaterWave, 0f);

        GpuMesh[] batch = world.map.sectorMeshes[sector];
        for (int t = 0; t < TextureManager.TEX_COUNT; t++) {
            if (batch[t] != null) {
                float spec = (t == TextureManager.TEX_FROST || t == TextureManager.TEX_GOLD) ? 0.70f
                        : ((t == TextureManager.TEX_SUBSOIL || t == TextureManager.TEX_RUST) ? 0.38f : 0.12f);
                float bump = (t == TextureManager.TEX_SIGN_ZEPASA || t == TextureManager.TEX_SIGN_LAB) ? 0.55f : 1.35f;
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

    private void drawProceduralPropsAndLoot(int camSector) {
        // 1. All procedural 3D props generated for this seed in active sector!
        for (int i = 0; i < world.map.props.size(); i++) {
            FactoryMap.PropPlacement pp = world.map.props.get(i);
            if (pp.sector != camSector) continue;
            if (pp.kind >= 0 && pp.kind < models.propMeshes.length) {
                drawZMesh(models.propMeshes[pp.kind], pp.x, pp.y, pp.z, pp.yaw, pp.sx, pp.sy, pp.sz, pp.r, pp.g, pp.b, pp.spec);
            }
        }

        // 2. Ground Floor overgrown 3D bushes & tall grass
        if (camSector == FactoryMap.SECTOR_GROUND) {
            for (int i = 0; i < world.map.grassPatches.size(); i++) {
                FactoryMap.GrassPatch gp = world.map.grassPatches.get(i);
                float sway = gp.swayAmount * (float) Math.sin(world.worldTime * 18f + i) * 8f;
                drawZMesh(models.bush, gp.cx, gp.y, gp.cz, i * 47f + sway, 1.05f, 0.95f, 1.05f, 0.85f, 0.90f, 0.82f, 0.06f);
                drawZMesh(models.tallGrass, gp.cx + 1.2f, gp.y, gp.cz - 0.8f, i * 73f - sway, 1.2f, 1.1f, 1.2f, 0.85f, 0.92f, 0.80f, 0.05f);
            }
        }

        // 3. Subsoil Vacuum Pods
        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            for (FactoryMap.VacuumChamber vc : world.map.vacuumChambers) {
                drawZMesh(models.vacuumPod, vc.x, vc.y, vc.z, 90f,
                        1f, vc.sealed ? 1f : 0.35f, 1f,
                        vc.sealed ? 0.85f : 0.42f, vc.sealed ? 1.18f : 0.46f, vc.sealed ? 1.30f : 0.50f, 0.70f);
            }
        }

        // 4. Supercomputer Mainframe Terminals
        for (FactoryMap.ComputerTerminal ct : world.map.terminals) {
            if (ct.sector != camSector) continue;
            float r = ct.damagedByWater ? 0.50f : (ct.poweredOn ? 0.82f : 0.92f);
            float g = ct.damagedByWater ? 0.42f : (ct.poweredOn ? 1.38f : 0.92f);
            float b = ct.damagedByWater ? 0.40f : (ct.poweredOn ? 0.90f : 0.92f);
            drawZMesh(models.terminalLarge, ct.x, ct.y, ct.z, 0f, 1f, 1f, 1f, r, g, b, 0.45f);
        }

        // 5. All Loot & Equipment Items
        for (LootItem it : world.lootItems) {
            if (it.extracted || it.sunk || it.sector != camSector) continue;
            if (it.pickedUp && it.carrierId == world.localPlayerId && world.localPlayer().status == GameWorld.STATUS_ALIVE) continue;
            GpuMesh mesh = models.getLootMesh(it.type);
            float bob = it.pickedUp ? 0f : (float) Math.sin(world.worldTime * 2.4f + it.id) * 0.03f;
            float rot = it.pickedUp ? 0f : (world.worldTime * 26f + it.id * 45f);
            float spec = (it.type == LootItem.TYPE_RELOGIO_OURO || it.type == LootItem.TYPE_NUCLEO_VACUO) ? 0.90f : 0.35f;
            float tr = 1f, tg = 1f, tb = 1f;
            if (it.type == LootItem.TYPE_RELOGIO_OURO && it.alarmTimer > 0f) {
                tr = 1.55f + 0.5f * (float) Math.sin(world.worldTime * 26f);
            }
            drawZMesh(mesh, it.x, it.y + bob, it.z, rot, 1.15f, 1.15f, 1.15f, tr, tg, tb, spec);
        }
    }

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
                GLES30.glUniform3f(shader.aTint, e.aiState == GameWorld.AI_CHASE ? 1.15f : 0.92f, 0.92f, 1.0f);
                GLES30.glUniform1f(shader.aSpecPower, 0.40f);
                models.animPolice.draw(shader, clip, animTime);
            } else if (e.kind == GameWorld.ENEMY_SNAKE) {
                float d = Math3D.dist(e.x, e.y, e.z, lp.x, lp.y, lp.z);
                int clip = (e.aiState == GameWorld.AI_FROZEN) ? 2 : (d < 2.6f ? 1 : 0);
                float animTime = (e.aiState == GameWorld.AI_FROZEN) ? 0.0f : (world.worldTime * 1.3f + e.id);
                if (e.aiState == GameWorld.AI_FROZEN) {
                    GLES30.glUniform3f(shader.aTint, 0.55f, 0.92f, 1.48f);
                    GLES30.glUniform1f(shader.aSpecPower, 0.78f);
                } else {
                    GLES30.glUniform3f(shader.aTint, 0.95f, 0.92f, 0.78f);
                    GLES30.glUniform1f(shader.aSpecPower, 0.45f);
                }
                models.animSnake.draw(shader, clip, animTime);
            } else {
                float d = Math3D.dist(e.x, e.y, e.z, lp.x, lp.y, lp.z);
                int clip = (d < 3.4f) ? 2 : (e.aiState == GameWorld.AI_CHASE ? 1 : 0);
                float animTime = world.worldTime * (clip == 1 ? 1.38f : 1.0f) + e.id * 2.1f;
                GLES30.glUniform3f(shader.aTint, 0.82f, 1.12f, 0.74f);
                GLES30.glUniform1f(shader.aSpecPower, 0.55f);
                AnimatedMesh dino = (e.id % 2 == 0) ? models.animCreature : models.animCreatureBoss;
                dino.draw(shader, clip, animTime);
            }
        }

        for (GameWorld.PlayerState p : world.players) {
            if (!p.active || p.id == world.localPlayerId || p.status != GameWorld.STATUS_ALIVE) continue;
            if (p.getSector() != camSector) continue;
            float spd = (float) Math.sqrt(p.vx * p.vx + p.vz * p.vz);
            int clip = (spd > 4.8f) ? 1 : (spd > 0.35f ? 0 : 2);
            Math3D.buildModelMatrix(modelM, p.x, p.y, p.z, p.yawDeg, 1f, p.crouching ? 0.68f : 1f, 1f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.aModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.aMVP, 1, false, mvpM, 0);
            GLES30.glUniform3f(shader.aTint, 0.92f, 0.92f, 0.92f);
            GLES30.glUniform1f(shader.aSpecPower, 0.30f);
            models.animTeammate.draw(shader, clip, world.worldTime + p.id);
        }
    }

    private void drawContactShadows(int camSector) {
        GLES30.glUseProgram(shader.fxProg);
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA);
        GLES30.glDepthMask(false);
        GLES30.glUniform4f(shader.fxColor, 0.01f, 0.01f, 0.01f, 0.52f);

        for (GameWorld.EnemyState e : world.enemies) {
            if (e.homeSector != camSector) continue;
            float r = (e.kind == GameWorld.ENEMY_CREATURE) ? 1.55f : (e.kind == GameWorld.ENEMY_POLICE ? 0.68f : 0.48f);
            drawShadowDisk(e.x, e.y, e.z, r, r);
        }
        if (camSector == FactoryMap.SECTOR_GROUND) {
            drawShadowDisk(0.0f, FactoryMap.Y_GROUND, 25.4f, 3.2f, 1.6f);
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
        GLES30.glUniform3f(shader.mAmbient, 0.28f, 0.30f, 0.32f);
        GLES30.glUniform3f(shader.mSkyBounce, 0.48f, 0.50f, 0.52f);

        float spd = (float) Math.sqrt(lp.vx * lp.vx + lp.vz * lp.vz);
        float terrorJitter = world.terrorLevel > 0.45f ? (float) Math.sin(world.worldTime * 34f) * (world.terrorLevel - 0.45f) * 0.012f : 0f;
        float swayX = ((lp.onGround && spd > 0.3f) ? (float) Math.cos(world.worldTime * 8.0f) * 0.018f : 0f) + terrorJitter;
        float swayY = ((lp.onGround && spd > 0.3f) ? (float) Math.sin(world.worldTime * 16.0f) * 0.014f : 0f) + terrorJitter * 0.7f;

        if (lp.hasFlashlight && models.eqFlashlight != null) {
            Matrix.setIdentityM(modelM, 0);
            Matrix.translateM(modelM, 0, 0.27f + swayX, -0.25f + swayY, -0.46f);
            Matrix.rotateM(modelM, 0, -76f, 1f, 0f, 0f);
            Matrix.rotateM(modelM, 0, -8f, 0f, 0f, 1f);
            Matrix.scaleM(modelM, 0, 0.78f, 0.78f, 0.78f);
            Matrix.multiplyMM(mvpM, 0, projM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.mModel, 1, false, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.mMVP, 1, false, mvpM, 0);
            float fl = lp.flashlightOn ? (1.18f * world.flashlightFlickerMul) : 0.55f;
            GLES30.glUniform3f(shader.mTint, fl, fl, fl * 0.95f);
            GLES30.glUniform1f(shader.mSpecPower, 0.65f);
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
                GLES30.glUniform3f(shader.mTint, 1.0f, 1.0f, 1.0f);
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
            GLES30.glUniform3f(shader.mTint, 1.15f, 1.08f, 0.85f);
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

        // 1. Eerie cold moonlight / lightning shafts streaming through broken Ground Floor windows!
        if (camSector == FactoryMap.SECTOR_GROUND && models.sunbeamMesh != null) {
            float b = 0.08f + world.lightningFlash * 0.25f;
            GLES30.glUniform4f(shader.fxColor, b * 0.78f, b * 0.90f, b * 1.15f, 0.22f);
            for (float sx : new float[]{-8.5f, 0.0f, 8.5f}) {
                Math3D.buildModelMatrix(modelM, sx, FactoryMap.Y_GROUND, 13.8f, 0f, 1f, 1f, 1f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                models.sunbeamMesh.draw();
            }
        }

        // 2. Sweeping Police spotlight beams & Piercing Glowing Dinosaur Predator Eyes in the dark!
        for (GameWorld.EnemyState e : world.enemies) {
            if (e.kind == GameWorld.ENEMY_POLICE && camSector == FactoryMap.SECTOR_GROUND) {
                Math3D.buildModelMatrix(modelM, e.x, e.y + 1.28f, e.z, e.yawDeg + 180f, 1f, 1f, 1f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                GLES30.glUniform4f(shader.fxColor,
                        e.aiState == GameWorld.AI_CHASE ? 0.52f : 0.26f,
                        e.aiState == GameWorld.AI_CHASE ? 0.10f : 0.26f,
                        e.aiState == GameWorld.AI_CHASE ? 0.08f : 0.20f, 0.32f);
                models.coneMesh.draw();
            } else if (e.kind == GameWorld.ENEMY_CREATURE && camSector == FactoryMap.SECTOR_SUBSOIL) {
                // Two glowing yellow-green predator eyes staring out of the pitch-black Subsoil!
                float rad = e.yawDeg * Math3D.DEG2RAD;
                float eyeH = (e.id % 2 == 0) ? 1.55f : 1.98f;
                float eyeFwd = (e.id % 2 == 0) ? 1.15f : 1.45f;
                Math3D.buildModelMatrix(modelM,
                        e.x + (float) Math.sin(rad) * eyeFwd,
                        e.y + eyeH,
                        e.z + (float) Math.cos(rad) * eyeFwd,
                        e.yawDeg, 1f, 1f, 1f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                GLES30.glUniform4f(shader.fxColor, 0.55f, 1.0f, 0.18f, 0.95f);
                models.eyeGlowMesh.draw();
            }
        }

        // 3. Teammate flashlight cones
        for (GameWorld.PlayerState p : world.players) {
            if (!p.active || p.id == world.localPlayerId || p.status != GameWorld.STATUS_ALIVE || !p.flashlightOn) continue;
            if (p.getSector() != camSector) continue;
            Math3D.buildModelMatrix(modelM, p.x, p.y + p.getEyeHeight() - 0.1f, p.z, p.yawDeg + 180f, 0.8f, 0.8f, 0.8f);
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
            GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
            GLES30.glUniform4f(shader.fxColor, 0.26f, 0.26f, 0.20f, 0.28f);
            models.coneMesh.draw();
        }

        // 4. Subsoil drips
        if (camSector == FactoryMap.SECTOR_SUBSOIL) {
            for (FactoryMap.DripZone dz : world.map.dripZones) {
                Math3D.buildModelMatrix(modelM, dz.x, dz.dropY, dz.z, 0f, 0.08f, 0.28f, 0.08f);
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0);
                GLES30.glUniformMatrix4fv(shader.fxMVP, 1, false, mvpM, 0);
                GLES30.glUniform4f(shader.fxColor, 0.55f, 0.78f, 0.85f, 0.80f);
                models.particleMesh.draw();
            }
        }

        // 5. Vault beacons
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
