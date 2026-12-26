package com.zepasa.game;

import android.opengl.GLES30;
import android.util.Log;

/**
 * OpenGL ES 3.0 Forward Rendering Shaders:
 * - worldProg: Textured static factory architecture & opaque scrolling water
 * - modelProg: Vertex-colored sculpted 3D GLB/ZMesh models (Quaternius & Scitizia CC0)
 * - skyProg:   Atmospheric horizon-to-zenith sky dome gradient
 * - fxProg:    Additive flashlight cones, sparks, drips, mist, bubbles
 * - blitProg:  Offscreen FBO resolution scaler (50%/75%/100%)
 */
public final class ShaderProgram {
    private static final String TAG = "ZepasaShader";

    public int worldProg;
    public int modelProg;
    public int fxProg;
    public int skyProg;
    public int blitProg;

    // World shader uniform locations
    public int uMVP, uModel, uUvOffset, uTint, uSpecPower;
    public int uAmbient, uSkyBounce, uDirLightDir, uDirLightColor;
    public int uFlashPos, uFlashDir, uFlashColor;
    public int uExtraLightPos, uExtraLightColor, uExtraLightCount;
    public int uFogColor, uFogStart, uFogEnd, uCamPos;
    public int uWaterWave, uTime, uTex;

    // Vertex-Color 3D Model shader uniform locations
    public int mMVP, mModel, mTint, mSpecPower;
    public int mAmbient, mSkyBounce, mDirLightDir, mDirLightColor;
    public int mFlashPos, mFlashDir, mFlashColor;
    public int mExtraLightPos, mExtraLightColor, mExtraLightCount;
    public int mFogColor, mFogStart, mFogEnd, mCamPos;

