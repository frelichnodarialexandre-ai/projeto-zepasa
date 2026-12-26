package com.zepasa.game;

import android.opengl.GLES30;
import android.util.Log;

/**
 * Ultra-Realistic Mobile PBR OpenGL ES 3.0 Shaders (v2.0.0):
 * - worldProg: Tangent-Space Normal-Mapped PBR + ACES Filmic Tone Mapping + Volumetric Flashlight
 * - modelProg: PBR Vertex-Color Shader with Fresnel & Rim Light for 32 static CC0 3D models
 * - animProg:  GPU Vertex-Morph Skeletal Animation PBR Shader for 5 animated characters/dinosaurs
 * - skyProg:   Atmospheric overcast sky dome gradient
 * - fxProg:    Soft contact shadows, volumetric window sunbeams, flashlight cones, sparks, mist
 * - blitProg:  Offscreen FBO resolution scaler (50%/75%/100%)
 */
public final class ShaderProgram {
    private static final String TAG = "ZepasaShader";

    public int worldProg;
    public int modelProg;
    public int animProg;
    public int fxProg;
    public int skyProg;
    public int blitProg;

    // World shader uniforms
    public int uMVP, uModel, uUvOffset, uTint, uSpecPower, uBumpStrength;
    public int uAmbient, uSkyBounce, uDirLightDir, uDirLightColor;
    public int uFlashPos, uFlashDir, uFlashColor;
    public int uExtraLightPos, uExtraLightColor, uExtraLightCount;
    public int uFogColor, uFogStart, uFogEnd, uCamPos;
    public int uWaterWave, uTime, uTex, uNormalTex;

    // Static 3D Model shader uniforms
    public int mMVP, mModel, mTint, mSpecPower;
    public int mAmbient, mSkyBounce, mDirLightDir, mDirLightColor;
    public int mFlashPos, mFlashDir, mFlashColor;
    public int mExtraLightPos, mExtraLightColor, mExtraLightCount;
    public int mFogColor, mFogStart, mFogEnd, mCamPos;

    // Animated GPU Morph Skeletal Shader uniforms
    public int aMVP, aModel, aMorphT, aPosScale, aTint, aSpecPower;
    public int aAmbient, aSkyBounce, aDirLightDir, aDirLightColor;
    public int aFlashPos, aFlashDir, aFlashColor;
    public int aExtraLightPos, aExtraLightColor, aExtraLightCount;
    public int aFogColor, aFogStart, aFogEnd, aCamPos;

    // FX, Sky, Blit Post-Process uniforms
    public int fxMVP, fxColor;
    public int skyMVP, skyHorizon, skyZenith;
    public int blitTex, blitTime, blitTerror, blitGlitch;

    private static final String ACES_GLSL =
            "vec3 acesToneMap(vec3 x) {\n" +
            "    return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);\n" +
            "}\n";

    private static final String WORLD_VERT =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "layout(location = 0) in vec3 aPos;\n" +
            "layout(location = 1) in vec3 aNormal;\n" +
            "layout(location = 2) in vec2 aUv;\n" +
            "layout(location = 3) in float aShade;\n" +
            "uniform mat4 uMVP;\n" +
            "uniform mat4 uModel;\n" +
            "uniform vec2 uUvOffset;\n" +
            "out vec3 vWorldPos;\n" +
            "out vec3 vNormal;\n" +
            "out vec2 vUv;\n" +
            "out float vShade;\n" +
            "void main() {\n" +
            "    vec4 wp = uModel * vec4(aPos, 1.0);\n" +
            "    vWorldPos = wp.xyz;\n" +
            "    vNormal = normalize(mat3(uModel) * aNormal);\n" +
            "    vUv = aUv + uUvOffset;\n" +
            "    vShade = aShade;\n" +
            "    gl_Position = uMVP * vec4(aPos, 1.0);\n" +
            "}\n";

