package com.zepasa.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Procedural Seed-Driven Vertical Zepasa Factory Generator (v3.0.0)!
 * Every match rolls a unique seed producing a genuinely different factory:
 * - Variable footprint size: Compacta (19m), Padrão (24m), or Megacomplexo (29m)
 * - Variable floor count (2 to 5 floors!):
 *     * upperFloorCount:   0 (collapsed), 1 (Y=+7), or 2 (Y=+7 & Y=+14!)
 *     * subsoilFloorCount: 1 (Y=-7 + Fossil Pit -9.5), or 2 (Y=-7 & Deep Abyssal Subsoil Y=-14!)
 * - Variable resource richness: Escassa, Normal, or Abundante
 * - Randomized room walls, doorways, fragile slabs, CO2/N2 leaks, tall grass, drips,
 *   dead trees, cobwebs, bone piles, and 3D industrial props!
 */
public final class FactoryMap {
    public static final int SECTOR_GROUND = 0;
    public static final int SECTOR_UPPER = 1;
    public static final int SECTOR_SUBSOIL = 2;
    public static final int SECTOR_COUNT = 3;

    public static final float Y_SUBSOIL_2 = -14.0f;
    public static final float Y_FOSSIL_PIT = -9.5f;
    public static final float Y_SUBSOIL = -7.0f;
    public static final float Y_GROUND = 0.0f;
    public static final float Y_UPPER = 7.0f;
    public static final float Y_UPPER_2 = 14.0f;

    public static final class PropPlacement {
        public final int kind;
        public final int sector;
        public final float x, y, z, yaw, sx, sy, sz;
        public final float r, g, b, spec;

        public PropPlacement(int kind, int sector, float x, float y, float z, float yaw,
                             float sx, float sy, float sz, float r, float g, float b, float spec) {
            this.kind = kind; this.sector = sector;
            this.x = x; this.y = y; this.z = z; this.yaw = yaw;
            this.sx = sx; this.sy = sy; this.sz = sz;
            this.r = r; this.g = g; this.b = b; this.spec = spec;
        }
    }

    public static final class Ramp {
        public float minX, maxX, minZ, maxZ;
        public float yAtMin, yAtMax;
        public boolean alongZ;
        public int sector;
        public boolean blocked = false;

        public Ramp(float minX, float maxX, float minZ, float maxZ,
                    float yAtMin, float yAtMax, boolean alongZ, int sector) {
            this.minX = minX; this.maxX = maxX;
            this.minZ = minZ; this.maxZ = maxZ;
            this.yAtMin = yAtMin; this.yAtMax = yAtMax;
            this.alongZ = alongZ;
            this.sector = sector;
        }

        public float sampleY(float x, float z) {
            if (blocked) return Float.NaN;
            if (x < minX || x > maxX || z < minZ || z > maxZ) return Float.NaN;
            float t = alongZ
                    ? (z - minZ) / Math.max(maxZ - minZ, 0.01f)
                    : (x - minX) / Math.max(maxX - minX, 0.01f);
            return Math3D.lerp(yAtMin, yAtMax, Math3D.clamp(t, 0f, 1f));
        }
    }

    public static final class FragileSlab {
        public final int id;
        public final float minX, maxX, minZ, maxZ, y;
        public final float baseMaxWeightKg;
        public final boolean nearNitrogen;
        public float stress = 0f;
        public int warningStage = 0;
        public boolean collapsed = false;
        public float currentWeightKg = 0f;
        public Math3D.AABB floorCollider;

        public FragileSlab(int id, float minX, float maxX, float minZ, float maxZ, float y,
                           float baseMaxWeightKg, boolean nearNitrogen) {
            this.id = id;
            this.minX = minX; this.maxX = maxX;
            this.minZ = minZ; this.maxZ = maxZ;
            this.y = y;
            this.baseMaxWeightKg = baseMaxWeightKg;
            this.nearNitrogen = nearNitrogen;
        }

        public float getEffectiveLimitKg() {
            return nearNitrogen ? baseMaxWeightKg * 0.58f : baseMaxWeightKg;
        }

        public boolean containsXZ(float x, float z) {
            return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
        }
    }

    public static final class GasZone {
        public static final int TYPE_CO2 = 0;
        public static final int TYPE_N2 = 1;
        public final int type;
        public final float cx, y, cz, radius, height;
        public final int sector;

        public GasZone(int type, float cx, float y, float cz, float radius, float height, int sector) {
            this.type = type;
            this.cx = cx; this.y = y; this.cz = cz;
            this.radius = radius; this.height = height;
            this.sector = sector;
        }

        public boolean contains(float x, float py, float z) {
            float dx = x - cx, dz = z - cz;
            return (dx * dx + dz * dz <= radius * radius) && py >= y - 0.5f && py <= y + height;
        }
    }

    public static final class GrassPatch {
        public final float cx, y, cz, radius;
        public float swayAmount = 0f;

        public GrassPatch(float cx, float y, float cz, float radius) {
            this.cx = cx; this.y = y; this.cz = cz; this.radius = radius;
        }
    }

    public static final class WaterPool {
        public static final int KIND_CEMENT = 0;
        public static final int KIND_CHEMICAL = 1;
        public final int kind;
        public final float minX, maxX, minZ, maxZ, surfaceY;
        public final float rimWidth;

        public WaterPool(int kind, float minX, float maxX, float minZ, float maxZ, float surfaceY, float rimWidth) {
            this.kind = kind;
            this.minX = minX; this.maxX = maxX;
            this.minZ = minZ; this.maxZ = maxZ;
            this.surfaceY = surfaceY;
            this.rimWidth = rimWidth;
        }

        public boolean containsXZ(float x, float z) {
            return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
        }

        public float getDepth(float x, float z) {
            if (!containsXZ(x, z)) return 0f;
            float edgeDist = Math.min(Math.min(x - minX, maxX - x), Math.min(z - minZ, maxZ - z));
            if (edgeDist < rimWidth) {
                return 0.25f + 0.40f * (edgeDist / Math.max(rimWidth, 0.1f));
            }
            return 1.0f;
        }
    }

    public static final class DripZone {
        public final float x, ceilingY, floorY, z;
        public final boolean overElectricPanel;
        public float dropTimer;
        public float dropY;
        public float sparkFlash = 0f;

        public DripZone(float x, float ceilingY, float floorY, float z, boolean overElectricPanel) {
            this.x = x; this.ceilingY = ceilingY; this.floorY = floorY; this.z = z;
            this.overElectricPanel = overElectricPanel;
            this.dropY = ceilingY;
            this.dropTimer = (float) (Math.random() * 1.5);
        }
    }

    public static final class CollapseZone {
        public final int id;
        public final float cx, y, cz, radius;
        public final boolean blocksMainStair;
        public int warningStage = 0;
        public float timer = 0f;
        public boolean collapsed = false;
        public Math3D.AABB blockerCollider;

        public CollapseZone(int id, float cx, float y, float cz, float radius, boolean blocksMainStair) {
            this.id = id;
            this.cx = cx; this.y = y; this.cz = cz;
            this.radius = radius;
            this.blocksMainStair = blocksMainStair;
        }
    }

    public static final class VacuumChamber {
        public final int id;
        public final float x, y, z;
        public boolean sealed = true;
        public final int lootItemId;

        public VacuumChamber(int id, float x, float y, float z, int lootItemId) {
            this.id = id;
            this.x = x; this.y = y; this.z = z;
            this.lootItemId = lootItemId;
        }
    }

    public static final class ComputerTerminal {
        public final int id;
        public final float x, y, z;
        public final int sector;
        public final int loreId;
        public boolean poweredOn = false;
        public boolean damagedByWater = false;
        public boolean loreCollected = false;

