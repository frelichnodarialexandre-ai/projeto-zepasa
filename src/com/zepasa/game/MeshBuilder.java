package com.zepasa.game;

import java.util.Arrays;

/**
 * Dynamic growable low-poly geometry builder for static sector batching and reusable props/enemies.
 */
public final class MeshBuilder {
    private float[] buf = new float[4096];
    private int count = 0;

    private void ensure(int extraFloats) {
        if (count + extraFloats > buf.length) {
            int next = Math.max(buf.length * 2, count + extraFloats + 1024);
            buf = Arrays.copyOf(buf, next);
        }
    }

    public void vert(float x, float y, float z, float nx, float ny, float nz, float u, float v, float shade) {
        ensure(9);
        buf[count++] = x;
        buf[count++] = y;
        buf[count++] = z;
        buf[count++] = nx;
        buf[count++] = ny;
        buf[count++] = nz;
        buf[count++] = u;
        buf[count++] = v;
        buf[count++] = shade;
    }

    public void quad(
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            float nx, float ny, float nz, float shade) {
        vert(x0, y0, z0, nx, ny, nz, u0, v0, shade);
        vert(x1, y1, z1, nx, ny, nz, u1, v1, shade);
        vert(x2, y2, z2, nx, ny, nz, u2, v2, shade);
        vert(x0, y0, z0, nx, ny, nz, u0, v0, shade);
        vert(x2, y2, z2, nx, ny, nz, u2, v2, shade);
        vert(x3, y3, z3, nx, ny, nz, u3, v3, shade);
    }

    /** Axis-aligned box [x0..x1, y0..y1, z0..z1] with world-tiled UVs and baked vertical AO shading. */
    public void addBox(float x0, float y0, float z0, float x1, float y1, float z1, float uvScale, float shade) {
        float dx = Math.abs(x1 - x0) * uvScale;
        float dy = Math.abs(y1 - y0) * uvScale;
        float dz = Math.abs(z1 - z0) * uvScale;
        // +Y top
        quad(x0, y1, z1, 0, 0, x1, y1, z1, dx, 0, x1, y1, z0, dx, dz, x0, y1, z0, 0, dz, 0, 1, 0, shade * 1.05f);
        // -Y bottom
        quad(x0, y0, z0, 0, 0, x1, y0, z0, dx, 0, x1, y0, z1, dx, dz, x0, y0, z1, 0, dz, 0, -1, 0, shade * 0.65f);
        // +Z front
        quad(x0, y0, z1, 0, dy, x1, y0, z1, dx, dy, x1, y1, z1, dx, 0, x0, y1, z1, 0, 0, 0, 0, 1, shade * 0.92f);
        // -Z back
        quad(x1, y0, z0, 0, dy, x0, y0, z0, dx, dy, x0, y1, z0, dx, 0, x1, y1, z0, 0, 0, 0, 0, -1, shade * 0.85f);
        // +X right
        quad(x1, y0, z1, 0, dy, x1, y0, z0, dz, dy, x1, y1, z0, dz, 0, x1, y1, z1, 0, 0, 1, 0, 0, shade * 0.88f);
        // -X left
        quad(x0, y0, z0, 0, dy, x0, y0, z1, dz, dy, x0, y1, z1, dz, 0, x0, y1, z0, 0, 0, -1, 0, 0, shade * 0.82f);
    }

    /** Box with exact 0..1 UVs per face (great for signs, monitors, crates, safes). */
    public void addBoxExactUV(float x0, float y0, float z0, float x1, float y1, float z1, float shade) {
        quad(x0, y1, z1, 0, 0, x1, y1, z1, 1, 0, x1, y1, z0, 1, 1, x0, y1, z0, 0, 1, 0, 1, 0, shade * 1.04f);
        quad(x0, y0, z0, 0, 0, x1, y0, z0, 1, 0, x1, y0, z1, 1, 1, x0, y0, z1, 0, 1, 0, -1, 0, shade * 0.65f);
        quad(x0, y0, z1, 0, 1, x1, y0, z1, 1, 1, x1, y1, z1, 1, 0, x0, y1, z1, 0, 0, 0, 0, 1, shade);
        quad(x1, y0, z0, 0, 1, x0, y0, z0, 1, 1, x0, y1, z0, 1, 0, x1, y1, z0, 0, 0, 0, 0, -1, shade * 0.9f);
        quad(x1, y0, z1, 0, 1, x1, y0, z0, 1, 1, x1, y1, z0, 1, 0, x1, y1, z1, 0, 0, 1, 0, 0, shade * 0.92f);
        quad(x0, y0, z0, 0, 1, x0, y0, z1, 1, 1, x0, y1, z1, 1, 0, x0, y1, z0, 0, 0, -1, 0, 0, shade * 0.88f);
    }