    private static final String WORLD_FRAG =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "in highp vec3 vWorldPos;\n" +
            "in vec3 vNormal;\n" +
            "in vec2 vUv;\n" +
            "in float vShade;\n" +
            "uniform sampler2D uTex;\n" +
            "uniform sampler2D uNormalTex;\n" +
            "uniform vec3 uTint;\n" +
            "uniform float uSpecPower;\n" +
            "uniform float uBumpStrength;\n" +
            "uniform vec3 uAmbient;\n" +
            "uniform vec3 uSkyBounce;\n" +
            "uniform vec3 uDirLightDir;\n" +
            "uniform vec3 uDirLightColor;\n" +
            "uniform highp vec3 uFlashPos;\n" +
            "uniform vec3 uFlashDir;\n" +
            "uniform vec3 uFlashColor;\n" +
            "uniform highp vec3 uExtraLightPos[4];\n" +
            "uniform vec3 uExtraLightColor[4];\n" +
            "uniform int uExtraLightCount;\n" +
            "uniform vec3 uFogColor;\n" +
            "uniform float uFogStart;\n" +
            "uniform float uFogEnd;\n" +
            "uniform highp vec3 uCamPos;\n" +
            "uniform float uWaterWave;\n" +
            "uniform highp float uTime;\n" +
            "out vec4 fragColor;\n" +
            ACES_GLSL +
            "void main() {\n" +
            "    vec2 uv = vUv;\n" +
            "    vec3 geomN = normalize(vNormal);\n" +
            "    vec3 V = normalize(uCamPos - vWorldPos);\n" +
            "    // Analytical orthogonal TBN basis for crisp normal-mapped brickwork, concrete & wet surfaces!\n" +
            "    vec3 upRef = abs(geomN.y) < 0.92 ? vec3(0.0, 1.0, 0.0) : vec3(0.0, 0.0, 1.0);\n" +
            "    vec3 T = normalize(cross(upRef, geomN));\n" +
            "    vec3 B = cross(geomN, T);\n" +
            "    if (uWaterWave > 0.5) {\n" +
            "        float w1 = sin(vWorldPos.x * 1.6 + uTime * 1.2) * 0.020;\n" +
            "        float w2 = cos(vWorldPos.z * 1.8 - uTime * 0.95) * 0.020;\n" +
            "        uv += vec2(w1, w2);\n" +
            "    }\n" +
            "    vec3 nSample = texture(uNormalTex, uv).rgb * 2.0 - 1.0;\n" +
            "    nSample.xy *= uBumpStrength;\n" +
            "    vec3 N = normalize(T * nSample.x + B * nSample.y + geomN * max(nSample.z, 0.1));\n" +
            "    vec3 albedo = texture(uTex, uv).rgb * uTint;\n" +
            "    float hemi = N.y * 0.5 + 0.5;\n" +
            "    vec3 amb = mix(uAmbient * 0.52, uSkyBounce, hemi);\n" +
            "    float ndl = max(dot(N, uDirLightDir), 0.0);\n" +
            "    vec3 light = (amb + uDirLightColor * ndl) * vShade;\n" +
            "    float fres = pow(1.0 - max(dot(N, V), 0.0), 4.0);\n" +
            "    vec3 spec = vec3(0.0);\n" +
            "    if (uSpecPower > 0.01) {\n" +
            "        vec3 H = normalize(uDirLightDir + V);\n" +
            "        spec += uDirLightColor * (pow(max(dot(N, H), 0.0), 28.0) * (uSpecPower + fres * 0.35));\n" +
            "    }\n" +
            "    // High-contrast realistic tactical flashlight beam\n" +
            "    if (dot(uFlashColor, uFlashColor) > 0.001) {\n" +
            "        vec3 toFrag = vWorldPos - uFlashPos;\n" +
            "        float dist = length(toFrag);\n" +
            "        if (dist < 26.0) {\n" +
            "            vec3 L = -toFrag / max(dist, 0.001);\n" +
            "            float spot = dot(-L, uFlashDir);\n" +
            "            float outerCone = smoothstep(0.72, 0.94, spot);\n" +
            "            float hotCore = smoothstep(0.92, 0.99, spot) * 0.65;\n" +
            "            float att = 1.0 / (1.0 + 0.07 * dist + 0.018 * dist * dist);\n" +
            "            float beam = (outerCone + hotCore) * att;\n" +
            "            light += uFlashColor * (beam * max(dot(N, L), 0.12) * 2.65);\n" +
            "            if (uSpecPower > 0.01) {\n" +
            "                vec3 Hf = normalize(L + V);\n" +
            "                spec += uFlashColor * (pow(max(dot(N, Hf), 0.0), 32.0) * beam * (uSpecPower + fres * 0.4) * 2.1);\n" +
            "            }\n" +
            "        }\n" +
            "    }\n" +
            "    for (int i = 0; i < 4; i++) {\n" +
            "        if (i >= uExtraLightCount) break;\n" +
            "        vec3 toL = uExtraLightPos[i] - vWorldPos;\n" +
            "        float d2 = dot(toL, toL);\n" +
            "        if (d2 < 175.0) {\n" +
            "            float d = sqrt(d2);\n" +
            "            vec3 L = toL / max(d, 0.001);\n" +
            "            float att = 1.0 / (1.0 + 0.14 * d + 0.045 * d2);\n" +
            "            light += uExtraLightColor[i] * (att * max(dot(N, L), 0.18));\n" +
            "            if (uSpecPower > 0.05) {\n" +
            "                vec3 Hl = normalize(L + V);\n" +
            "                spec += uExtraLightColor[i] * (pow(max(dot(N, Hl), 0.0), 24.0) * att * uSpecPower);\n" +
            "            }\n" +
            "        }\n" +
            "    }\n" +
            "    vec3 color = albedo * light + spec;\n" +
            "    if (uWaterWave > 1.5) {\n" +
            "        color += vec3(0.08, 0.17, 0.03) * (0.55 + fres * 1.8);\n" +
            "    } else if (uWaterWave > 0.5) {\n" +
            "        // Wet grey cement-sludge Fresnel sheen\n" +
            "        color += uSkyBounce * (fres * 0.28);\n" +
            "    }\n" +
            "    float camDist = length(vWorldPos - uCamPos);\n" +
            "    float fogFactor = clamp((camDist - uFogStart) / max(uFogEnd - uFogStart, 0.1), 0.0, 1.0);\n" +
            "    fogFactor = fogFactor * fogFactor * (3.0 - 2.0 * fogFactor);\n" +
            "    color = mix(color, uFogColor, fogFactor);\n" +
            "    fragColor = vec4(acesToneMap(color * 1.18), 1.0);\n" +
            "}\n";