    // FX, Sky, Blit uniforms
    public int fxMVP, fxColor;
    public int skyMVP, skyHorizon, skyZenith;
    public int blitTex;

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
            "uniform float uWaterWave;\n" +
            "uniform highp float uTime;\n" +
            "out vec4 fragColor;\n" +
            "void main() {\n" +
            "    vec2 uv = vUv;\n" +
            "    vec3 N = normalize(vNormal);\n" +
            "    vec3 V = normalize(uCamPos - vWorldPos);\n" +
            "    if (uWaterWave > 0.5) {\n" +
            "        float w1 = sin(vWorldPos.x * 1.45 + uTime * 1.15) * 0.018;\n" +
            "        float w2 = cos(vWorldPos.z * 1.65 - uTime * 0.92) * 0.018;\n" +
            "        uv += vec2(w1, w2);\n" +
            "        N = normalize(vec3(w1 * 8.5, 1.0, w2 * 8.5));\n" +
            "    }\n" +
            "    vec3 albedo = texture(uTex, uv).rgb * uTint;\n" +
            "    float hemi = N.y * 0.5 + 0.5;\n" +
            "    vec3 amb = mix(uAmbient * 0.55, uSkyBounce, hemi);\n" +
            "    float ndl = max(dot(N, uDirLightDir), 0.0);\n" +
            "    vec3 light = (amb + uDirLightColor * ndl) * vShade;\n" +
            "    vec3 spec = vec3(0.0);\n" +
            "    if (uSpecPower > 0.01) {\n" +
            "        vec3 H = normalize(uDirLightDir + V);\n" +
            "        spec += uDirLightColor * (pow(max(dot(N, H), 0.0), 18.0) * uSpecPower);\n" +
            "    }\n" +
            "    if (dot(uFlashColor, uFlashColor) > 0.001) {\n" +
            "        vec3 toFrag = vWorldPos - uFlashPos;\n" +
            "        float dist = length(toFrag);\n" +
            "        if (dist < 24.0) {\n" +
            "            vec3 L = -toFrag / max(dist, 0.001);\n" +
            "            float cone = smoothstep(0.75, 0.95, dot(-L, uFlashDir));\n" +
            "            float att = 1.0 / (1.0 + 0.08 * dist + 0.020 * dist * dist);\n" +
            "            light += uFlashColor * (cone * att * max(dot(N, L), 0.18) * 2.5);\n" +
            "            if (uSpecPower > 0.01) {\n" +
            "                vec3 Hf = normalize(L + V);\n" +
            "                spec += uFlashColor * (pow(max(dot(N, Hf), 0.0), 22.0) * cone * att * uSpecPower * 1.4);\n" +
            "            }\n" +
            "        }\n" +
            "    }\n" +
            "    for (int i = 0; i < 4; i++) {\n" +
            "        if (i >= uExtraLightCount) break;\n" +
            "        vec3 toL = uExtraLightPos[i] - vWorldPos;\n" +
            "        float d2 = dot(toL, toL);\n" +
            "        if (d2 < 160.0) {\n" +
            "            float d = sqrt(d2);\n" +
            "            float att = 1.0 / (1.0 + 0.16 * d + 0.05 * d2);\n" +
            "            light += uExtraLightColor[i] * (att * max(dot(N, toL / max(d, 0.001)), 0.22));\n" +
            "        }\n" +
            "    }\n" +
            "    vec3 color = albedo * light + spec;\n" +
            "    if (uWaterWave > 1.5) {\n" +
            "        float fres = pow(1.0 - max(dot(N, V), 0.0), 3.0);\n" +
            "        color += vec3(0.08, 0.16, 0.03) * (0.6 + fres);\n" +
            "    }\n" +
            "    float camDist = length(vWorldPos - uCamPos);\n" +
            "    float fogFactor = clamp((camDist - uFogStart) / max(uFogEnd - uFogStart, 0.1), 0.0, 1.0);\n" +
            "    fogFactor = fogFactor * fogFactor * (3.0 - 2.0 * fogFactor);\n" +
            "    color = mix(color, uFogColor, fogFactor);\n" +
            "    color = color / (color + vec3(0.85)) * 1.65;\n" +
            "    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);\n" +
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
            "void main() {\n" +
            "    vec3 N = normalize(vNormal);\n" +
            "    vec3 V = normalize(uCamPos - vWorldPos);\n" +
            "    vec3 albedo = vColor * uTint;\n" +
            "    float hemi = N.y * 0.5 + 0.5;\n" +
            "    vec3 amb = mix(uAmbient * 0.65, uSkyBounce * 1.10, hemi);\n" +
            "    float ndl = max(dot(N, uDirLightDir), 0.0);\n" +
            "    vec3 light = amb + uDirLightColor * ndl;\n" +
            "    vec3 spec = vec3(0.0);\n" +
            "    if (uSpecPower > 0.01) {\n" +
            "        vec3 H = normalize(uDirLightDir + V);\n" +
            "        spec += uDirLightColor * (pow(max(dot(N, H), 0.0), 20.0) * uSpecPower);\n" +
            "    }\n" +
            "    // Rim highlight so sculpted 3D silhouettes stand out clearly in horror corridors!\n" +
            "    float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0) * 0.16;\n" +
            "    light += uSkyBounce * rim;\n" +
            "    if (dot(uFlashColor, uFlashColor) > 0.001) {\n" +
            "        vec3 toFrag = vWorldPos - uFlashPos;\n" +
            "        float dist = length(toFrag);\n" +
            "        if (dist < 24.0) {\n" +
            "            vec3 L = -toFrag / max(dist, 0.001);\n" +
            "            float cone = smoothstep(0.75, 0.95, dot(-L, uFlashDir));\n" +
            "            float att = 1.0 / (1.0 + 0.08 * dist + 0.020 * dist * dist);\n" +
            "            light += uFlashColor * (cone * att * max(dot(N, L), 0.22) * 2.6);\n" +
            "            if (uSpecPower > 0.01) {\n" +
            "                vec3 Hf = normalize(L + V);\n" +
            "                spec += uFlashColor * (pow(max(dot(N, Hf), 0.0), 22.0) * cone * att * uSpecPower * 1.5);\n" +
            "            }\n" +
            "        }\n" +
            "    }\n" +
            "    for (int i = 0; i < 4; i++) {\n" +
            "        if (i >= uExtraLightCount) break;\n" +
            "        vec3 toL = uExtraLightPos[i] - vWorldPos;\n" +
            "        float d2 = dot(toL, toL);\n" +
            "        if (d2 < 160.0) {\n" +
            "            float d = sqrt(d2);\n" +
            "            float att = 1.0 / (1.0 + 0.16 * d + 0.05 * d2);\n" +
            "            light += uExtraLightColor[i] * (att * max(dot(N, toL / max(d, 0.001)), 0.25));\n" +
            "        }\n" +
            "    }\n" +
            "    vec3 color = albedo * light + spec;\n" +
            "    float camDist = length(vWorldPos - uCamPos);\n" +
            "    float fogFactor = clamp((camDist - uFogStart) / max(uFogEnd - uFogStart, 0.1), 0.0, 1.0);\n" +
            "    fogFactor = fogFactor * fogFactor * (3.0 - 2.0 * fogFactor);\n" +
            "    color = mix(color, uFogColor, fogFactor);\n" +
            "    color = color / (color + vec3(0.85)) * 1.65;\n" +
            "    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);\n" +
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
            "out vec4 fragColor;\n" +
            "void main() { fragColor = texture(uTex, vUv); }\n";

    public void init() {
        worldProg = link(WORLD_VERT, WORLD_FRAG);
        uMVP = GLES30.glGetUniformLocation(worldProg, "uMVP");
        uModel = GLES30.glGetUniformLocation(worldProg, "uModel");
        uUvOffset = GLES30.glGetUniformLocation(worldProg, "uUvOffset");
        uTint = GLES30.glGetUniformLocation(worldProg, "uTint");
        uSpecPower = GLES30.glGetUniformLocation(worldProg, "uSpecPower");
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

        fxProg = link(FX_VERT, FX_FRAG);
        fxMVP = GLES30.glGetUniformLocation(fxProg, "uMVP");
        fxColor = GLES30.glGetUniformLocation(fxProg, "uColor");

        skyProg = link(SKY_VERT, SKY_FRAG);
        skyMVP = GLES30.glGetUniformLocation(skyProg, "uMVP");
        skyHorizon = GLES30.glGetUniformLocation(skyProg, "uHorizon");
        skyZenith = GLES30.glGetUniformLocation(skyProg, "uZenith");

        blitProg = link(BLIT_VERT, BLIT_FRAG);
        blitTex = GLES30.glGetUniformLocation(blitProg, "uTex");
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
        if (fxProg != 0) GLES30.glDeleteProgram(fxProg);
        if (skyProg != 0) GLES30.glDeleteProgram(skyProg);
        if (blitProg != 0) GLES30.glDeleteProgram(blitProg);
    }
}
