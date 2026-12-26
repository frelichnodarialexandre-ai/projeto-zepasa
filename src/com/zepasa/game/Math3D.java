package com.zepasa.game;

import android.opengl.Matrix;

/**
 * Lightweight 3D math, AABB collision, and raycast helpers with zero per-frame garbage.
 */
public final class Math3D {
    public static final float DEG2RAD = (float) (Math.PI / 180.0);

    public static class AABB {
        public float minX, minY, minZ;
        public float maxX, maxY, maxZ;
        public int sector; // -1 = all, 0 = ground, 1 = upper, 2 = subsoil
        public boolean active = true;

        public AABB(float minX, float minY, float minZ, float maxX, float maxY, float maxZ, int sector) {
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxY = maxY;
            this.maxZ = maxZ;
            this.sector = sector;
        }

        public boolean containsXZ(float x, float z) {
            return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
        }

        public boolean intersects(float x, float y, float z, float r, float h) {
            if (!active) return false;
            return (x + r > minX && x - r < maxX &&
                    y + h > minY && y < maxY &&
                    z + r > minZ && z - r < maxZ);
        }
    }

    public static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    public static float distSq(float x1, float y1, float z1, float x2, float y2, float z2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float dz = z2 - z1;
        return dx * dx + dy * dy + dz * dz;
    }

    public static float dist(float x1, float y1, float z1, float x2, float y2, float z2) {
        return (float) Math.sqrt(distSq(x1, y1, z1, x2, y2, z2));
    }

    public static float distXZ(float x1, float z1, float x2, float z2) {
        float dx = x2 - x1;
        float dz = z2 - z1;
        return (float) Math.sqrt(dx * dx + dz * dz);
    }

    /** Ray vs AABB intersection. Returns hit distance >= 0 or -1 if miss. */
    public static float rayAABB(
            float ox, float oy, float oz,
            float dx, float dy, float dz,
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ,
            float maxDist) {
        float tmin = 0.0f;
        float tmax = maxDist;

        if (Math.abs(dx) < 1e-6f) {
            if (ox < minX || ox > maxX) return -1f;
        } else {
            float inv = 1f / dx;
            float t1 = (minX - ox) * inv;
            float t2 = (maxX - ox) * inv;
            if (t1 > t2) { float tmp = t1; t1 = t2; t2 = tmp; }
            tmin = Math.max(tmin, t1);
            tmax = Math.min(tmax, t2);
            if (tmin > tmax) return -1f;
        }

        if (Math.abs(dy) < 1e-6f) {
            if (oy < minY || oy > maxY) return -1f;
        } else {
            float inv = 1f / dy;
            float t1 = (minY - oy) * inv;
            float t2 = (maxY - oy) * inv;
            if (t1 > t2) { float tmp = t1; t1 = t2; t2 = tmp; }
            tmin = Math.max(tmin, t1);
            tmax = Math.min(tmax, t2);
            if (tmin > tmax) return -1f;
        }

        if (Math.abs(dz) < 1e-6f) {
            if (oz < minZ || oz > maxZ) return -1f;
        } else {
            float inv = 1f / dz;
            float t1 = (minZ - oz) * inv;
            float t2 = (maxZ - oz) * inv;
            if (t1 > t2) { float tmp = t1; t1 = t2; t2 = tmp; }
            tmin = Math.max(tmin, t1);
            tmax = Math.min(tmax, t2);
            if (tmin > tmax) return -1f;
        }

        return tmin;
    }

    public static void buildModelMatrix(float[] out, float x, float y, float z,
                                        float rotYDeg, float sx, float sy, float sz) {
        Matrix.setIdentityM(out, 0);
        Matrix.translateM(out, 0, x, y, z);
        if (rotYDeg != 0f) {
            Matrix.rotateM(out, 0, rotYDeg, 0f, 1f, 0f);
        }
        if (sx != 1f || sy != 1f || sz != 1f) {
            Matrix.scaleM(out, 0, sx, sy, sz);
        }
    }

    public static void buildModelMatrixPitchYaw(float[] out, float x, float y, float z,
                                                float rotYDeg, float rotXDeg,
                                                float sx, float sy, float sz) {
        Matrix.setIdentityM(out, 0);
        Matrix.translateM(out, 0, x, y, z);
        if (rotYDeg != 0f) Matrix.rotateM(out, 0, rotYDeg, 0f, 1f, 0f);
        if (rotXDeg != 0f) Matrix.rotateM(out, 0, rotXDeg, 1f, 0f, 0f);
        if (sx != 1f || sy != 1f || sz != 1f) Matrix.scaleM(out, 0, sx, sy, sz);
    }
}