    private static final String MODEL_VERT =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "layout(location = 0) in vec3 aPos;\n" +
            "layout(location = 1) in vec3 aNormal;\n" +
            "layout(location = 2) in vec3 aColor;\n" +
            "uniform mat4 uMVP;\n" +
            "uniform mat4 uModel;\n" +
            "out vec3 vWorldPos;\n" +
            "out vec3 vNormal;\n" +
            "out vec3 vColor;\n" +
            "void main() {\n" +
            "    vec4 wp = uModel * vec4(aPos, 1.0);\n" +
            "    vWorldPos = wp.xyz;\n" +
            "    vNormal = normalize(mat3(uModel) * aNormal);\n" +
            "    vColor = aColor;\n" +
            "    gl_Position = uMVP * vec4(aPos, 1.0);\n" +
            "}\n";

    private static final String ANIM_VERT =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "layout(location = 0) in vec3 aPos0;\n" +
            "layout(location = 1) in vec3 aNorm0;\n" +
            "layout(location = 2) in vec3 aPos1;\n" +
            "layout(location = 3) in vec3 aNorm1;\n" +
            "layout(location = 4) in vec3 aColor;\n" +
            "uniform mat4 uMVP;\n" +
            "uniform mat4 uModel;\n" +
            "uniform float uMorphT;\n" +
            "uniform float uPosScale;\n" +
            "out vec3 vWorldPos;\n" +
            "out vec3 vNormal;\n" +
            "out vec3 vColor;\n" +
            "void main() {\n" +
            "    vec3 pos = mix(aPos0, aPos1, uMorphT) * uPosScale;\n" +
            "    vec3 nrm = normalize(mix(aNorm0, aNorm1, uMorphT));\n" +
            "    vec4 wp = uModel * vec4(pos, 1.0);\n" +
            "    vWorldPos = wp.xyz;\n" +
            "    vNormal = normalize(mat3(uModel) * nrm);\n" +
            "    vColor = aColor;\n" +
            "    gl_Position = uMVP * vec4(pos, 1.0);\n" +
            "}\n";