    /** Flat horizontal top-facing plane (for opaque water, floors, ceiling patches). */
    public void addPlaneY(float x0, float z0, float x1, float z1, float y, float uvScale, float shade, boolean flipDown) {
        float dx = Math.abs(x1 - x0) * uvScale;
        float dz = Math.abs(z1 - z0) * uvScale;
        if (!flipDown) {
            quad(x0, y, z1, 0, 0, x1, y, z1, dx, 0, x1, y, z0, dx, dz, x0, y, z0, 0, dz, 0, 1, 0, shade);
        } else {
            quad(x0, y, z0, 0, 0, x1, y, z0, dx, 0, x1, y, z1, dx, dz, x0, y, z1, 0, dz, 0, -1, 0, shade);
        }
    }

    /** Vertical sign quad facing +Z, -Z, +X, or -X with 0..1 UVs. */
    public void addSign(float cx, float cy, float cz, float w, float h, int facing, float shade) {
        float hw = w * 0.5f, hh = h * 0.5f;
        if (facing == 0) { // +Z
            quad(cx - hw, cy - hh, cz, 0, 1, cx + hw, cy - hh, cz, 1, 1, cx + hw, cy + hh, cz, 1, 0, cx - hw, cy + hh, cz, 0, 0, 0, 0, 1, shade);
        } else if (facing == 1) { // -Z
            quad(cx + hw, cy - hh, cz, 0, 1, cx - hw, cy - hh, cz, 1, 1, cx - hw, cy + hh, cz, 1, 0, cx + hw, cy + hh, cz, 0, 0, 0, 0, -1, shade);
        } else if (facing == 2) { // +X
            quad(cx, cy - hh, cz + hw, 0, 1, cx, cy - hh, cz - hw, 1, 1, cx, cy + hh, cz - hw, 1, 0, cx, cy + hh, cz + hw, 0, 0, 1, 0, 0, shade);
        } else { // -X
            quad(cx, cy - hh, cz - hw, 0, 1, cx, cy - hh, cz + hw, 1, 1, cx, cy + hh, cz + hw, 1, 0, cx, cy + hh, cz - hw, 0, 0, -1, 0, 0, shade);
        }
    }