        public ComputerTerminal(int id, float x, float y, float z, int sector, int loreId) {
            this.id = id;
            this.x = x; this.y = y; this.z = z;
            this.sector = sector;
            this.loreId = loreId;
        }
    }

    public static final class SecurityCamera {
        public final String label;
        public final int sector;
        public final float x, y, z;
        public final float yawDeg, pitchDeg;

        public SecurityCamera(String label, int sector, float x, float y, float z, float yawDeg, float pitchDeg) {
            this.label = label;
            this.sector = sector;
            this.x = x; this.y = y; this.z = z;
            this.yawDeg = yawDeg;
            this.pitchDeg = pitchDeg;
        }
    }

    public static final class PointLight {
        public final float x, y, z;
        public final float r, g, b;
        public final int sector;
        public final boolean flickersOnPowerDraw;

        public PointLight(float x, float y, float z, float r, float g, float b, int sector, boolean flickers) {
            this.x = x; this.y = y; this.z = z;
            this.r = r; this.g = g; this.b = b;
            this.sector = sector;
            this.flickersOnPowerDraw = flickers;
        }
    }

    // Randomized match profile metadata
    public long mapSeed = 1042L;
    public int sizeTier = 1;           // 0=Compacta, 1=Padrão, 2=Megacomplexo
    public float halfW = 24.0f;        // 19.0f / 24.0f / 29.0f
    public int upperFloorCount = 1;    // 0, 1, or 2
    public int subsoilFloorCount = 1;  // 1 or 2
    public int resourceTier = 1;       // 0=Escassa, 1=Normal, 2=Abundante
    public volatile boolean gpuDirty = true;

    public final List<Math3D.AABB> colliders = new ArrayList<>();
    public final List<Ramp> ramps = new ArrayList<>();
    public final List<FragileSlab> fragileSlabs = new ArrayList<>();
    public final List<GasZone> gasZones = new ArrayList<>();
    public final List<GrassPatch> grassPatches = new ArrayList<>();
    public final List<WaterPool> waterPools = new ArrayList<>();
    public final List<DripZone> dripZones = new ArrayList<>();
    public final List<CollapseZone> collapseZones = new ArrayList<>();
    public final List<VacuumChamber> vacuumChambers = new ArrayList<>();
    public final List<ComputerTerminal> terminals = new ArrayList<>();
    public final List<SecurityCamera> cctvCameras = new ArrayList<>();
    public final List<PointLight> staticLights = new ArrayList<>();
    public final List<PropPlacement> props = new ArrayList<>();

    public final float extractX = 0.0f, extractY = Y_GROUND, extractZ = 24.5f;

    public final GpuMesh[][] sectorMeshes = new GpuMesh[SECTOR_COUNT][TextureManager.TEX_COUNT];
    public GpuMesh cementWaterMesh;
    public GpuMesh chemLakeMesh;

    private final MeshBuilder[][] builders = new MeshBuilder[SECTOR_COUNT][TextureManager.TEX_COUNT];
    private MeshBuilder cementWaterBuilder;
    private MeshBuilder chemLakeBuilder;

    public FactoryMap() {
        generate(System.currentTimeMillis() ^ 0x5E9A5AL);
    }

    public String getSizeLabel() {
        if (sizeTier == 0) return Lang.t("size_compact");
        if (sizeTier == 2) return Lang.t("size_mega");
        return Lang.t("size_standard");
    }

    public String getResourceLabel() {
        if (resourceTier == 0) return Lang.t("res_scarce");
        if (resourceTier == 2) return Lang.t("res_abundant");
        return Lang.t("res_normal");
    }

    public int getTotalFloors() {
        return 1 + upperFloorCount + subsoilFloorCount;
    }

    public String getProfileSummary() {
        return Lang.f("map_profile_fmt", getSizeLabel(), getTotalFloors(),
                upperFloorCount, subsoilFloorCount, getResourceLabel());
    }

    /** Completely regenerates the vertical factory layout, floor count, rooms, hazards & props from seed! */
    public synchronized void generate(long seed) {
        this.mapSeed = seed;
        Random r = new Random(seed);

        // Roll variable size, variable floors (2 to 5 total floors!), and variable resource richness!
        sizeTier = r.nextInt(3); // 0, 1, 2
        halfW = (sizeTier == 0) ? 20.5f : (sizeTier == 2 ? 28.5f : 24.0f);

        int floorRoll = r.nextInt(100);
        if (floorRoll < 20) upperFloorCount = 0;        // 20%: Upper floors collapsed!
        else if (floorRoll < 68) upperFloorCount = 1;   // 48%: 1 Upper floor
        else upperFloorCount = 2;                       // 32%: 2 towering Upper floors!

        subsoilFloorCount = (r.nextInt(100) < 42) ? 2 : 1; // 42%: 2 Abyssal Subsoil floors!
        resourceTier = r.nextInt(3);                    // 0=Escassa, 1=Normal, 2=Abundante

        colliders.clear();
        ramps.clear();
        fragileSlabs.clear();
        gasZones.clear();
        grassPatches.clear();
        waterPools.clear();
        dripZones.clear();
        collapseZones.clear();
        vacuumChambers.clear();
        terminals.clear();
        cctvCameras.clear();
        staticLights.clear();
        props.clear();

        for (int s = 0; s < SECTOR_COUNT; s++) {
            for (int t = 0; t < TextureManager.TEX_COUNT; t++) {
                builders[s][t] = new MeshBuilder();
            }
        }
        cementWaterBuilder = new MeshBuilder();
        chemLakeBuilder = new MeshBuilder();

        buildGroundSector(r);
        if (upperFloorCount >= 1) buildUpperFloor(r, Y_UPPER, 0);
        if (upperFloorCount >= 2) buildUpperFloor(r, Y_UPPER_2, 1);
        buildSubsoilFloor1(r);
        if (subsoilFloorCount >= 2) buildSubsoilFloor2(r);
        buildStaircases();
        buildCameras();

        gpuDirty = true;
    }

    public synchronized void uploadGpuMeshesIfNeeded() {
        if (!gpuDirty) return;
        releaseGpuMeshes();
        for (int s = 0; s < SECTOR_COUNT; s++) {
            for (int t = 0; t < TextureManager.TEX_COUNT; t++) {
                if (builders[s][t].getFloatCount() > 0) {
                    sectorMeshes[s][t] = builders[s][t].build(t);
                }
            }
        }
        if (cementWaterBuilder.getFloatCount() > 0) {
            cementWaterMesh = cementWaterBuilder.build(TextureManager.TEX_CEMENT_WATER);
        }
        if (chemLakeBuilder.getFloatCount() > 0) {
            chemLakeMesh = chemLakeBuilder.build(TextureManager.TEX_CHEM_LAKE);
        }
        gpuDirty = false;
    }

    public synchronized void uploadGpuMeshes() {
        gpuDirty = true;
        uploadGpuMeshesIfNeeded();
    }

    public void releaseGpuMeshes() {
        for (int s = 0; s < SECTOR_COUNT; s++) {
            for (int t = 0; t < TextureManager.TEX_COUNT; t++) {
                if (sectorMeshes[s][t] != null) {
                    sectorMeshes[s][t].release();
                    sectorMeshes[s][t] = null;
                }
            }
        }
        if (cementWaterMesh != null) { cementWaterMesh.release(); cementWaterMesh = null; }
        if (chemLakeMesh != null) { chemLakeMesh.release(); chemLakeMesh = null; }
    }

    private void addSolidBox(int sector, int tex, float x0, float y0, float z0, float x1, float y1, float z1, float uvScale, float shade) {
        builders[sector][tex].addBox(x0, y0, z0, x1, y1, z1, uvScale, shade);
        colliders.add(new Math3D.AABB(x0, y0, z0, x1, y1, z1, sector));
    }