    private static final String MODEL_FRAG =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "in highp vec3 vWorldPos;\n" +
            "in vec3 vNormal;\n" +
            "in vec3 vColor;\n" +
            "uniform vec3 uTint;\n" +
            "uniform float uSpecPower;\n" +
            "uniform vec3 uAmbient;\n" +
            "uniform vec3 uSkyBounce;\n" +
            "uniform vec3 uDirLightDir;\n" +
            "uniform vec3 uDirLightColor;\n" +
            "uniform highp vec3 uFlashPos;\n" +
            "uniform vec3 uFlashDir;\n" +
            "uniform vec3 uFlashColor;\n" +
            "uniform highp vec3 uExtraLightPos[4];\n" +
            "uniform vec3 uExtraLightColor[4];\n" +
            "uniform int uExtraLightCount;\n" +
            "uniform vec3 uFogColor;\n" +
            "uniform float uFogStart;\n" +
            "uniform float uFogEnd;\n" +
            "uniform highp vec3 uCamPos;\n" +
            "out vec4 fragColor;\n" +
            ACES_GLSL +
            "void main() {\n" +
            "    vec3 N = normalize(vNormal);\n" +
            "    vec3 V = normalize(uCamPos - vWorldPos);\n" +
            "    vec3 albedo = vColor * uTint;\n" +
            "    float hemi = N.y * 0.5 + 0.5;\n" +
            "    vec3 amb = mix(uAmbient * 0.62, uSkyBounce * 1.12, hemi);\n" +
            "    float ndl = max(dot(N, uDirLightDir), 0.0);\n" +
            "    vec3 light = amb + uDirLightColor * ndl;\n" +
            "    float fres = pow(1.0 - max(dot(N, V), 0.0), 3.2);\n" +
            "    light += uSkyBounce * (fres * 0.22);\n" +
            "    vec3 spec = vec3(0.0);\n" +
            "    if (uSpecPower > 0.01) {\n" +
            "        vec3 H = normalize(uDirLightDir + V);\n" +
            "        spec += uDirLightColor * (pow(max(dot(N, H), 0.0), 26.0) * (uSpecPower + fres * 0.3));\n" +
            "    }\n" +
            "    if (dot(uFlashColor, uFlashColor) > 0.001) {\n" +
            "        vec3 toFrag = vWorldPos - uFlashPos;\n" +
            "        float dist = length(toFrag);\n" +
            "        if (dist < 26.0) {\n" +
            "            vec3 L = -toFrag / max(dist, 0.001);\n" +
            "            float spot = dot(-L, uFlashDir);\n" +
            "            float beam = (smoothstep(0.72, 0.94, spot) + smoothstep(0.92, 0.99, spot) * 0.6) / (1.0 + 0.07 * dist + 0.018 * dist * dist);\n" +
            "            light += uFlashColor * (beam * max(dot(N, L), 0.20) * 2.65);\n" +
            "            if (uSpecPower > 0.01) {\n" +
            "                vec3 Hf = normalize(L + V);\n" +
            "                spec += uFlashColor * (pow(max(dot(N, Hf), 0.0), 28.0) * beam * uSpecPower * 1.8);\n" +
            "            }\n" +
            "        }\n" +
            "    }\n" +
            "    for (int i = 0; i < 4; i++) {\n" +
            "        if (i >= uExtraLightCount) break;\n" +
            "        vec3 toL = uExtraLightPos[i] - vWorldPos;\n" +
            "        float d2 = dot(toL, toL);\n" +
            "        if (d2 < 175.0) {\n" +
            "            float d = sqrt(d2);\n" +
            "            float att = 1.0 / (1.0 + 0.14 * d + 0.045 * d2);\n" +
            "            light += uExtraLightColor[i] * (att * max(dot(N, toL / max(d, 0.001)), 0.24));\n" +
            "        }\n" +
            "    }\n" +
            "    vec3 color = albedo * light + spec;\n" +
            "    float camDist = length(vWorldPos - uCamPos);\n" +
            "    float fogFactor = clamp((camDist - uFogStart) / max(uFogEnd - uFogStart, 0.1), 0.0, 1.0);\n" +
            "    fogFactor = fogFactor * fogFactor * (3.0 - 2.0 * fogFactor);\n" +
            "    color = mix(color, uFogColor, fogFactor);\n" +
            "    fragColor = vec4(acesToneMap(color * 1.18), 1.0);\n" +
            "}\n";

