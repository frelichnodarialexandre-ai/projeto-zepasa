package com.zepasa.game;

import android.opengl.GLES30;
import android.util.Log;

/**
 * OpenGL ES 3.0 (#version 300 es) Lightweight Forward Rendering Shaders.
 * Zero shadows, zero SSAO/SSR/bloom — optimized for 30-60 FPS on Adreno 610.
 */
public final class ShaderProgram {
    private static final String TAG = "ZepasaShader";

    public int worldProg;
    public int fxProg;
    public int blitProg;

    // World shader uniform locations
    public int uMVP, uModel, uUvOffset, uTint;
    public int uAmbient, uDirLightDir, uDirLightColor;
    public int uFlashPos, uFlashDir, uFlashColor;
    public int uExtraLightPos, uExtraLightColor, uExtraLightCount;
    public int uFogColor, uFogStart, uFogEnd, uCamPos;
    public int uWaterWave, uTime, uTex;

    // FX shader uniform locations
    public int fxMVP, fxColor;

    // Blit shader uniform locations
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
            "uniform vec3 uAmbient;\n" +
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
            "    if (uWaterWave > 0.5) {\n" +
            "        // Opaque ultra-cheap surface perturbation for Agua-Cimento & Lago Quimico\n" +
            "        float w1 = sin(vWorldPos.x * 1.4 + uTime * 1.1) * 0.015;\n" +
            "        float w2 = cos(vWorldPos.z * 1.6 - uTime * 0.9) * 0.015;\n" +
            "        uv += vec2(w1, w2);\n" +
            "        N = normalize(vec3(w1 * 7.0, 1.0, w2 * 7.0));\n" +
            "    }\n" +
            "    vec3 albedo = texture(uTex, uv).rgb * uTint;\n" +
            "    // Baked ambient + simple directional light\n" +
            "    float ndl = max(dot(N, uDirLightDir), 0.0);\n" +
            "    vec3 light = (uAmbient + uDirLightColor * ndl) * vShade;\n" +
            "    // Player flashlight spotlight\n" +
            "    if (dot(uFlashColor, uFlashColor) > 0.001) {\n" +
            "        vec3 toFrag = vWorldPos - uFlashPos;\n" +
            "        float dist = length(toFrag);\n" +
            "        if (dist < 22.0) {\n" +
            "            vec3 L = -toFrag / max(dist, 0.001);\n" +
            "            float spot = dot(-L, uFlashDir);\n" +
            "            float cone = smoothstep(0.76, 0.94, spot);\n" +
            "            float att = 1.0 / (1.0 + 0.09 * dist + 0.022 * dist * dist);\n" +
            "            float fndl = max(dot(N, L), 0.15);\n" +
            "            light += uFlashColor * (cone * att * fndl * 2.2);\n" +
            "        }\n" +
            "    }\n" +
            "    // Up to 4 dynamic sector lights (emergency red, police, lab lamps, sparks, computers)\n" +
            "    for (int i = 0; i < 4; i++) {\n" +
            "        if (i >= uExtraLightCount) break;\n" +
            "        vec3 toL = uExtraLightPos[i] - vWorldPos;\n" +
            "        float d2 = dot(toL, toL);\n" +
            "        if (d2 < 144.0) {\n" +
            "            float d = sqrt(d2);\n" +
            "            float att = 1.0 / (1.0 + 0.18 * d + 0.06 * d2);\n" +
            "            float lndl = max(dot(N, toL / max(d, 0.001)), 0.2);\n" +
            "            light += uExtraLightColor[i] * (att * lndl);\n" +
            "        }\n" +
            "    }\n" +
            "    vec3 color = albedo * light;\n" +
            "    if (uWaterWave > 1.5) {\n" +
            "        // Subtle toxic chemical sheen\n" +
            "        color += vec3(0.06, 0.11, 0.02);\n" +
            "    }\n" +
            "    // Aggressive linear distance fog for mobile occlusion\n" +
            "    float camDist = length(vWorldPos - uCamPos);\n" +
            "    float fogFactor = clamp((camDist - uFogStart) / max(uFogEnd - uFogStart, 0.1), 0.0, 1.0);\n" +
            "    color = mix(color, uFogColor, fogFactor);\n" +
            "    fragColor = vec4(color, 1.0);\n" +
            "}\n";

    private static final String FX_VERT =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "layout(location = 0) in vec3 aPos;\n" +
            "uniform mat4 uMVP;\n" +
            "void main() {\n" +
            "    gl_Position = uMVP * vec4(aPos, 1.0);\n" +
            "}\n";

    private static final String FX_FRAG =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "uniform vec4 uColor;\n" +
            "out vec4 fragColor;\n" +
            "void main() {\n" +
            "    fragColor = uColor;\n" +
            "}\n";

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
            "void main() {\n" +
            "    fragColor = texture(uTex, vUv);\n" +
            "}\n";

    public void init() {
        worldProg = link(WORLD_VERT, WORLD_FRAG);
        uMVP = GLES30.glGetUniformLocation(worldProg, "uMVP");
        uModel = GLES30.glGetUniformLocation(worldProg, "uModel");
        uUvOffset = GLES30.glGetUniformLocation(worldProg, "uUvOffset");
        uTint = GLES30.glGetUniformLocation(worldProg, "uTint");
        uAmbient = GLES30.glGetUniformLocation(worldProg, "uAmbient");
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

        fxProg = link(FX_VERT, FX_FRAG);
        fxMVP = GLES30.glGetUniformLocation(fxProg, "uMVP");
        fxColor = GLES30.glGetUniformLocation(fxProg, "uColor");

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
        if (fxProg != 0) GLES30.glDeleteProgram(fxProg);
        if (blitProg != 0) GLES30.glDeleteProgram(blitProg);
    }
}