    private void addVisualBox(int sector, int tex, float x0, float y0, float z0, float x1, float y1, float z1, float uvScale, float shade) {
        builders[sector][tex].addBox(x0, y0, z0, x1, y1, z1, uvScale, shade);
    }

    private void addProp(int kind, int sector, float x, float y, float z, float yaw, float scale,
                         float r, float g, float b, float spec) {
        props.add(new PropPlacement(kind, sector, x, y, z, yaw, scale, scale, scale, r, g, b, spec));
    }

    private void buildGroundSector(Random r) {
        final int S = SECTOR_GROUND;
        final float Y = Y_GROUND;
        final float W = halfW;

        // Ground floor slab cleanly carved around East main Subsolo stairwell (X=16.8..21.5, Z=-15.5..-1.8)
        // and NW alternate service stairwell (X=-22.5..-17.5, Z=-25.5..-15.8)
        addSolidBox(S, TextureManager.TEX_CONCRETE, -W, Y - 0.6f, -1.8f, W, Y, 28.5f, 0.25f, 0.92f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, -17.5f, Y - 0.6f, -26.5f, 16.8f, Y, -1.8f, 0.25f, 0.92f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, -W, Y - 0.6f, -15.8f, -17.5f, Y, -1.8f, 0.25f, 0.92f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, 16.8f, Y - 0.6f, -26.5f, W, Y, -15.5f, 0.25f, 0.92f);
        if (W > 21.6f) addSolidBox(S, TextureManager.TEX_CONCRETE, 21.5f, Y - 0.6f, -15.5f, W, Y, -1.8f, 0.25f, 0.92f);
        if (W > 22.6f) addSolidBox(S, TextureManager.TEX_CONCRETE, -W, Y - 0.6f, -26.5f, -22.5f, Y, -15.8f, 0.25f, 0.92f);

        // Outer perimeter brick walls scaled dynamically to halfW!
        addSolidBox(S, TextureManager.TEX_BRICK, -W - 0.6f, Y, -27.0f, -W + 0.4f, Y + 6.5f, 29.0f, 0.24f, 0.88f);
        addSolidBox(S, TextureManager.TEX_BRICK, W - 0.4f, Y, -27.0f, W + 0.6f, Y + 6.5f, 29.0f, 0.24f, 0.88f);
        addSolidBox(S, TextureManager.TEX_BRICK, -W - 0.6f, Y, -27.0f, W + 0.6f, Y + 6.5f, -26.0f, 0.24f, 0.88f);
        addSolidBox(S, TextureManager.TEX_BRICK, -W - 0.6f, Y, 28.0f, W + 0.6f, Y + 3.8f, 29.0f, 0.24f, 0.88f);

        // Towering ZEPASA Facade scaling height visually with actual upperFloorCount!
        float facadeH = 6.5f + Math.max(1, upperFloorCount) * 6.5f;
        addSolidBox(S, TextureManager.TEX_WINDOW_WALL, -W + 0.4f, Y, 15.6f, -4.0f, Y + 6.4f, 16.4f, 0.22f, 0.94f);
        addSolidBox(S, TextureManager.TEX_WINDOW_WALL, 4.0f, Y, 15.6f, W - 0.4f, Y + 6.4f, 16.4f, 0.22f, 0.94f);
        addVisualBox(S, TextureManager.TEX_WINDOW_WALL, -W + 0.4f, Y + 6.4f, 15.6f, W - 0.4f, Y + facadeH, 16.4f, 0.20f, 0.90f);
        for (float px = -W + 2f; px <= W - 1.5f; px += 8.6f) {
            addVisualBox(S, TextureManager.TEX_CONCRETE, px - 0.55f, Y, 15.5f, px + 0.55f, Y + facadeH + 0.4f, 16.75f, 0.25f, 0.92f);
        }
        // Rusty fire escapes
        for (int f = 0; f < Math.max(1, upperFloorCount); f++) {
            float fy = Y + 6.2f + f * 5.8f;
            addVisualBox(S, TextureManager.TEX_RUST, -16.5f, fy, 16.4f, -10.5f, fy + 0.22f, 18.2f, 0.5f, 0.85f);
            addVisualBox(S, TextureManager.TEX_RUST, 10.5f, fy, 16.4f, 16.5f, fy + 0.22f, 18.2f, 0.5f, 0.85f);
        }
        // Entrance portico & giant ZEPASA facade sign
        addSolidBox(S, TextureManager.TEX_CONCRETE, -4.6f, Y + 3.8f, 15.2f, 4.6f, Y + 5.0f, 18.4f, 0.25f, 0.92f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, -4.4f, Y, 17.6f, -3.7f, Y + 3.8f, 18.3f, 0.3f, 0.90f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, 3.7f, Y, 17.6f, 4.4f, Y + 3.8f, 18.3f, 0.3f, 0.90f);
        builders[S][TextureManager.TEX_SIGN_ZEPASA].addSign(0f, Y + 9.2f, 16.82f, 10.5f, 3.4f, 0, 1.0f);
        builders[S][TextureManager.TEX_SIGN_ZEPASA].addSign(0f, Y + 3.2f, 15.2f, 3.8f, 1.8f, 1, 0.95f);

        // Safe Yard Vehicles, Twisted Dead Horror Trees, Fences & Street Lamps
        colliders.add(new Math3D.AABB(-3.2f, Y, 24.1f, 3.2f, Y + 2.2f, 26.7f, S));
        addProp(ModelLibrary.PROP_VAN, S, 0f, Y, 25.4f, 0f, 1f, 0.92f, 0.90f, 0.86f, 0.38f);
        float carX1 = -Math.min(13.5f, W - 5.5f);
        float carX2 = Math.min(13.0f, W - 5.5f);
        colliders.add(new Math3D.AABB(carX1 - 2.4f, Y, 20.0f, carX1 + 2.4f, Y + 1.6f, 22.0f, S));
        colliders.add(new Math3D.AABB(carX2 - 2.4f, Y, 20.5f, carX2 + 2.4f, Y + 1.6f, 22.5f, S));
        addProp(ModelLibrary.PROP_CAR, S, carX1, Y, 21.0f, 15f + r.nextFloat() * 16f, 1f, 0.85f, 0.72f, 0.64f, 0.28f);
        addProp(ModelLibrary.PROP_CAR, S, carX2, Y, 21.5f, -165f + r.nextFloat() * 20f, 1f, 0.80f, 0.70f, 0.62f, 0.28f);

        // Eerie twisted dead horror trees silhouetted against stormy lightning!
        addProp(ModelLibrary.PROP_DEAD_TREE, S, -W + 3.2f, Y, 24.5f, r.nextFloat() * 360f, 1f, 0.75f, 0.74f, 0.72f, 0.05f);
        addProp(ModelLibrary.PROP_DEAD_TREE2, S, W - 3.2f, Y, 24.8f, r.nextFloat() * 360f, 1f, 0.75f, 0.74f, 0.72f, 0.05f);
        addProp(ModelLibrary.PROP_DEAD_TREE, S, -8.5f, Y, 25.6f, r.nextFloat() * 360f, 0.82f, 0.70f, 0.70f, 0.68f, 0.05f);
        addProp(ModelLibrary.PROP_STREET_LAMP, S, -7.2f, Y, 18.5f, 0f, 1f, 0.9f, 0.9f, 0.9f, 0.35f);
        addProp(ModelLibrary.PROP_STREET_LAMP, S, 7.2f, Y, 18.5f, 180f, 1f, 0.9f, 0.9f, 0.9f, 0.35f);
        for (float fx = -W + 3f; fx <= W - 3f; fx += 4.5f) {
            if (Math.abs(fx) < 5f) continue;
            addProp(ModelLibrary.PROP_FENCE, S, fx, Y, 27.6f, 0f, 1.2f, 0.85f, 0.80f, 0.76f, 0.25f);
        }

        // Exposed industrial ceiling rafters
        for (float bz = -20f; bz <= 12f; bz += 8f) {
            addVisualBox(S, TextureManager.TEX_RUST, -W + 0.5f, Y + 5.7f, bz - 0.35f, W - 0.5f, Y + 6.4f, bz + 0.35f, 0.3f, 0.68f);
        }

        // Equipment Locker Room (always West side of Lobby for reliable gear access!)
        addSolidBox(S, TextureManager.TEX_CONCRETE, -13.3f, Y, 8.0f, -12.7f, Y + 4.5f, 10.0f, 0.3f, 0.88f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, -13.3f, Y, 12.6f, -12.7f, Y + 4.5f, 15.6f, 0.3f, 0.88f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, -W + 0.5f, Y, 7.7f, -12.7f, Y + 4.5f, 8.3f, 0.3f, 0.88f);
        addSolidBox(S, TextureManager.TEX_RUST, -19.5f, Y, 12.5f, -14.8f, Y + 0.95f, 14.3f, 0.5f, 0.88f);

        // Reception Desk + CCTV Monitors + Ground Security Terminal (Police Directive ZEP-POL-077)
        addSolidBox(S, TextureManager.TEX_CONCRETE, -4.2f, Y, 5.5f, 4.2f, Y + 1.15f, 6.8f, 0.4f, 0.88f);
        addProp(ModelLibrary.PROP_CCTV, S, -2.2f, Y + 1.15f, 6.1f, 15f, 1f, 0.95f, 1.05f, 0.95f, 0.45f);
        addProp(ModelLibrary.PROP_CCTV, S, 2.0f, Y + 1.15f, 6.1f, -20f, 1f, 0.95f, 1.05f, 0.95f, 0.45f);
        terminals.add(new ComputerTerminal(terminals.size(), 0.0f, Y, 6.2f, S, 5));
        // Locker Room Recorder Terminal (Previous Thief Crew's Warning Note REC-THIEF-03)
        terminals.add(new ComputerTerminal(terminals.size(), -14.8f, Y, 10.6f, S, 7));

        // RANDOMIZED INTERIOR MAZE PARTITIONS & COVER CRATES (Different layout every match!)
        int partitionCount = 4 + sizeTier * 2 + r.nextInt(3);
        for (int i = 0; i < partitionCount; i++) {
            float px = -12f + r.nextFloat() * 24f;
            float pz = -17f + r.nextFloat() * 19f;
            if (Math.abs(px) < 4.5f && pz > 3.5f) continue; // Keep lobby entrance open
            if (r.nextBoolean()) {
                // Horizontal concrete divider wall
                addSolidBox(S, TextureManager.TEX_CONCRETE, px - 2.6f, Y, pz - 0.35f, px + 2.6f, Y + 3.8f, pz + 0.35f, 0.35f, 0.84f);
                addProp(ModelLibrary.PROP_COBWEB, S, px - 2.4f, Y + 2.2f, pz + 0.4f, 0f, 0.85f, 0.8f, 0.8f, 0.78f, 0.05f);
            } else {
                // Industrial cover crate cluster
                addSolidBox(S, TextureManager.TEX_RUST, px - 1.2f, Y, pz - 1.2f, px + 1.2f, Y + 1.65f, pz + 1.2f, 0.5f, 0.85f);
                addProp(ModelLibrary.PROP_CRATE, S, px + 1.6f, Y, pz, r.nextFloat() * 90f, 1f, 0.9f, 0.9f, 0.88f, 0.25f);
            }
        }

        // Blast doors & hazard signs marking stairs (if upperFloorCount == 0, block West Up stair with rubble!)
        addProp(ModelLibrary.PROP_DOOR, S, 19.0f, Y, -1.8f, 0f, 1.15f, 1.05f, 0.75f, 0.70f, 0.35f);
        addProp(ModelLibrary.PROP_HAZARD_SIGN, S, 16.0f, Y + 2.2f, -1.6f, 0f, 1f, 1.15f, 1.05f, 0.85f, 0.3f);
        if (upperFloorCount > 0) {
            addProp(ModelLibrary.PROP_DOOR, S, -19.0f, Y, -1.8f, 0f, 1.15f, 0.92f, 0.88f, 0.85f, 0.35f);
            addProp(ModelLibrary.PROP_HAZARD_SIGN, S, -16.0f, Y + 2.2f, -1.6f, 0f, 1f, 1.1f, 1.0f, 0.8f, 0.3f);
        } else {
            // Collapsed upper stairwell barrier!
            addSolidBox(S, TextureManager.TEX_SUBSOIL, -21.5f, Y, -3.5f, -16.5f, Y + 3.5f, -1.2f, 0.4f, 0.75f);
            addProp(ModelLibrary.PROP_RUBBLE, S, -19.0f, Y, -1.0f, 20f, 1.4f, 0.75f, 0.72f, 0.70f, 0.1f);
        }

        // Extra horror clutter in lobby
        addProp(ModelLibrary.PROP_TRASHCAN, S, -5.8f, Y, 14.5f, 0f, 1f, 0.88f, 0.88f, 0.86f, 0.3f);
        addProp(ModelLibrary.PROP_GAS_CAN, S, 5.2f, Y, 14.5f, 40f, 1f, 1.05f, 0.85f, 0.82f, 0.4f);
        addProp(ModelLibrary.PROP_WALL_VENT, S, -12.6f, Y + 3.0f, 11.2f, 90f, 1f, 0.8f, 0.82f, 0.8f, 0.3f);
        for (float lz = -14f; lz <= 10f; lz += 12f) {
            addProp(ModelLibrary.PROP_CEIL_LAMP, S, -6f, Y + 5.9f, lz, 0f, 1.35f, 0.95f, 0.90f, 0.78f, 0.5f);
            addProp(ModelLibrary.PROP_CEIL_LAMP, S, 6f, Y + 5.9f, lz, 0f, 1.35f, 0.95f, 0.90f, 0.78f, 0.5f);
        }

        // Randomized Overgrown Tall Grass Patches on Ground Floor (different every run!)
        int grassCount = 7 + sizeTier * 3;
        for (int i = 0; i < grassCount; i++) {
            float gx = -(W - 5f) + r.nextFloat() * (2 * (W - 5f));
            float gz = (i < 2) ? (18.5f + r.nextFloat() * 4.5f) : (-20f + r.nextFloat() * 32f);
            if (Math.abs(gx) < 3.5f && gz > 14f) continue;
            grassPatches.add(new GrassPatch(gx, Y, gz, 2.8f + r.nextFloat() * 0.9f));
        }

        // Ground Ceiling (leaving central atrium open when Upper Floors exist!)
        if (upperFloorCount > 0) {
            addVisualBox(S, TextureManager.TEX_CONCRETE, -W, Y + 6.4f, -26.5f, -8, Y + 6.95f, 16, 0.25f, 0.65f);
            addVisualBox(S, TextureManager.TEX_CONCRETE, 8, Y + 6.4f, -26.5f, W, Y + 6.95f, 16, 0.25f, 0.65f);
            addVisualBox(S, TextureManager.TEX_CONCRETE, -8, Y + 6.4f, 4, 8, Y + 6.95f, 16, 0.25f, 0.65f);
            addVisualBox(S, TextureManager.TEX_CONCRETE, -8, Y + 6.4f, -26.5f, 8, Y + 6.95f, -10, 0.25f, 0.65f);
        } else {
            addVisualBox(S, TextureManager.TEX_CONCRETE, -W, Y + 6.4f, -26.5f, W, Y + 6.95f, 16, 0.25f, 0.62f);
        }

        // Atmospheric Horror Lights on Ground Floor (pulsing crimson emergency lights + dim sodium yard lamp)
        staticLights.add(new PointLight(18.5f, Y + 3.2f, -3.0f, 1.85f, 0.16f, 0.12f, S, false));
        staticLights.add(new PointLight(-19.0f, Y + 3.2f, -19.0f, 1.75f, 0.18f, 0.12f, S, false));
        staticLights.add(new PointLight(-7.2f, Y + 4.8f, 18.5f, 1.05f, 0.78f, 0.42f, S, true));
        staticLights.add(new PointLight(-17.0f, Y + 3.6f, 12.0f, 0.85f, 0.72f, 0.46f, S, true));
    }