    private static final String FX_VERT =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "layout(location = 0) in vec3 aPos;\n" +
            "uniform mat4 uMVP;\n" +
            "void main() { gl_Position = uMVP * vec4(aPos, 1.0); }\n";

    private static final String FX_FRAG =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "uniform vec4 uColor;\n" +
            "out vec4 fragColor;\n" +
            "void main() { fragColor = uColor; }\n";

    private static final String SKY_VERT =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "layout(location = 0) in vec3 aPos;\n" +
            "layout(location = 3) in float aShade;\n" +
            "uniform mat4 uMVP;\n" +
            "out float vGrad;\n" +
            "void main() { vGrad = aShade; gl_Position = uMVP * vec4(aPos, 1.0); }\n";

    private static final String SKY_FRAG =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "in float vGrad;\n" +
            "uniform vec3 uHorizon;\n" +
            "uniform vec3 uZenith;\n" +
            "out vec4 fragColor;\n" +
            "void main() { fragColor = vec4(mix(uHorizon, uZenith, clamp(vGrad, 0.0, 1.0)), 1.0); }\n";

    private static final String BLIT_VERT =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "out vec2 vUv;\n" +
            "void main() {\n" +
            "    vec2 p = vec2((gl_VertexID == 1) ? 3.0 : -1.0, (gl_VertexID == 2) ? 3.0 : -1.0);\n" +
            "    vUv = p * 0.5 + 0.5;\n" +
            "    gl_Position = vec4(p, 0.0, 1.0);\n" +
            "}\n";

    private static final String BLIT_FRAG =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "in vec2 vUv;\n" +
            "uniform sampler2D uTex;\n" +
            "uniform highp float uTime;\n" +
            "uniform float uTerror;\n" +
            "uniform float uGlitch;\n" +
            "out vec4 fragColor;\n" +
            "void main() {\n" +
            "    vec2 uv = vUv;\n" +
            "    // Glitch tear on jumpscare / high radiation\n" +
            "    if (uGlitch > 0.02) {\n" +
            "        float tear = sin(uv.y * 95.0 + uTime * 60.0) * 0.008 * uGlitch;\n" +
            "        uv.x = clamp(uv.x + tear, 0.0, 1.0);\n" +
            "    }\n" +
            "    // Subtle chromatic aberration (intensifies with terror & glitch)\n" +
            "    vec2 d = uv - vec2(0.5);\n" +
            "    float ca = (0.0014 + uTerror * 0.0032 + uGlitch * 0.009) * length(d);\n" +
            "    float r = texture(uTex, clamp(uv + d * ca, 0.0, 1.0)).r;\n" +
            "    float g = texture(uTex, uv).g;\n" +
            "    float b = texture(uTex, clamp(uv - d * ca, 0.0, 1.0)).b;\n" +
            "    vec3 col = vec3(r, g, b);\n" +
            "    // Cold gritty survival-horror color grading (desaturated teal shadows + warm rust mids)\n" +
            "    float luma = dot(col, vec3(0.299, 0.587, 0.114));\n" +
            "    col = mix(vec3(luma), col, 0.80);\n" +
            "    col *= vec3(0.95, 0.99, 1.04);\n" +
            "    // Bodycam sensor film grain (gives dark surfaces gritty photographic texture!)\n" +
            "    float n = fract(sin(dot(uv * vec2(420.0, 260.0) + vec2(uTime * 17.3, uTime * 31.7), vec2(12.9898, 78.233))) * 43758.5453);\n" +
            "    col += (n - 0.5) * (0.042 + uTerror * 0.045 + uGlitch * 0.09);\n" +
            "    // Creeping dark horror vignette tightening with heartbeat/terror\n" +
            "    float rad = length(d * vec2(1.18, 1.05));\n" +
            "    float vig = 1.0 - smoothstep(0.38 - uTerror * 0.14, 0.92 - uTerror * 0.16, rad);\n" +
            "    col *= mix(0.22, 1.0, vig);\n" +
            "    // Subtle panic crimson edge pulse when terror is extreme\n" +
            "    if (uTerror > 0.55) {\n" +
            "        col.r += (1.0 - vig) * (uTerror - 0.55) * 0.42;\n" +
            "    }\n" +
            "    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);\n" +
            "}\n";