    /** Low-poly vertical cylinder (pipes, drums, vacuum chambers, pillars). */
    public void addCylinderY(float cx, float y0, float cz, float r, float h, int segs, float shade) {
        float y1 = y0 + h;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * 2.0 * Math.PI / segs);
            float a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float u0 = (float) i / segs, u1 = (float) (i + 1) / segs;
            quad(
                    cx + c0 * r, y0, cz + s0 * r, u0, 1,
                    cx + c1 * r, y0, cz + s1 * r, u1, 1,
                    cx + c1 * r, y1, cz + s1 * r, u1, 0,
                    cx + c0 * r, y1, cz + s0 * r, u0, 0,
                    (c0 + c1) * 0.5f, 0, (s0 + s1) * 0.5f, shade);
            // Top cap triangle
            vert(cx, y1, cz, 0, 1, 0, 0.5f, 0.5f, shade * 1.05f);
            vert(cx + c1 * r, y1, cz + s1 * r, 0, 1, 0, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, shade * 1.05f);
            vert(cx + c0 * r, y1, cz + s0 * r, 0, 1, 0, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, shade * 1.05f);
        }
    }

    /** Low-poly horizontal cylinder along X axis (overhead N2 pipes, submerged barrels). */
    public void addPipeX(float x0, float x1, float cy, float cz, float r, int segs, float shade) {
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * 2.0 * Math.PI / segs);
            float a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float u0 = 0, u1 = Math.abs(x1 - x0) * 0.5f;
            float v0 = (float) i / segs, v1 = (float) (i + 1) / segs;
            quad(
                    x0, cy + c0 * r, cz + s0 * r, u0, v0,
                    x1, cy + c0 * r, cz + s0 * r, u1, v0,
                    x1, cy + c1 * r, cz + s1 * r, u1, v1,
                    x0, cy + c1 * r, cz + s1 * r, u0, v1,
                    0, (c0 + c1) * 0.5f, (s0 + s1) * 0.5f, shade);
        }
    }

    /** Sloped ramp along Z or X for L-shaped staircases. */
    public void addRampZ(float x0, float x1, float y0, float z0, float y1, float z1, float thickness, float shade) {
        float dy = y1 - y0;
        float dz = z1 - z0;
        float len = (float) Math.sqrt(dy * dy + dz * dz);
        float ny = Math.abs(dz) / Math.max(len, 0.01f);
        float nz = -Math.signum(dz) * dy / Math.max(len, 0.01f);
        // Top walkable surface
        quad(x0, y0, z0, 0, 0, x1, y0, z0, 1, 0, x1, y1, z1, 1, len * 0.5f, x0, y1, z1, 0, len * 0.5f, 0, ny, nz, shade);
        // Side rails
        quad(x0, y0 - thickness, z0, 0, 0, x0, y0, z0, 0, 1, x0, y1, z1, len * 0.5f, 1, x0, y1 - thickness, z1, len * 0.5f, 0, -1, 0, 0, shade * 0.85f);
        quad(x1, y0, z0, 0, 1, x1, y0 - thickness, z0, 0, 0, x1, y1 - thickness, z1, len * 0.5f, 0, x1, y1, z1, len * 0.5f, 1, 1, 0, 0, shade * 0.85f);
    }

    /** Crossed low-poly grass tuft (2 double-sided quads, zero alpha-test cost). */
    public void addGrassTuft(float cx, float y, float cz, float w, float h, float shade) {
        float hw = w * 0.5f;
        quad(cx - hw, y, cz - hw, 0, 1, cx + hw, y, cz + hw, 1, 1, cx + hw, y + h, cz + hw, 1, 0, cx - hw, y + h, cz - hw, 0, 0, 0, 1, 0, shade);
        quad(cx + hw, y, cz + hw, 0, 1, cx - hw, y, cz - hw, 1, 1, cx - hw, y + h, cz - hw, 1, 0, cx + hw, y + h, cz + hw, 0, 0, 0, 1, 0, shade);
        quad(cx - hw, y, cz + hw, 0, 1, cx + hw, y, cz - hw, 1, 1, cx + hw, y + h, cz - hw, 1, 0, cx - hw, y + h, cz + hw, 0, 0, 0, 1, 0, shade);
        quad(cx + hw, y, cz - hw, 0, 1, cx - hw, y, cz + hw, 1, 1, cx - hw, y + h, cz + hw, 1, 0, cx + hw, y + h, cz - hw, 0, 0, 0, 1, 0, shade);
    }

    /** Flashlight volumetric cone (additive unlit). Apex at origin, extends along -Z. */
    public void addConeNegZ(float len, float radius, int segs) {
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * 2.0 * Math.PI / segs);
            float a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
            vert(0, 0, 0, 0, 0, -1, 0.5f, 0, 1f);
            vert((float) Math.cos(a0) * radius, (float) Math.sin(a0) * radius, -len, 0, 0, -1, 0, 1, 1f);
            vert((float) Math.cos(a1) * radius, (float) Math.sin(a1) * radius, -len, 0, 0, -1, 1, 1, 1f);
        }
    }

    public GpuMesh build(int textureId) {
        return GpuMesh.upload(buf, count, textureId);
    }

    public int getFloatCount() {
        return count;
    }

    public float[] getRaw() {
        return buf;
    }
}