    private void buildUpperFloor(Random r, float Y, int floorIndex) {
        final int S = SECTOR_UPPER;
        final float W = halfW;

        // Outer industrial brick walls
        addSolidBox(S, TextureManager.TEX_BRICK, -W - 0.5f, Y, -27.0f, -W + 0.5f, Y + 6.0f, 16.5f, 0.24f, 0.80f);
        addSolidBox(S, TextureManager.TEX_BRICK, W - 0.5f, Y, -27.0f, W + 0.5f, Y + 6.0f, 16.5f, 0.24f, 0.80f);
        addSolidBox(S, TextureManager.TEX_BRICK, -W - 0.5f, Y, -27.0f, W + 0.5f, Y + 6.0f, -26.0f, 0.24f, 0.80f);
        addSolidBox(S, TextureManager.TEX_BRICK, -W - 0.5f, Y, 15.5f, W + 0.5f, Y + 6.0f, 16.5f, 0.24f, 0.80f);
        if (floorIndex == upperFloorCount - 1) {
            addVisualBox(S, TextureManager.TEX_CONCRETE, -W, Y + 5.8f, -26.5f, W, Y + 6.3f, 16.0f, 0.25f, 0.58f);
        }

        // Solid perimeter leaving Central Atrium (-8..8, -10..4) for FRAGILE SLABS and West/East stair openings!
        addSolidBox(S, TextureManager.TEX_CONCRETE, -W, Y - 0.55f, 4, W, Y, 16, 0.25f, 0.80f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, -W, Y - 0.55f, -26.5f, W, Y, -15.5f, 0.25f, 0.80f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, -8.3f, Y - 0.55f, -15.5f, 14.5f, Y, -10, 0.25f, 0.80f);
        if (floorIndex == 0 && upperFloorCount < 2) {
            addSolidBox(S, TextureManager.TEX_CONCRETE, 14.5f, Y - 0.55f, -15.5f, W, Y, -10, 0.25f, 0.80f);
        }
        addSolidBox(S, TextureManager.TEX_CONCRETE, -16.8f, Y - 0.55f, -10, -8, Y, 4, 0.25f, 0.80f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, -W, Y - 0.55f, -1.8f, -16.8f, Y, 4, 0.25f, 0.80f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, 8, Y - 0.55f, -10, W, Y, 4, 0.25f, 0.80f);
        // Solid narrow steel walkways crisscrossing the Fragile Atrium
        addSolidBox(S, TextureManager.TEX_RUST, -8, Y - 0.45f, -3.5f, 8, Y, -2.5f, 0.4f, 0.78f);
        addSolidBox(S, TextureManager.TEX_RUST, -0.5f, Y - 0.45f, -10, 0.5f, Y, 4, 0.4f, 0.78f);

        // 4-6 Randomized Fragile Floor Slabs per Upper Floor!
        float[][] slabDefs = {
                {-7.8f, -0.6f, -9.8f, -3.6f},
                {0.6f, 7.8f, -9.8f, -3.6f},
                {-7.8f, -0.6f, -2.4f, 3.8f},
                {0.6f, 7.8f, -2.4f, 3.8f},
        };
        for (float[] sd : slabDefs) {
            boolean frostWeak = (sd[2] < -4f) || (r.nextFloat() < 0.35f);
            float limit = 18f + r.nextFloat() * 6f;
            FragileSlab slab = new FragileSlab(fragileSlabs.size(), sd[0], sd[1], sd[2], sd[3], Y, limit, frostWeak);
            slab.floorCollider = new Math3D.AABB(sd[0], Y - 0.45f, sd[2], sd[1], Y, sd[3], S);
            colliders.add(slab.floorCollider);
            fragileSlabs.add(slab);
        }

        // Watch Division benches & Nitrogen Tanks & Supercomputer Racks
        builders[S][TextureManager.TEX_SIGN_ZEPASA].addSign(-10f, Y + 3.4f, 15.3f, 4.2f, 1.8f, 1, 0.92f);
        builders[S][TextureManager.TEX_SIGN_LAB].addSign(0f, Y + 3.6f, -25.6f, 4.4f, 2.0f, 0, 0.92f);
        addSolidBox(S, TextureManager.TEX_RUST, -17f, Y, 10f, -12f, Y + 1.0f, 12f, 0.5f, 0.85f);
        addProp(ModelLibrary.PROP_N2_TANK, S, -9.5f, Y, -21.5f, 0f, 1f, 0.82f, 0.98f, 1.15f, 0.55f);
        addProp(ModelLibrary.PROP_N2_TANK, S, 9.5f, Y, -21.5f, 180f, 1f, 0.82f, 0.98f, 1.15f, 0.55f);
        addProp(ModelLibrary.PROP_PIPE, S, -3.5f, Y + 3.3f, -18.5f, 90f, 1.2f, 0.82f, 0.95f, 1.15f, 0.5f);
        addProp(ModelLibrary.PROP_PIPE, S, 3.5f, Y + 3.3f, -18.5f, 90f, 1.2f, 0.82f, 0.95f, 1.15f, 0.5f);
        addProp(ModelLibrary.PROP_RAIL, S, -8.1f, Y, -6.5f, 90f, 1.2f, 0.95f, 0.90f, 0.82f, 0.35f);
        addProp(ModelLibrary.PROP_RAIL, S, 8.1f, Y, -6.5f, 90f, 1.2f, 0.95f, 0.90f, 0.82f, 0.35f);
        addProp(ModelLibrary.PROP_LAB_SHELF, S, -W + 1.8f, Y, 6.5f, 90f, 1f, 0.9f, 0.9f, 0.92f, 0.3f);
        addProp(ModelLibrary.PROP_HAZARD_SIGN, S, 11.2f, Y + 2.0f, 3.8f, -90f, 1f, 1.1f, 1.0f, 0.78f, 0.3f);
        addProp(ModelLibrary.PROP_COBWEB, S, -W + 1.2f, Y + 3.8f, 14.5f, 45f, 1.1f, 0.8f, 0.8f, 0.78f, 0.05f);
        addProp(ModelLibrary.PROP_COBWEB, S, W - 1.2f, Y + 3.8f, -24.5f, -135f, 1.1f, 0.8f, 0.8f, 0.78f, 0.05f);

        // Climbable safety crates inside randomized CO2 zones!
        float co2X = 11.5f + r.nextFloat() * 5.0f;
        float co2Z = -5.0f + r.nextFloat() * 8.0f;
        addSolidBox(S, TextureManager.TEX_RUST, co2X - 1.0f, Y, co2Z - 1.0f, co2X + 1.0f, Y + 1.05f, co2Z + 1.0f, 0.5f, 0.88f);
        addProp(ModelLibrary.PROP_CRATE, S, co2X + 2.4f, Y, co2Z, 15f, 1f, 0.9f, 0.9f, 0.88f, 0.25f);
        gasZones.add(new GasZone(GasZone.TYPE_CO2, co2X, Y, co2Z, 6.0f, 1.32f, S));
        gasZones.add(new GasZone(GasZone.TYPE_CO2, -11.5f, Y, 5.5f + r.nextFloat() * 3f, 4.8f, 1.32f, S));

        // Randomized Liquid Nitrogen (N2) Mist Zones (freeze snakes + weaken slabs!)
        gasZones.add(new GasZone(GasZone.TYPE_N2, -5.5f + r.nextFloat() * 2f, Y, -16.5f, 4.5f, 3.0f, S));
        gasZones.add(new GasZone(GasZone.TYPE_N2, 5.5f - r.nextFloat() * 2f, Y, -16.5f, 4.5f, 3.0f, S));

        // Preserved Supercomputer Terminals on this Upper Floor
        int loreA = (floorIndex == 0) ? 0 : 3;
        int loreB = (floorIndex == 0) ? 2 : 0;
        terminals.add(new ComputerTerminal(terminals.size(), 13.5f, Y, -5.5f + r.nextFloat() * 3f, S, loreA));
        terminals.add(new ComputerTerminal(terminals.size(), -13.5f, Y, -13.0f, S, loreB));
        if (floorIndex == 0 && upperFloorCount == 1) {
            terminals.add(new ComputerTerminal(terminals.size(), 12.5f, Y, -18.5f, S, 3));
        }

        // Dim dying industrial lights
        if (floorIndex == 0) {
            staticLights.add(new PointLight(0f, Y + 4.4f, -17f, 0.45f, 0.82f, 1.35f, S, true));
            staticLights.add(new PointLight(14f, Y + 3.8f, -2f, 0.52f, 0.92f, 0.48f, S, true));
            staticLights.add(new PointLight(-12f, Y + 3.8f, 11f, 0.95f, 0.58f, 0.28f, S, true));
        }
    }