    public void init() {
        worldProg = link(WORLD_VERT, WORLD_FRAG);
        uMVP = GLES30.glGetUniformLocation(worldProg, "uMVP");
        uModel = GLES30.glGetUniformLocation(worldProg, "uModel");
        uUvOffset = GLES30.glGetUniformLocation(worldProg, "uUvOffset");
        uTint = GLES30.glGetUniformLocation(worldProg, "uTint");
        uSpecPower = GLES30.glGetUniformLocation(worldProg, "uSpecPower");
        uBumpStrength = GLES30.glGetUniformLocation(worldProg, "uBumpStrength");
        uAmbient = GLES30.glGetUniformLocation(worldProg, "uAmbient");
        uSkyBounce = GLES30.glGetUniformLocation(worldProg, "uSkyBounce");
        uDirLightDir = GLES30.glGetUniformLocation(worldProg, "uDirLightDir");
        uDirLightColor = GLES30.glGetUniformLocation(worldProg, "uDirLightColor");
        uFlashPos = GLES30.glGetUniformLocation(worldProg, "uFlashPos");
        uFlashDir = GLES30.glGetUniformLocation(worldProg, "uFlashDir");
        uFlashColor = GLES30.glGetUniformLocation(worldProg, "uFlashColor");
        uExtraLightPos = GLES30.glGetUniformLocation(worldProg, "uExtraLightPos");
        uExtraLightColor = GLES30.glGetUniformLocation(worldProg, "uExtraLightColor");
        uExtraLightCount = GLES30.glGetUniformLocation(worldProg, "uExtraLightCount");
        uFogColor = GLES30.glGetUniformLocation(worldProg, "uFogColor");
        uFogStart = GLES30.glGetUniformLocation(worldProg, "uFogStart");
        uFogEnd = GLES30.glGetUniformLocation(worldProg, "uFogEnd");
        uCamPos = GLES30.glGetUniformLocation(worldProg, "uCamPos");
        uWaterWave = GLES30.glGetUniformLocation(worldProg, "uWaterWave");
        uTime = GLES30.glGetUniformLocation(worldProg, "uTime");
        uTex = GLES30.glGetUniformLocation(worldProg, "uTex");
        uNormalTex = GLES30.glGetUniformLocation(worldProg, "uNormalTex");

        modelProg = link(MODEL_VERT, MODEL_FRAG);
        mMVP = GLES30.glGetUniformLocation(modelProg, "uMVP");
        mModel = GLES30.glGetUniformLocation(modelProg, "uModel");
        mTint = GLES30.glGetUniformLocation(modelProg, "uTint");
        mSpecPower = GLES30.glGetUniformLocation(modelProg, "uSpecPower");
        mAmbient = GLES30.glGetUniformLocation(modelProg, "uAmbient");
        mSkyBounce = GLES30.glGetUniformLocation(modelProg, "uSkyBounce");
        mDirLightDir = GLES30.glGetUniformLocation(modelProg, "uDirLightDir");
        mDirLightColor = GLES30.glGetUniformLocation(modelProg, "uDirLightColor");
        mFlashPos = GLES30.glGetUniformLocation(modelProg, "uFlashPos");
        mFlashDir = GLES30.glGetUniformLocation(modelProg, "uFlashDir");
        mFlashColor = GLES30.glGetUniformLocation(modelProg, "uFlashColor");
        mExtraLightPos = GLES30.glGetUniformLocation(modelProg, "uExtraLightPos");
        mExtraLightColor = GLES30.glGetUniformLocation(modelProg, "uExtraLightColor");
        mExtraLightCount = GLES30.glGetUniformLocation(modelProg, "uExtraLightCount");
        mFogColor = GLES30.glGetUniformLocation(modelProg, "uFogColor");
        mFogStart = GLES30.glGetUniformLocation(modelProg, "uFogStart");
        mFogEnd = GLES30.glGetUniformLocation(modelProg, "uFogEnd");
        mCamPos = GLES30.glGetUniformLocation(modelProg, "uCamPos");

        animProg = link(ANIM_VERT, MODEL_FRAG);
        aMVP = GLES30.glGetUniformLocation(animProg, "uMVP");
        aModel = GLES30.glGetUniformLocation(animProg, "uModel");
        aMorphT = GLES30.glGetUniformLocation(animProg, "uMorphT");
        aPosScale = GLES30.glGetUniformLocation(animProg, "uPosScale");
        aTint = GLES30.glGetUniformLocation(animProg, "uTint");
        aSpecPower = GLES30.glGetUniformLocation(animProg, "uSpecPower");
        aAmbient = GLES30.glGetUniformLocation(animProg, "uAmbient");
        aSkyBounce = GLES30.glGetUniformLocation(animProg, "uSkyBounce");
        aDirLightDir = GLES30.glGetUniformLocation(animProg, "uDirLightDir");
        aDirLightColor = GLES30.glGetUniformLocation(animProg, "uDirLightColor");
        aFlashPos = GLES30.glGetUniformLocation(animProg, "uFlashPos");
        aFlashDir = GLES30.glGetUniformLocation(animProg, "uFlashDir");
        aFlashColor = GLES30.glGetUniformLocation(animProg, "uFlashColor");
        aExtraLightPos = GLES30.glGetUniformLocation(animProg, "uExtraLightPos");
        aExtraLightColor = GLES30.glGetUniformLocation(animProg, "uExtraLightColor");
        aExtraLightCount = GLES30.glGetUniformLocation(animProg, "uExtraLightCount");
        aFogColor = GLES30.glGetUniformLocation(animProg, "uFogColor");
        aFogStart = GLES30.glGetUniformLocation(animProg, "uFogStart");
        aFogEnd = GLES30.glGetUniformLocation(animProg, "uFogEnd");
        aCamPos = GLES30.glGetUniformLocation(animProg, "uCamPos");

        fxProg = link(FX_VERT, FX_FRAG);
        fxMVP = GLES30.glGetUniformLocation(fxProg, "uMVP");
        fxColor = GLES30.glGetUniformLocation(fxProg, "uColor");

        skyProg = link(SKY_VERT, SKY_FRAG);
        skyMVP = GLES30.glGetUniformLocation(skyProg, "uMVP");
        skyHorizon = GLES30.glGetUniformLocation(skyProg, "uHorizon");
        skyZenith = GLES30.glGetUniformLocation(skyProg, "uZenith");

        blitProg = link(BLIT_VERT, BLIT_FRAG);
        blitTex = GLES30.glGetUniformLocation(blitProg, "uTex");
        blitTime = GLES30.glGetUniformLocation(blitProg, "uTime");
        blitTerror = GLES30.glGetUniformLocation(blitProg, "uTerror");
        blitGlitch = GLES30.glGetUniformLocation(blitProg, "uGlitch");
    }