    private void buildSubsoilFloor1(Random r) {
        final int S = SECTOR_SUBSOIL;
        final float Y = Y_SUBSOIL;
        final float W = halfW;
        final float bottomY = (subsoilFloorCount >= 2) ? Y_SUBSOIL_2 - 1f : Y_FOSSIL_PIT - 1f;

        // Outer pitch-dark corroded cavern walls
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -W - 0.5f, bottomY, -27.0f, -W + 0.5f, Y + 6.0f, 22.5f, 0.24f, 0.70f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, W - 0.5f, bottomY, -27.0f, W + 0.5f, Y + 6.0f, 22.5f, 0.24f, 0.70f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -W - 0.5f, bottomY, -27.0f, W + 0.5f, Y + 6.0f, -26.0f, 0.24f, 0.70f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -W - 0.5f, bottomY, 21.5f, W + 0.5f, Y + 6.0f, 22.5f, 0.24f, 0.70f);
        addVisualBox(S, TextureManager.TEX_SUBSOIL, -W, Y + 5.6f, -26.5f, W, Y + 6.2f, 22.0f, 0.25f, 0.48f);

        // Dry walkways
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -W, Y - 0.6f, -26.5f, W, Y, -8, 0.25f, 0.74f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -W, Y - 0.6f, -8, -11, Y, 12, 0.25f, 0.74f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -W, Y - 0.6f, 8, 8, Y, 13.5f, 0.25f, 0.74f);

        // 1. OPAQUE ÁGUA-CIMENTO (Central Basin with randomized stepping pillar!)
        cementWaterBuilder.addPlaneY(-11.2f, -8.2f, 7.2f, 8.2f, Y - 0.12f, 0.32f, 0.82f, false);
        waterPools.add(new WaterPool(WaterPool.KIND_CEMENT, -11f, 7f, -8f, 8f, Y - 0.12f, 2.3f));
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -11f, Y - 1.1f, -8f, -8.7f, Y - 0.45f, 8f, 0.3f, 0.58f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, 4.7f, Y - 1.1f, -8f, 7f, Y - 0.45f, 8f, 0.3f, 0.58f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -8.7f, Y - 1.1f, -8f, 4.7f, Y - 0.45f, -5.7f, 0.3f, 0.58f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -8.7f, Y - 1.1f, 5.7f, 4.7f, Y - 0.45f, 8f, 0.3f, 0.58f);
        float islX = -3.0f + r.nextFloat() * 3.0f;
        addSolidBox(S, TextureManager.TEX_CONCRETE, islX - 1.6f, Y - 0.5f, -1.6f, islX + 1.6f, Y + 0.05f, 1.6f, 0.4f, 0.80f);

        // 2. CHEMICAL LAKE (East Wing) + Narrow Jumping Catwalks
        chemLakeBuilder.addPlaneY(7.0f, -8.2f, W - 0.4f, 14.2f, Y - 0.22f, 0.30f, 0.92f, false);
        waterPools.add(new WaterPool(WaterPool.KIND_CHEMICAL, 7.2f, W - 0.5f, -8f, 14f, Y - 0.22f, 1.4f));
        addSolidBox(S, TextureManager.TEX_RUST, 9.5f, Y - 0.2f, -7.8f, 11.4f, Y + 0.12f, -3.5f, 0.5f, 0.85f);
        addSolidBox(S, TextureManager.TEX_RUST, 12.2f, Y - 0.2f, -2.2f, 14.4f, Y + 0.18f, 1.8f, 0.5f, 0.85f);
        addSolidBox(S, TextureManager.TEX_RUST, 15.2f, Y - 0.2f, 3.0f, 17.6f, Y + 0.15f, 6.8f, 0.5f, 0.85f);
        addSolidBox(S, TextureManager.TEX_RUST, 12.0f, Y - 0.2f, 8.2f, 16.0f, Y + 0.15f, 10.6f, 0.5f, 0.85f);
        addSolidBox(S, TextureManager.TEX_RUST, 17.5f, Y - 0.2f, 8.0f, W - 1.0f, Y + 0.15f, 12.5f, 0.5f, 0.85f);

        // 3. "LABORATÓRIO" DOOR + HANGING CAGE LAMP (Reference Photo 1!) + Vacuum Chambers
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -11.6f, Y, -2f, -11.0f, Y + 5.2f, 2.5f, 0.3f, 0.78f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -11.6f, Y, 5.2f, -11.0f, Y + 5.2f, 9.0f, 0.3f, 0.78f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -11.6f, Y + 3.2f, 2.5f, -11.0f, Y + 5.2f, 5.2f, 0.3f, 0.78f);
        builders[S][TextureManager.TEX_SIGN_LAB].addSign(-10.92f, Y + 4.15f, 3.85f, 3.0f, 1.35f, 2, 1.0f);
        builders[S][TextureManager.TEX_RUST].addCylinderY(-9.6f, Y + 3.9f, 3.85f, 0.04f, 1.7f, 6, 0.75f);
        builders[S][TextureManager.TEX_GOLD].addCylinderY(-9.6f, Y + 3.55f, 3.85f, 0.16f, 0.35f, 8, 1.55f);
        addProp(ModelLibrary.PROP_DOOR, S, -11.3f, Y, 3.85f, 90f, 1.0f, 0.85f, 0.75f, 0.68f, 0.35f);

        vacuumChambers.add(new VacuumChamber(0, -17.5f, Y, 3.0f, 40));
        if (resourceTier >= 1) {
            vacuumChambers.add(new VacuumChamber(1, -17.5f, Y, 8.5f, 41));
        }

        // 4. FOSSIL PIT (Y = -9.5) with Bone Piles & Cobwebs!
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -W, Y_FOSSIL_PIT - 0.6f, 14, W, Y_FOSSIL_PIT, 22, 0.25f, 0.68f);
        builders[S][TextureManager.TEX_CONCRETE].addRampZ(-4.0f, 0.0f, Y, 13.5f, Y_FOSSIL_PIT, 17.5f, 0.4f, 0.78f);
        ramps.add(new Ramp(-4.2f, 0.2f, 13.3f, 17.7f, Y, Y_FOSSIL_PIT, true, S));
        addSolidBox(S, TextureManager.TEX_CONCRETE, -11.5f, Y_FOSSIL_PIT, 18.0f, -8.5f, Y_FOSSIL_PIT + 0.85f, 20.5f, 0.5f, 0.80f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, 6.5f, Y_FOSSIL_PIT, 18.0f, 9.5f, Y_FOSSIL_PIT + 0.85f, 20.5f, 0.5f, 0.80f);

        // Creepy Horror Props in Subsoil: Bone piles, hanging cobwebs, half-submerged barrels, lab vessels!
        addProp(ModelLibrary.PROP_BONES, S, -6.5f, Y_FOSSIL_PIT, 19.2f, r.nextFloat() * 360f, 1.2f, 0.9f, 0.85f, 0.72f, 0.12f);
        addProp(ModelLibrary.PROP_BONES, S, 3.2f, Y_FOSSIL_PIT, 17.5f, r.nextFloat() * 360f, 1.1f, 0.9f, 0.85f, 0.72f, 0.12f);
        addProp(ModelLibrary.PROP_BONES, S, -14.2f, Y, -5.0f, r.nextFloat() * 360f, 1.0f, 0.85f, 0.80f, 0.68f, 0.12f);
        addProp(ModelLibrary.PROP_COBWEB, S, -12.0f, Y + 3.6f, 2.5f, 90f, 1.2f, 0.78f, 0.78f, 0.76f, 0.05f);
        addProp(ModelLibrary.PROP_COBWEB, S, 8.5f, Y + 3.8f, -14.0f, 180f, 1.2f, 0.78f, 0.78f, 0.76f, 0.05f);
        addProp(ModelLibrary.PROP_LAB_VESSEL, S, -W + 1.8f, Y, 1.5f, 90f, 1f, 0.80f, 1.25f, 0.90f, 0.55f);
        addProp(ModelLibrary.PROP_LAB_SHELF, S, -15.0f, Y, 11.5f, 0f, 1f, 0.88f, 0.90f, 0.88f, 0.3f);
        addProp(ModelLibrary.PROP_BARREL, S, -6.5f, Y - 0.52f, -1.8f, 35f, 1.15f, 0.90f, 0.80f, 0.72f, 0.38f);
        addProp(ModelLibrary.PROP_BARREL, S, -1.5f, Y - 0.45f, 3.2f, 110f, 1.10f, 0.85f, 0.78f, 0.70f, 0.38f);
        addProp(ModelLibrary.PROP_BARREL, S, 15.5f, Y - 0.48f, -4.0f, 210f, 1.15f, 0.78f, 0.92f, 0.68f, 0.38f);
        addProp(ModelLibrary.PROP_HAZARD_SIGN, S, 8.8f, Y + 2.0f, -8.5f, 0f, 1f, 1.15f, 1.1f, 0.75f, 0.3f);
        addProp(ModelLibrary.PROP_PIPE, S, -4.0f, Y + 3.2f, -14.5f, 0f, 1.2f, 0.88f, 0.82f, 0.78f, 0.35f);

        // Infiltration Drips & Subsoil Ceiling Collapses
        dripZones.add(new DripZone(-13.5f, Y + 5.5f, Y, -13.0f, false));
        dripZones.add(new DripZone(2.5f + r.nextFloat() * 3f, Y + 5.5f, Y, -14.0f, true));
        dripZones.add(new DripZone(-15.0f, Y + 5.5f, Y, 5.5f, true));

        CollapseZone mainStairCollapse = new CollapseZone(0, 12.5f, Y, -12.0f, 3.2f, true);
        mainStairCollapse.blockerCollider = new Math3D.AABB(10.0f, Y, -14.5f, 15.0f, Y + 4.5f, -9.5f, S);
        mainStairCollapse.blockerCollider.active = false;
        colliders.add(mainStairCollapse.blockerCollider);
        collapseZones.add(mainStairCollapse);

        // Subsoil Terminals ("Dinheiro. Fama. História." + Água-Cimento + K-Pg Bio Dossier)
        terminals.add(new ComputerTerminal(terminals.size(), -13.5f, Y, -13.0f, S, 1));
        terminals.add(new ComputerTerminal(terminals.size(), -14.0f, Y, 10.5f, S, 4));
        if (subsoilFloorCount == 1) {
            terminals.add(new ComputerTerminal(terminals.size(), -14.5f, Y_FOSSIL_PIT, 19.5f, S, 6));
        }

        // Eerie Subsoil Lighting: Warm cage lamp at LABORATÓRIO + pulsing blood-red stair lights + sickly green pit glow
        staticLights.add(new PointLight(-9.5f, Y + 3.6f, 3.85f, 1.65f, 0.96f, 0.36f, S, true));
        staticLights.add(new PointLight(10.5f, Y + 3.2f, -12.0f, 1.85f, 0.14f, 0.10f, S, true));
        staticLights.add(new PointLight(-19.0f, Y + 3.2f, -18.5f, 1.75f, 0.16f, 0.10f, S, false));
        staticLights.add(new PointLight(-2.0f, Y_FOSSIL_PIT + 3.0f, 19.0f, 0.42f, 1.25f, 0.28f, S, true));
    }

    /** Optional 2nd Deep Abyssal Subsoil floor (Y = -14.0) rolled on ~42% of matches! */
    private void buildSubsoilFloor2(Random r) {
        final int S = SECTOR_SUBSOIL;
        final float Y = Y_SUBSOIL_2;
        final float W = halfW;

        addSolidBox(S, TextureManager.TEX_SUBSOIL, -W, Y - 0.6f, -26.5f, W, Y, 14.0f, 0.25f, 0.64f);
        // Ramp descending from Fossil Pit (Y=-9.5, Z=14.0) down North into Deep Abyssal Subsoil (Y=-14.0, Z=5.0) at X=2..6!
        builders[S][TextureManager.TEX_RUST].addRampZ(2.0f, 6.0f, Y_FOSSIL_PIT, 14.0f, Y, 5.0f, 0.4f, 0.72f);
        ramps.add(new Ramp(1.8f, 6.2f, 4.8f, 14.2f, Y, Y_FOSSIL_PIT, true, S));

        // Extra Vacuum Chamber & Bone Piles & Rubble in the Deep Abyssal Cavern!
        vacuumChambers.add(new VacuumChamber(vacuumChambers.size(), -12.0f, Y, -6.0f, 42));
        addProp(ModelLibrary.PROP_BONES, S, -4.0f, Y, -4.0f, 40f, 1.4f, 0.85f, 0.80f, 0.65f, 0.12f);
        addProp(ModelLibrary.PROP_BONES, S, 8.0f, Y, -10.0f, 180f, 1.3f, 0.85f, 0.80f, 0.65f, 0.12f);
        addProp(ModelLibrary.PROP_RUBBLE, S, -8.0f, Y, -14.0f, 60f, 1.5f, 0.65f, 0.64f, 0.62f, 0.1f);
        addProp(ModelLibrary.PROP_LAB_VESSEL, S, 10.0f, Y, -4.0f, -90f, 1.1f, 0.75f, 1.25f, 0.80f, 0.55f);
        terminals.add(new ComputerTerminal(terminals.size(), 0.0f, Y, -14.5f, S, 6));
    }

    private void buildStaircases() {
        // 1. L-Staircase UP: Ground (0) -> Upper 1 (+7) if upperFloorCount >= 1
        if (upperFloorCount >= 1) {
            builders[SECTOR_GROUND][TextureManager.TEX_RUST].addRampZ(-21f, -17f, Y_GROUND, -2f, 3.5f, -11f, 0.35f, 0.85f);
            builders[SECTOR_UPPER][TextureManager.TEX_RUST].addRampZ(-21f, -17f, Y_GROUND, -2f, 3.5f, -11f, 0.35f, 0.85f);
            ramps.add(new Ramp(-21.2f, -16.8f, -11.2f, -1.8f, 3.5f, Y_GROUND, true, -1));
            addSolidBox(SECTOR_GROUND, TextureManager.TEX_CONCRETE, -21.2f, 3.1f, -15.2f, -16.5f, 3.5f, -11.0f, 0.4f, 0.82f);
            addVisualBox(SECTOR_UPPER, TextureManager.TEX_CONCRETE, -21.2f, 3.1f, -15.2f, -16.5f, 3.5f, -11.0f, 0.4f, 0.82f);
            for (int st = 0; st < 8; st++) {
                float sx0 = -16.5f + st * 1.0f;
                float sy1 = 3.5f + (st + 1) * (3.5f / 8f);
                addVisualBox(SECTOR_GROUND, TextureManager.TEX_RUST, sx0, sy1 - 0.35f, -15f, sx0 + 1.05f, sy1, -11f, 0.5f, 0.85f);
                addVisualBox(SECTOR_UPPER, TextureManager.TEX_RUST, sx0, sy1 - 0.35f, -15f, sx0 + 1.05f, sy1, -11f, 0.5f, 0.85f);
            }
            ramps.add(new Ramp(-16.7f, -8.3f, -15.2f, -10.8f, 3.5f, Y_UPPER, false, -1));
        }

        // 1B. Second Staircase UP: Upper 1 (+7) -> Upper 2 (+14) on East wing when upperFloorCount == 2!
        if (upperFloorCount >= 2) {
            builders[SECTOR_UPPER][TextureManager.TEX_RUST].addRampZ(15.0f, 19.0f, Y_UPPER, -10.0f, Y_UPPER_2, -19.5f, 0.35f, 0.82f);
            ramps.add(new Ramp(14.8f, 19.2f, -19.7f, -9.8f, Y_UPPER_2, Y_UPPER, true, SECTOR_UPPER));
        }

        // 2. Main East L-Staircase DOWN: Ground (0) -> Subsoil (-7)
        builders[SECTOR_GROUND][TextureManager.TEX_SUBSOIL].addRampZ(17f, 21f, Y_GROUND, -2f, -3.5f, -11f, 0.35f, 0.82f);
        builders[SECTOR_SUBSOIL][TextureManager.TEX_SUBSOIL].addRampZ(17f, 21f, Y_GROUND, -2f, -3.5f, -11f, 0.35f, 0.82f);
        ramps.add(new Ramp(16.8f, 21.2f, -11.2f, -1.8f, -3.5f, Y_GROUND, true, -1));
        addSolidBox(SECTOR_SUBSOIL, TextureManager.TEX_SUBSOIL, 16.5f, -3.9f, -15.2f, 21.2f, -3.5f, -11.0f, 0.4f, 0.78f);
        addVisualBox(SECTOR_GROUND, TextureManager.TEX_SUBSOIL, 16.5f, -3.9f, -15.2f, 21.2f, -3.5f, -11.0f, 0.4f, 0.78f);
        for (int st = 0; st < 8; st++) {
            float sx1 = 16.5f - st * 1.0f;
            float sy1 = -3.5f - (st + 1) * (3.5f / 8f);
            addVisualBox(SECTOR_SUBSOIL, TextureManager.TEX_RUST, sx1 - 1.05f, sy1 - 0.35f, -15f, sx1, sy1, -11f, 0.5f, 0.80f);
            addVisualBox(SECTOR_GROUND, TextureManager.TEX_RUST, sx1 - 1.05f, sy1 - 0.35f, -15f, sx1, sy1, -11f, 0.5f, 0.80f);
        }
        ramps.add(new Ramp(8.3f, 16.7f, -15.2f, -10.8f, Y_SUBSOIL, -3.5f, false, -1));

        // 3. Alternate NW Service Staircase DOWN: Ground (0) -> Subsoil (-7) (NEVER blocked!)
        builders[SECTOR_GROUND][TextureManager.TEX_RUST].addRampZ(-22f, -18f, Y_GROUND, -16f, Y_SUBSOIL, -25f, 0.35f, 0.82f);
        builders[SECTOR_SUBSOIL][TextureManager.TEX_RUST].addRampZ(-22f, -18f, Y_GROUND, -16f, Y_SUBSOIL, -25f, 0.35f, 0.82f);
        ramps.add(new Ramp(-22.2f, -17.8f, -25.2f, -15.8f, Y_SUBSOIL, Y_GROUND, true, -1));
    }

    private void buildCameras() {
        cctvCameras.add(new SecurityCamera("cam_01", SECTOR_GROUND, -13f, Y_GROUND + 5.2f, 14f, -35f, -22f));
        cctvCameras.add(new SecurityCamera("cam_02", SECTOR_GROUND, 13f, Y_GROUND + 5.0f, 18f, 145f, -20f));
        cctvCameras.add(new SecurityCamera("cam_03", SECTOR_GROUND, 12f, Y_GROUND + 4.8f, 4f, -145f, -22f));
        if (upperFloorCount >= 1) {
            cctvCameras.add(new SecurityCamera("cam_04", SECTOR_UPPER, -11f, Y_UPPER + 5.0f, 7f, -135f, -28f));
            cctvCameras.add(new SecurityCamera("cam_05", SECTOR_UPPER, 13f, Y_UPPER + 4.8f, -23f, 45f, -20f));
        }
        if (upperFloorCount >= 2) {
            cctvCameras.add(new SecurityCamera("cam_06", SECTOR_UPPER, -11f, Y_UPPER_2 + 4.8f, 7f, -135f, -25f));
        }
        cctvCameras.add(new SecurityCamera("cam_07", SECTOR_SUBSOIL, -13f, Y_SUBSOIL + 4.8f, -11f, -135f, -25f));
        cctvCameras.add(new SecurityCamera("cam_08", SECTOR_SUBSOIL, -10f, Y_SUBSOIL + 4.6f, 11f, 55f, -22f));
    }

    public static int sectorFromY(float y) {
        if (y >= 4.2f) return SECTOR_UPPER;
        if (y <= -2.8f) return SECTOR_SUBSOIL;
        return SECTOR_GROUND;
    }

    public static String sectorName(int sector) {
        if (sector == SECTOR_UPPER) return Lang.t("sector_upper");
        if (sector == SECTOR_SUBSOIL) return Lang.t("sector_subsoil");
        return Lang.t("sector_ground");
    }

    public boolean isOccluded(float x1, float y1, float z1, float x2, float y2, float z2) {
        float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < 0.25f) return false;
        dx /= dist; dy /= dist; dz /= dist;
        int s1 = sectorFromY(y1), s2 = sectorFromY(y2);
        for (int i = 0; i < colliders.size(); i++) {
            Math3D.AABB b = colliders.get(i);
            if (!b.active) continue;
            if (b.sector != -1 && b.sector != s1 && b.sector != s2) continue;
            if (s1 == s2 && (b.maxY - b.minY) < 0.8f && b.maxY <= Math.min(y1, y2) - 0.1f) continue;
            float hit = Math3D.rayAABB(x1, y1, z1, dx, dy, dz, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, dist - 0.25f);
            if (hit > 0.15f && hit < dist - 0.25f) return true;
        }
        return false;
    }
}