    private static int compile(int type, String src) {
        int s = GLES30.glCreateShader(type);
        GLES30.glShaderSource(s, src);
        GLES30.glCompileShader(s);
        int[] ok = new int[1];
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) {
            String log = GLES30.glGetShaderInfoLog(s);
            Log.e(TAG, "Shader compile error: " + log);
            throw new RuntimeException("Shader compile failed: " + log);
        }
        return s;
    }

    private static int link(String vs, String fs) {
        int v = compile(GLES30.GL_VERTEX_SHADER, vs);
        int f = compile(GLES30.GL_FRAGMENT_SHADER, fs);
        int p = GLES30.glCreateProgram();
        GLES30.glAttachShader(p, v);
        GLES30.glAttachShader(p, f);
        GLES30.glLinkProgram(p);
        int[] ok = new int[1];
        GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) {
            String log = GLES30.glGetProgramInfoLog(p);
            Log.e(TAG, "Program link error: " + log);
            throw new RuntimeException("Program link failed: " + log);
        }
        GLES30.glDeleteShader(v);
        GLES30.glDeleteShader(f);
        return p;
    }

    public void release() {
        if (worldProg != 0) GLES30.glDeleteProgram(worldProg);
        if (modelProg != 0) GLES30.glDeleteProgram(modelProg);
        if (animProg != 0) GLES30.glDeleteProgram(animProg);
        if (fxProg != 0) GLES30.glDeleteProgram(fxProg);
        if (skyProg != 0) GLES30.glDeleteProgram(skyProg);
        if (blitProg != 0) GLES30.glDeleteProgram(blitProg);
    }
}
