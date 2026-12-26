package com.zepasa.game;

import java.util.ArrayList;
import java.util.List;

/**
 * Vertical 3-Zone Zepasa Factory Architecture & Spatial Data:
 * - SECTOR_GROUND (Y = 0.0): Daylight lobby, overgrown tall grass, equipment locker, extraction van, Police patrols.
 * - SECTOR_UPPER  (Y = 7.0): Watch Division, Liquid N2 Division (frost/mist), Supercomputer Division (CO2 leaks),
 *                            8 fragile slabs above holes to Ground Floor, Snakes.
 * - SECTOR_SUBSOIL (Y = -7.0 & Fossil Pit Y = -9.5): Pitch dark, opaque Água-Cimento flood, Chemical Lakes + narrow
 *                            catwalks, ceiling drips, collapsible main stairs + alternate service stairs,
 *                            "LABORATÓRIO" Vacuum Chambers, Fossil Pit, Radiation Creatures.
 *
 * Uses aggressive sector-based static mesh batching: 1 VBO/VAO per texture per sector!
 */
public final class FactoryMap {
    public static final int SECTOR_GROUND = 0;
    public static final int SECTOR_UPPER = 1;
    public static final int SECTOR_SUBSOIL = 2;
    public static final int SECTOR_COUNT = 3;

    public static final float Y_SUBSOIL = -7.0f;
    public static final float Y_FOSSIL_PIT = -9.5f;
    public static final float Y_GROUND = 0.0f;
    public static final float Y_UPPER = 7.0f;

    // Walkable sloped ramp / stair segment
    public static final class Ramp {
        public float minX, maxX, minZ, maxZ;
        public float yAtMin, yAtMax;
        public boolean alongZ; // true = slopes from minZ to maxZ; false = slopes from minX to maxX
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
            float t;
            if (alongZ) {
                t = (z - minZ) / Math.max(maxZ - minZ, 0.01f);
            } else {
                t = (x - minX) / Math.max(maxX - minX, 0.01f);
            }
            return Math3D.lerp(yAtMin, yAtMax, Math3D.clamp(t, 0f, 1f));
        }
    }

    // Fragile slab on Upper Floor spanning a hole straight down to Ground Floor!
    public static final class FragileSlab {
        public final int id;
        public final float minX, maxX, minZ, maxZ, y;
        public final float baseMaxWeightKg;
        public final boolean nearNitrogen;
        public float stress = 0f;         // 0..3 seconds accumulated under overload
        public int warningStage = 0;      // 0=ok, 1=dust, 2=creaks+cracks, 3=COLLAPSED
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
            // Liquid Nitrogen frost makes slabs dramatically weaker!
            return nearNitrogen ? baseMaxWeightKg * 0.58f : baseMaxWeightKg;
        }

        public boolean containsXZ(float x, float z) {
            return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
        }
    }

    // Gas hazard zone (CO2 low-lying invisible gas, or N2 visible cold mist)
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

    // Tall grass patch on Ground Floor (rustles loudly when walking fast)
    public static final class GrassPatch {
        public final float cx, y, cz, radius;
        public float swayAmount = 0f;

        public GrassPatch(float cx, float y, float cz, float radius) {
            this.cx = cx; this.y = y; this.cz = cz; this.radius = radius;
        }
    }

    // Opaque Água-Cimento or Chemical Lake pool in Subsoil
    public static final class WaterPool {
        public static final int KIND_CEMENT = 0;
        public static final int KIND_CHEMICAL = 1;
        public final int kind;
        public final float minX, maxX, minZ, maxZ, surfaceY;
        public final float rimWidth; // Shallow border vs deep center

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

        /** Returns 0 outside, 0..0.69 on shallow rim, 1.0 in deep center. */
        public float getDepth(float x, float z) {
            if (!containsXZ(x, z)) return 0f;
            float edgeDist = Math.min(Math.min(x - minX, maxX - x), Math.min(z - minZ, maxZ - z));
            if (edgeDist < rimWidth) {
                return 0.25f + 0.40f * (edgeDist / Math.max(rimWidth, 0.1f));
            }
            return 1.0f;
        }
    }

    // Subsoil infiltration drip (sparks panels, weakens slabs, damages preserved computers)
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

    // Subsoil ceiling collapse zone (3-stage warning, blocks main stair forcing alternate route)
    public static final class CollapseZone {
        public final int id;
        public final float cx, y, cz, radius;
        public final boolean blocksMainStair;
        public int warningStage = 0; // 0=stable, 1=dust, 2=creaks, 3=COLLAPSED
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

    // Subsoil Vacuum Chamber holding a high-value Core ("PSSSHHH!" on break)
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

    // Preserved Computer Terminal (can be turned ON -> flickers lights + cooler sound + lore & vault radar)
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

    // Vintage Zepasa CCTV Security Camera for Spectator Mode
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

    // Collision & world metadata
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

    // Extraction point at Ground Floor Exterior Yard
    public final float extractX = 0.0f, extractY = Y_GROUND, extractZ = 24.5f;

    // Batched static GPU meshes per sector (1 draw call per used texture!)
    public final GpuMesh[][] sectorMeshes = new GpuMesh[SECTOR_COUNT][TextureManager.TEX_COUNT];
    public GpuMesh cementWaterMesh;
    public GpuMesh chemLakeMesh;

    // Pre-built builders populated on CPU, uploaded once on GL thread
    private final MeshBuilder[][] builders = new MeshBuilder[SECTOR_COUNT][TextureManager.TEX_COUNT];
    private MeshBuilder cementWaterBuilder;
    private MeshBuilder chemLakeBuilder;

    public FactoryMap() {
        for (int s = 0; s < SECTOR_COUNT; s++) {
            for (int t = 0; t < TextureManager.TEX_COUNT; t++) {
                builders[s][t] = new MeshBuilder();
            }
        }
        cementWaterBuilder = new MeshBuilder();
        chemLakeBuilder = new MeshBuilder();

        buildGroundSector();
        buildUpperSector();
        buildSubsoilSector();
        buildStaircases();
        buildCameras();
    }

    public void uploadGpuMeshes() {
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

    private void buildGroundSector() {
        final int S = SECTOR_GROUND;
        final float Y = Y_GROUND;

        // Ground floor slab partitioned cleanly around East Subsolo stairwell (X=16.8..21.5, Z=-15.5..-1.8)
        // and NW alternate service stairwell (X=-22.5..-17.5, Z=-25.5..-15.8)
        addSolidBox(S, TextureManager.TEX_CONCRETE, -24f, Y - 0.6f, -1.8f, 24f, Y, 28f, 0.25f, 0.95f);      // South half + yard
        addSolidBox(S, TextureManager.TEX_CONCRETE, -17.5f, Y - 0.6f, -26f, 16.8f, Y, -1.8f, 0.25f, 0.95f); // Center-north hall
        addSolidBox(S, TextureManager.TEX_CONCRETE, -24f, Y - 0.6f, -15.8f, -17.5f, Y, -1.8f, 0.25f, 0.95f);// West strip south of NW stair
        addSolidBox(S, TextureManager.TEX_CONCRETE, 16.8f, Y - 0.6f, -26f, 24f, Y, -15.5f, 0.25f, 0.95f);   // NE corner north of East stair
        addSolidBox(S, TextureManager.TEX_CONCRETE, 21.5f, Y - 0.6f, -15.5f, 24f, Y, -1.8f, 0.25f, 0.95f);  // Far east edge
        addSolidBox(S, TextureManager.TEX_CONCRETE, -24f, Y - 0.6f, -26f, -22.5f, Y, -15.8f, 0.25f, 0.95f); // Far NW edge

        // Exterior yard perimeter walls (fence/concrete)
        addSolidBox(S, TextureManager.TEX_BRICK, -24.5f, Y, -26.5f, -23.5f, Y + 6.5f, 28.5f, 0.25f, 0.9f);
        addSolidBox(S, TextureManager.TEX_BRICK, 23.5f, Y, -26.5f, 24.5f, Y + 6.5f, 28.5f, 0.25f, 0.9f);
        addSolidBox(S, TextureManager.TEX_BRICK, -24.5f, Y, -26.5f, 24.5f, Y + 6.5f, -25.5f, 0.25f, 0.9f);
        addSolidBox(S, TextureManager.TEX_BRICK, -24.5f, Y, 27.5f, 24.5f, Y + 4.5f, 28.5f, 0.25f, 0.9f);

        // Iconic 3-story ZEPASA Front Facade wall at Z = 16 (Reference Photo 2: broken industrial windows, concrete pilasters, fire escapes!)
        addSolidBox(S, TextureManager.TEX_WINDOW_WALL, -23.5f, Y, 15.6f, -4.0f, Y + 6.4f, 16.4f, 0.22f, 0.96f);
        addSolidBox(S, TextureManager.TEX_WINDOW_WALL, 4.0f, Y, 15.6f, 23.5f, Y + 6.4f, 16.4f, 0.22f, 0.96f);
        // Upper exterior stories visible from front yard!
        addVisualBox(S, TextureManager.TEX_WINDOW_WALL, -23.5f, Y + 6.4f, 15.6f, 23.5f, Y + 17.5f, 16.4f, 0.20f, 0.92f);
        // Vertical concrete pilasters framing the facade
        for (float px = -22f; px <= 22.1f; px += 8.8f) {
            addVisualBox(S, TextureManager.TEX_CONCRETE, px - 0.55f, Y, 15.5f, px + 0.55f, Y + 17.8f, 16.75f, 0.25f, 0.95f);
        }
        // Exterior rusty iron fire-escape balconies on facade (Reference Photo 2!)
        for (float fy : new float[]{Y + 6.2f, Y + 11.4f}) {
            addVisualBox(S, TextureManager.TEX_RUST, -17.5f, fy, 16.4f, -11.5f, fy + 0.22f, 18.2f, 0.5f, 0.88f);
            addVisualBox(S, TextureManager.TEX_RUST, -17.5f, fy + 0.9f, 18.1f, -11.5f, fy + 1.05f, 18.25f, 0.5f, 0.85f);
            addVisualBox(S, TextureManager.TEX_RUST, 11.5f, fy, 16.4f, 17.5f, fy + 0.22f, 18.2f, 0.5f, 0.88f);
            addVisualBox(S, TextureManager.TEX_RUST, 11.5f, fy + 0.9f, 18.1f, 17.5f, fy + 1.05f, 18.25f, 0.5f, 0.85f);
        }
        // Entrance portico canopy + concrete pillars
        addSolidBox(S, TextureManager.TEX_CONCRETE, -4.6f, Y + 3.8f, 15.2f, 4.6f, Y + 5.0f, 18.4f, 0.25f, 0.95f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, -4.4f, Y, 17.6f, -3.7f, Y + 3.8f, 18.3f, 0.3f, 0.92f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, 3.7f, Y, 17.6f, 4.4f, Y + 3.8f, 18.3f, 0.3f, 0.92f);
        // Giant ZEPASA signage above entrance & upper facade
        builders[S][TextureManager.TEX_SIGN_ZEPASA].addSign(0f, Y + 9.2f, 16.82f, 10.5f, 3.4f, 0, 1.0f);
        builders[S][TextureManager.TEX_SIGN_ZEPASA].addSign(0f, Y + 3.2f, 15.2f, 3.8f, 1.8f, 1, 0.95f);

        // Detailed 3D Armored Extraction Van in the Front Yard (Z = 25.0)
        addSolidBox(S, TextureManager.TEX_RUST, -3.2f, Y + 0.45f, 24.4f, 1.6f, Y + 2.45f, 26.8f, 0.4f, 0.95f); // cargo body
        addSolidBox(S, TextureManager.TEX_RUST, 1.6f, Y + 0.45f, 24.5f, 3.3f, Y + 1.65f, 26.7f, 0.4f, 0.92f);  // front hood
        addSolidBox(S, TextureManager.TEX_CONCRETE, 1.4f, Y + 1.60f, 24.6f, 2.3f, Y + 2.32f, 26.6f, 0.5f, 0.72f); // windshield cab
        // 4 Van wheels
        for (float wx : new float[]{-2.2f, 2.3f}) {
            for (float wz : new float[]{24.35f, 26.85f}) {
                builders[S][TextureManager.TEX_SUBSOIL].addCylinderY(wx, Y, wz, 0.45f, 0.32f, 8, 0.45f);
            }
        }
        builders[S][TextureManager.TEX_SIGN_ZEPASA].addSign(-0.8f, Y + 1.55f, 24.34f, 2.4f, 1.1f, 1, 1.0f);

        // Detailed 3D Rusted Abandoned Cars in yard (body, cabin, raised open hood, 4 wheels — Reference Photo 2!)
        float[][] carPos = {{-13.5f, 21.0f}, {13.0f, 21.5f}};
        for (float[] cp : carPos) {
            float cx = cp[0], cz = cp[1];
            addSolidBox(S, TextureManager.TEX_RUST, cx - 2.3f, Y + 0.35f, cz - 1.0f, cx + 2.3f, Y + 1.15f, cz + 1.0f, 0.45f, 0.88f);
            addSolidBox(S, TextureManager.TEX_RUST, cx - 1.0f, Y + 1.15f, cz - 0.88f, cx + 1.1f, Y + 1.85f, cz + 0.88f, 0.5f, 0.92f);
            // Open engine hood angled up on one car
            addVisualBox(S, TextureManager.TEX_RUST, cx - 2.2f, Y + 1.15f, cz - 0.85f, cx - 1.0f, Y + 1.95f, cz - 0.75f, 0.5f, 0.90f);
            for (float wx : new float[]{cx - 1.45f, cx + 1.45f}) {
                for (float wz : new float[]{cz - 1.05f, cz + 1.05f}) {
                    builders[S][TextureManager.TEX_SUBSOIL].addCylinderY(wx, Y, wz, 0.36f, 0.25f, 7, 0.42f);
                }
            }
        }

        // Exposed industrial ceiling beams inside Ground Lobby
        for (float bz = -20f; bz <= 12f; bz += 8f) {
            addVisualBox(S, TextureManager.TEX_RUST, -23.5f, Y + 5.7f, bz - 0.35f, 23.5f, Y + 6.4f, bz + 0.35f, 0.3f, 0.72f);
        }

        // Ground interior columns & partition walls creating stealth patrol lanes
        float[] colX = {-12f, 0f, 12f};
        float[] colZ = {-12f, 0f, 8f};
        for (float cx : colX) {
            for (float cz : colZ) {
                if (cx == 0f && cz == 0f) continue; // open central atrium under fragile upper slabs!
                addSolidBox(S, TextureManager.TEX_CONCRETE, cx - 0.7f, Y, cz - 0.7f, cx + 0.7f, Y + 6.4f, cz + 0.7f, 0.35f, 0.88f);
            }
        }
        // Equipment Locker Room walls (South-West inside: X = -23.5..-13, Z = 8..15.5, open doorway at X=-13, Z=10..12.5)
        addSolidBox(S, TextureManager.TEX_CONCRETE, -13.3f, Y, 8.0f, -12.7f, Y + 4.5f, 10.0f, 0.3f, 0.9f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, -13.3f, Y, 12.6f, -12.7f, Y + 4.5f, 15.6f, 0.3f, 0.9f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, -23.5f, Y, 7.7f, -12.7f, Y + 4.5f, 8.3f, 0.3f, 0.9f);
        // Equipment table inside locker room
        addSolidBox(S, TextureManager.TEX_RUST, -21.5f, Y, 12.5f, -15.5f, Y + 0.95f, 14.3f, 0.5f, 0.9f);

        // Cover crates & security reception desk (hide from Police flashlight beams!)
        addSolidBox(S, TextureManager.TEX_CONCRETE, -4.5f, Y, 5.5f, 4.5f, Y + 1.15f, 6.8f, 0.4f, 0.9f);
        addSolidBox(S, TextureManager.TEX_RUST, 7.0f, Y, 1.5f, 9.5f, Y + 1.8f, 4.2f, 0.5f, 0.88f);
        addSolidBox(S, TextureManager.TEX_RUST, -9.5f, Y, -5.5f, -6.5f, Y + 1.7f, -2.5f, 0.5f, 0.88f);
        addSolidBox(S, TextureManager.TEX_RUST, 5.5f, Y, -15.5f, 9.5f, Y + 1.9f, -13.0f, 0.5f, 0.88f);

        // Overgrown Tall Grass / Weed patches on Ground Floor (visual + loud rustling mechanic!)
        float[][] grassCoords = {
                {-7.5f, 11.5f, 3.2f}, {7.5f, 11.5f, 3.2f},
                {-2.0f, 1.5f, 3.4f}, {4.5f, -4.0f, 3.0f},
                {-15.0f, -1.0f, 2.8f}, {13.5f, 6.0f, 2.8f},
                {-6.0f, -16.5f, 3.4f}, {1.5f, -18.5f, 3.2f},
                {-9.0f, 21.0f, 3.5f}, {8.0f, 21.0f, 3.5f}
        };
        for (float[] g : grassCoords) {
            grassPatches.add(new GrassPatch(g[0], Y, g[1], g[2]));
            for (int k = 0; k < 7; k++) {
                float ang = k * 0.9f + g[0];
                float rad = (k % 3) * (g[2] * 0.30f);
                float gx = g[0] + (float) Math.cos(ang) * rad;
                float gz = g[1] + (float) Math.sin(ang) * rad;
                builders[S][TextureManager.TEX_GRASS].addGrassTuft(gx, Y, gz, 1.5f, 1.25f + (k % 2) * 0.35f, 0.95f);
            }
        }

        // Ground ceiling (leaving open shafts where Upper fragile slabs sit above!)
        // Solid ceiling borders around central atrium (-8..8, -10..4)
        addVisualBox(S, TextureManager.TEX_CONCRETE, -24, Y + 6.4f, -26, -8, Y + 6.95f, 16, 0.25f, 0.72f);
        addVisualBox(S, TextureManager.TEX_CONCRETE, 8, Y + 6.4f, -26, 24, Y + 6.95f, 16, 0.25f, 0.72f);
        addVisualBox(S, TextureManager.TEX_CONCRETE, -8, Y + 6.4f, 4, 8, Y + 6.95f, 16, 0.25f, 0.72f);
        addVisualBox(S, TextureManager.TEX_CONCRETE, -8, Y + 6.4f, -26, 8, Y + 6.95f, -10, 0.25f, 0.72f);

        // Red emergency lights marking the East Subsolo staircase and NW Service hatch
        staticLights.add(new PointLight(18.5f, Y + 3.2f, -3.5f, 1.5f, 0.2f, 0.15f, S, false));
        staticLights.add(new PointLight(-19.0f, Y + 3.2f, -19.0f, 1.4f, 0.22f, 0.15f, S, false));
        // Daylight window warm bounce near entrance
        staticLights.add(new PointLight(0f, Y + 4.2f, 14.5f, 1.1f, 1.15f, 1.05f, S, false));
        // Locker room work light
        staticLights.add(new PointLight(-18.0f, Y + 3.6f, 12.0f, 0.9f, 0.85f, 0.65f, S, false));
    }

    private void buildUpperSector() {
        final int S = SECTOR_UPPER;
        final float Y = Y_UPPER;

        // Outer industrial walls of Upper Floor
        addSolidBox(S, TextureManager.TEX_BRICK, -24.5f, Y, -26.5f, -23.5f, Y + 6.0f, 16.5f, 0.25f, 0.85f);
        addSolidBox(S, TextureManager.TEX_BRICK, 23.5f, Y, -26.5f, 24.5f, Y + 6.0f, 16.5f, 0.25f, 0.85f);
        addSolidBox(S, TextureManager.TEX_BRICK, -24.5f, Y, -26.5f, 24.5f, Y + 6.0f, -25.5f, 0.25f, 0.85f);
        addSolidBox(S, TextureManager.TEX_BRICK, -24.5f, Y, 15.5f, 24.5f, Y + 6.0f, 16.5f, 0.25f, 0.85f);
        // Ceiling
        addVisualBox(S, TextureManager.TEX_CONCRETE, -24, Y + 5.8f, -26, 24, Y + 6.3f, 16, 0.25f, 0.65f);

        // Solid floor perimeter (leaving Central Atrium X=-8..8, Z=-10..4 for FRAGILE SLABS,
        // and West L-Staircase opening X=-21.5..-8.3, Z=-15.5..-1.8 completely clear!)
        addSolidBox(S, TextureManager.TEX_CONCRETE, -24, Y - 0.55f, 4, 24, Y, 16, 0.25f, 0.85f);       // South wing (Watches)
        addSolidBox(S, TextureManager.TEX_CONCRETE, -24, Y - 0.55f, -26, 24, Y, -15.5f, 0.25f, 0.85f); // Far North wing (N2)
        addSolidBox(S, TextureManager.TEX_CONCRETE, -8.3f, Y - 0.55f, -15.5f, 24, Y, -10, 0.25f, 0.85f); // Center-East North landing
        addSolidBox(S, TextureManager.TEX_CONCRETE, -24, Y - 0.55f, -15.5f, -21.5f, Y, 4, 0.25f, 0.85f); // Far West ledge
        addSolidBox(S, TextureManager.TEX_CONCRETE, -16.8f, Y - 0.55f, -10, -8, Y, 4, 0.25f, 0.85f);   // West corridor beside atrium
        addSolidBox(S, TextureManager.TEX_CONCRETE, -21.5f, Y - 0.55f, -1.8f, -16.8f, Y, 4, 0.25f, 0.85f); // SW side of stair
        addSolidBox(S, TextureManager.TEX_CONCRETE, 8, Y - 0.55f, -10, 24, Y, 4, 0.25f, 0.85f);        // East wing (Supercomputers)
        // Solid narrow steel walkways between fragile slabs so players can route carefully
        addSolidBox(S, TextureManager.TEX_RUST, -8, Y - 0.45f, -3.5f, 8, Y, -2.5f, 0.4f, 0.8f);
        addSolidBox(S, TextureManager.TEX_RUST, -0.5f, Y - 0.45f, -10, 0.5f, Y, 4, 0.4f, 0.8f);

        // 8 FRAGILE FLOOR SLABS over the central atrium (drop straight to Ground Floor Y=0 on collapse!)
        float[][] slabDefs = {
                {-7.8f, -0.6f, -9.8f, -3.6f, 20f, 1f}, // Near N2 (weakened!)
                {0.6f, 7.8f, -9.8f, -3.6f, 20f, 1f},   // Near N2 (weakened!)
                {-7.8f, -0.6f, -2.4f, 3.8f, 22f, 0f},
                {0.6f, 7.8f, -2.4f, 3.8f, 22f, 0f},
                // Additional side fragile grating bridges in North N2 corridor & East Tech
                {-15.5f, -10.5f, -22.5f, -17.5f, 18f, 1f},
                {10.5f, 15.5f, -22.5f, -17.5f, 18f, 1f},
                {-15.5f, -10.5f, 6.5f, 11.5f, 24f, 0f},
                {10.5f, 15.5f, 6.5f, 11.5f, 24f, 0f}
        };
        for (int i = 0; i < slabDefs.length; i++) {
            float[] sd = slabDefs[i];
            FragileSlab slab = new FragileSlab(i, sd[0], sd[1], sd[2], sd[3], Y, sd[4], sd[5] > 0.5f);
            slab.floorCollider = new Math3D.AABB(sd[0], Y - 0.45f, sd[2], sd[1], Y, sd[3], S);
            colliders.add(slab.floorCollider);
            fragileSlabs.add(slab);
        }

        // === DIVISION 1: DIVISÃO DE RELÓGIOS (South Wing, Z = 5..15) ===
        builders[S][TextureManager.TEX_SIGN_ZEPASA].addSign(-10f, Y + 3.4f, 15.3f, 4.2f, 1.8f, 1, 0.95f);
        // Assembly benches & Gold Watch Safes
        addSolidBox(S, TextureManager.TEX_RUST, -19f, Y, 10f, -14f, Y + 1.0f, 12f, 0.5f, 0.9f);
        addSolidBox(S, TextureManager.TEX_RUST, -6f, Y, 10f, 1f, Y + 1.0f, 12f, 0.5f, 0.9f);
        // Safes (golden metallic vault boxes)
        addSolidBox(S, TextureManager.TEX_RUST, -22f, Y, 13f, -20f, Y + 2.0f, 15f, 0.6f, 0.95f);
        addSolidBox(S, TextureManager.TEX_RUST, 16f, Y, 12.5f, 18.5f, Y + 2.0f, 15f, 0.6f, 0.95f);

        // === DIVISION 2: DIVISÃO DE GÁS NITROGÊNIO (North Wing, Z = -25..-11) ===
        builders[S][TextureManager.TEX_SIGN_LAB].addSign(0f, Y + 3.6f, -25.2f, 4.4f, 2.0f, 0, 0.95f);
        // Giant frosted N2 storage cylinders & overhead burst pipes
        builders[S][TextureManager.TEX_FROST].addCylinderY(-6f, Y, -22f, 1.6f, 4.8f, 8, 1.0f);
        colliders.add(new Math3D.AABB(-7.6f, Y, -23.6f, -4.4f, Y + 4.8f, -20.4f, S));
        builders[S][TextureManager.TEX_FROST].addCylinderY(6f, Y, -22f, 1.6f, 4.8f, 8, 1.0f);
        colliders.add(new Math3D.AABB(4.4f, Y, -23.6f, 7.6f, Y + 4.8f, -20.4f, S));
        // Overhead frosted pipes spraying N2 (inspired by Reference Photo 3!)
        builders[S][TextureManager.TEX_FROST].addPipeX(-20f, 20f, Y + 4.2f, -16f, 0.35f, 6, 1.0f);
        builders[S][TextureManager.TEX_FROST].addPipeX(-16f, 16f, Y + 3.8f, -12f, 0.28f, 6, 1.0f);

        // N2 Liquid Freezing Mist Zones (cold damage, weakens fragile slabs, slows/paralyzes snakes!)
        gasZones.add(new GasZone(GasZone.TYPE_N2, -6f, Y, -16f, 4.5f, 3.0f, S));
        gasZones.add(new GasZone(GasZone.TYPE_N2, 6f, Y, -16f, 4.5f, 3.0f, S));
        gasZones.add(new GasZone(GasZone.TYPE_N2, 0f, Y, -12.5f, 3.8f, 2.6f, S));

        // === DIVISION 3: DIVISÃO DE SUPERCOMPUTADORES (East Wing, X = 10..23, Z = -10..10) ===
        // Rusted Server Racks (like Reference Photo 3!) + Climbable Crates to escape floor CO2!
        float[][] racks = {{12f, -6f}, {12f, 0f}, {18f, -6f}, {18f, 0f}, {18f, 6f}};
        for (float[] rk : racks) {
            builders[S][TextureManager.TEX_COMPUTER].addBoxExactUV(rk[0] - 0.9f, Y, rk[1] - 0.7f, rk[0] + 0.9f, Y + 2.8f, rk[1] + 0.7f, 0.92f);
            colliders.add(new Math3D.AABB(rk[0] - 0.9f, Y, rk[1] - 0.7f, rk[0] + 0.9f, Y + 2.8f, rk[1] + 0.7f, S));
        }
        // Climbable safety crates inside CO2 zones (jumping/standing on them lifts player above CO2!)
        addSolidBox(S, TextureManager.TEX_RUST, 14.5f, Y, -3.5f, 16.5f, Y + 1.05f, -1.5f, 0.5f, 0.92f);
        addSolidBox(S, TextureManager.TEX_RUST, 14.5f, Y, 3.0f, 16.5f, Y + 1.05f, 5.0f, 0.5f, 0.92f);
        addSolidBox(S, TextureManager.TEX_RUST, -12.5f, Y, 4.5f, -10.5f, Y + 1.05f, 6.5f, 0.5f, 0.92f);

        // CO2 Leak Zones (INVISIBLE, heavier than air: accumulates from floor up to Y + 1.25m!)
        gasZones.add(new GasZone(GasZone.TYPE_CO2, 15.5f, Y, -2.5f, 6.5f, 1.30f, S));
        gasZones.add(new GasZone(GasZone.TYPE_CO2, 15.5f, Y, 4.5f, 5.5f, 1.30f, S));
        gasZones.add(new GasZone(GasZone.TYPE_CO2, -11.5f, Y, 5.5f, 4.8f, 1.30f, S));

        // Open Snake Terrariums (lore prop!)
        addSolidBox(S, TextureManager.TEX_RUST, -19f, Y, -18f, -16f, Y + 1.2f, -15f, 0.5f, 0.85f);
        addSolidBox(S, TextureManager.TEX_RUST, 19f, Y, -18f, 22f, Y + 1.2f, -15f, 0.5f, 0.85f);

        // Preserved Computer Terminals on Upper Floor
        terminals.add(new ComputerTerminal(0, 14.2f, Y, -6.0f, S, 0));
        terminals.add(new ComputerTerminal(1, 14.2f, Y, 0.0f, S, 2));
        terminals.add(new ComputerTerminal(2, -14.0f, Y, -13.0f, S, 3));

        // Upper Floor Lighting (cold pale blue in N2, dim amber in Watches/Computers)
        staticLights.add(new PointLight(0f, Y + 4.5f, -17f, 0.55f, 0.85f, 1.25f, S, true));
        staticLights.add(new PointLight(15f, Y + 4.0f, -2f, 0.65f, 0.95f, 0.65f, S, true));
        staticLights.add(new PointLight(-12f, Y + 4.0f, 11f, 0.95f, 0.72f, 0.42f, S, true));
    }

    private void buildSubsoilSector() {
        final int S = SECTOR_SUBSOIL;
        final float Y = Y_SUBSOIL;

        // Outer corroded concrete cavern walls
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -24.5f, Y_FOSSIL_PIT - 1f, -26.5f, -23.5f, Y + 6.0f, 22.5f, 0.25f, 0.75f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, 23.5f, Y_FOSSIL_PIT - 1f, -26.5f, 24.5f, Y + 6.0f, 22.5f, 0.25f, 0.75f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -24.5f, Y_FOSSIL_PIT - 1f, -26.5f, 24.5f, Y + 6.0f, -25.5f, 0.25f, 0.75f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -24.5f, Y_FOSSIL_PIT - 1f, 21.5f, 24.5f, Y + 6.0f, 22.5f, 0.25f, 0.75f);
        // Dark dripping ceiling
        addVisualBox(S, TextureManager.TEX_SUBSOIL, -24, Y + 5.6f, -26, 24, Y + 6.2f, 22, 0.25f, 0.55f);

        // === DRY WALKABLE LEDGES AROUND SUBSOIL ===
        // North arrival platform (connects both Main East Staircase & Alternate NW Service Staircase!)
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -24, Y - 0.6f, -26, 24, Y, -8, 0.25f, 0.78f);
        // West walkway along Água-Cimento
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -24, Y - 0.6f, -8, -11, Y, 12, 0.25f, 0.78f);
        // South Dry Lab Deck ("LABORATÓRIO" entrance & Vacuum Chambers, stopping at Z=13.5 for Fossil Pit ramp)
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -24, Y - 0.6f, 8, 8, Y, 13.5f, 0.25f, 0.78f);
        // Technical Computer Room (North-West dry niche)
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -16, Y, -17, -15.4f, Y + 5.2f, -10, 0.3f, 0.75f);

        // === 1. INUNDAÇÃO "ÁGUA-CIMENTO" (Central Subsoil Basin: X = -11..7, Z = -8..8) ===
        // 100% OPAQUE flat grey plane (NOTHING rendered underneath — zero transparency/refraction!)
        cementWaterBuilder.addPlaneY(-11.2f, -8.2f, 7.2f, 8.2f, Y - 0.12f, 0.32f, 0.85f, false);
        waterPools.add(new WaterPool(WaterPool.KIND_CEMENT, -11f, 7f, -8f, 8f, Y - 0.12f, 2.3f));
        // Shallow walkable rim ledges just below sludge surface (so rim is slow/splashy, deep center sinks!)
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -11f, Y - 1.1f, -8f, -8.7f, Y - 0.45f, 8f, 0.3f, 0.6f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, 4.7f, Y - 1.1f, -8f, 7f, Y - 0.45f, 8f, 0.3f, 0.6f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -8.7f, Y - 1.1f, -8f, 4.7f, Y - 0.45f, -5.7f, 0.3f, 0.6f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -8.7f, Y - 1.1f, 5.7f, 4.7f, Y - 0.45f, 8f, 0.3f, 0.6f);
        // Half-submerged rusty barrels & pipes (subtle visual tell of Água-Cimento, like Reference Photo 1!)
        builders[S][TextureManager.TEX_RUST].addPipeX(-7.5f, -5.6f, Y - 0.10f, -2.0f, 0.55f, 7, 0.85f);
        builders[S][TextureManager.TEX_RUST].addPipeX(-2.5f, -0.5f, Y - 0.18f, 2.8f, 0.55f, 7, 0.85f);
        builders[S][TextureManager.TEX_RUST].addPipeX(1.5f, 4.2f, Y - 0.05f, -3.5f, 0.22f, 6, 0.85f);
        // Narrow concrete island / stepping pillar in middle of Água-Cimento
        addSolidBox(S, TextureManager.TEX_CONCRETE, -3.5f, Y - 0.5f, -1.5f, -0.5f, Y + 0.05f, 1.5f, 0.4f, 0.85f);

        // === 2. LAGOS QUÍMICOS (East Wing: X = 7..23.5, Z = -8..14) ===
        chemLakeBuilder.addPlaneY(7.0f, -8.2f, 23.6f, 14.2f, Y - 0.22f, 0.30f, 0.95f, false);
        waterPools.add(new WaterPool(WaterPool.KIND_CHEMICAL, 7.2f, 23.4f, -8f, 14f, Y - 0.22f, 1.4f));
        // Narrow jumping catwalks, steel beams & rusted machine husks spanning the Chemical Lake!
        addSolidBox(S, TextureManager.TEX_RUST, 9.5f, Y - 0.2f, -7.8f, 11.4f, Y + 0.12f, -3.5f, 0.5f, 0.9f);
        addSolidBox(S, TextureManager.TEX_RUST, 12.2f, Y - 0.2f, -2.2f, 14.4f, Y + 0.18f, 1.8f, 0.5f, 0.9f);
        addSolidBox(S, TextureManager.TEX_RUST, 15.2f, Y - 0.2f, 3.0f, 17.6f, Y + 0.15f, 6.8f, 0.5f, 0.9f);
        addSolidBox(S, TextureManager.TEX_RUST, 12.0f, Y - 0.2f, 8.2f, 16.0f, Y + 0.15f, 10.6f, 0.5f, 0.9f);
        addSolidBox(S, TextureManager.TEX_RUST, 18.8f, Y - 0.2f, 8.0f, 22.5f, Y + 0.15f, 12.5f, 0.5f, 0.9f); // Vault island!
        // Half-submerged chemical drums
        builders[S][TextureManager.TEX_RUST].addPipeX(15.5f, 17.5f, Y - 0.12f, -4.5f, 0.52f, 7, 0.8f);
        builders[S][TextureManager.TEX_RUST].addPipeX(8.5f, 10.2f, Y - 0.12f, 5.2f, 0.52f, 7, 0.8f);

        // === 3. "LABORATÓRIO" CÂMARAS A VÁCUO (West/South-West Subsoil: X = -23.5..-11, Z = 0..12) ===
        // Rusty wall with iconic "LABORATÓRIO" plaque + rusty bolted iron door frame + hanging cage lamp (Reference Photo 1!)
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -11.6f, Y, -2f, -11.0f, Y + 5.2f, 2.5f, 0.3f, 0.82f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -11.6f, Y, 5.2f, -11.0f, Y + 5.2f, 9.0f, 0.3f, 0.82f);
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -11.6f, Y + 3.2f, 2.5f, -11.0f, Y + 5.2f, 5.2f, 0.3f, 0.82f);
        // Heavy iron doorway frame & ajar rusted iron door leaf
        addVisualBox(S, TextureManager.TEX_RUST, -11.7f, Y, 2.45f, -10.9f, Y + 3.2f, 2.65f, 0.5f, 0.88f);
        addVisualBox(S, TextureManager.TEX_RUST, -11.7f, Y, 5.05f, -10.9f, Y + 3.2f, 5.25f, 0.5f, 0.88f);
        addVisualBox(S, TextureManager.TEX_RUST, -11.7f, Y + 3.05f, 2.45f, -10.9f, Y + 3.25f, 5.25f, 0.5f, 0.88f);
        addVisualBox(S, TextureManager.TEX_RUST, -12.9f, Y, 2.55f, -11.3f, Y + 3.05f, 2.75f, 0.45f, 0.90f); // swung-open rusty door
        // Hanging cage lamp rod & metal cage right over "LABORATÓRIO" door
        builders[S][TextureManager.TEX_RUST].addCylinderY(-9.6f, Y + 3.9f, 3.85f, 0.04f, 1.7f, 6, 0.8f);
        builders[S][TextureManager.TEX_GOLD].addCylinderY(-9.6f, Y + 3.55f, 3.85f, 0.16f, 0.35f, 8, 1.45f);
        builders[S][TextureManager.TEX_SIGN_LAB].addSign(-10.92f, Y + 4.15f, 3.85f, 3.0f, 1.35f, 2, 1.0f);
        // Overhead corroded industrial pipes running across Subsoil ceiling
        builders[S][TextureManager.TEX_RUST].addPipeX(-22f, 22f, Y + 4.7f, -4f, 0.24f, 7, 0.82f);
        builders[S][TextureManager.TEX_RUST].addPipeX(-22f, 22f, Y + 4.9f, 6f, 0.20f, 7, 0.82f);
        // Hanging Lab Cage Lamp light right above "LABORATÓRIO" door (Reference Photo 1!)
        staticLights.add(new PointLight(-9.5f, Y + 3.6f, 3.85f, 1.55f, 1.05f, 0.48f, S, true));

        // 2 Sealed Vacuum Chambers inside Lab (holding Cores IDs 40 and 41)
        vacuumChambers.add(new VacuumChamber(0, -19.5f, Y, 3.0f, 40));
        vacuumChambers.add(new VacuumChamber(1, -19.5f, Y, 8.5f, 41));

        // === 4. FOSSO DOS FÓSSEIS RAROS (Deepest Subsoil Pit: Z = 14..21.5, Y = -9.5) ===
        addSolidBox(S, TextureManager.TEX_SUBSOIL, -24, Y_FOSSIL_PIT - 0.6f, 14, 24, Y_FOSSIL_PIT, 22, 0.25f, 0.72f);
        // Ramp from South Lab Deck (Y=-7.0 at Z=13.5) down to Fossil Pit (Y=-9.5 at Z=17.5)
        builders[S][TextureManager.TEX_CONCRETE].addRampZ(-4.0f, 0.0f, Y, 13.5f, Y_FOSSIL_PIT, 17.5f, 0.4f, 0.82f);
        ramps.add(new Ramp(-4.2f, 0.2f, 13.3f, 17.7f, Y, Y_FOSSIL_PIT, true, S));
        // Fossil display pedestals in deep pit
        addSolidBox(S, TextureManager.TEX_CONCRETE, -12.0f, Y_FOSSIL_PIT, 18.0f, -9.0f, Y_FOSSIL_PIT + 0.85f, 20.5f, 0.5f, 0.85f);
        addSolidBox(S, TextureManager.TEX_CONCRETE, 7.0f, Y_FOSSIL_PIT, 18.0f, 10.0f, Y_FOSSIL_PIT + 0.85f, 20.5f, 0.5f, 0.85f);

        // === 5. INFILTRAÇÃO (Ceiling Drips — sparks & computer water damage!) ===
        dripZones.add(new DripZone(-13.5f, Y + 5.5f, Y, -13.0f, false)); // Right above a preserved computer!
        dripZones.add(new DripZone(2.5f, Y + 5.5f, Y, -14.0f, true));    // Over electric panel -> sparks!
        dripZones.add(new DripZone(-15.5f, Y + 5.5f, Y, 5.5f, true));    // Lab electric panel -> sparks!
        dripZones.add(new DripZone(-2.0f, Y + 5.5f, Y, 11.0f, false));   // South deck infiltration

        // === 6. DESABAMENTOS (Subsoil Collapses — zone 0 blocks Main East Staircase!) ===
        CollapseZone mainStairCollapse = new CollapseZone(0, 12.5f, Y, -12.0f, 3.2f, true);
        mainStairCollapse.blockerCollider = new Math3D.AABB(10.0f, Y, -14.5f, 15.0f, Y + 4.5f, -9.5f, S);
        mainStairCollapse.blockerCollider.active = false;
        colliders.add(mainStairCollapse.blockerCollider);
        collapseZones.add(mainStairCollapse);

        CollapseZone tunnelCollapse = new CollapseZone(1, -13.0f, Y, -3.5f, 2.8f, false);
        tunnelCollapse.blockerCollider = new Math3D.AABB(-14.5f, Y, -5.0f, -11.5f, Y + 3.2f, -2.0f, S);
        tunnelCollapse.blockerCollider.active = false;
        colliders.add(tunnelCollapse.blockerCollider);
        collapseZones.add(tunnelCollapse);

        // Subsoil Preserved Computer Terminals (including the iconic "Dinheiro. Fama. História." log!)
        terminals.add(new ComputerTerminal(3, -13.5f, Y, -13.0f, S, 1)); // Under drip zone!
        terminals.add(new ComputerTerminal(4, -14.0f, Y, 10.5f, S, 4));
        terminals.add(new ComputerTerminal(5, 4.0f, Y_FOSSIL_PIT, 19.2f, S, 5));

        // Subsoil Emergency Red Lights marking staircases + deep radioactive green glow in Fossil Pit
        staticLights.add(new PointLight(10.5f, Y + 3.2f, -12.0f, 1.6f, 0.18f, 0.14f, S, true));  // Main East Stair
        staticLights.add(new PointLight(-19.0f, Y + 3.2f, -18.5f, 1.6f, 0.20f, 0.14f, S, false)); // Alternate NW Stair
        staticLights.add(new PointLight(-2.0f, Y_FOSSIL_PIT + 3.0f, 19.0f, 0.45f, 1.15f, 0.35f, S, true));
    }

    private void buildStaircases() {
        // === 1. L-SHAPED STAIRCASE UP: TÉRREO (Y=0) -> SUPERIORES (Y=7) (West Wing) ===
        // Flight A: X = -21..-17, Z = -2 -> -11 (Y = 0 -> 3.5)
        builders[SECTOR_GROUND][TextureManager.TEX_RUST].addRampZ(-21f, -17f, Y_GROUND, -2f, 3.5f, -11f, 0.35f, 0.9f);
        builders[SECTOR_UPPER][TextureManager.TEX_RUST].addRampZ(-21f, -17f, Y_GROUND, -2f, 3.5f, -11f, 0.35f, 0.9f);
        ramps.add(new Ramp(-21.2f, -16.8f, -11.2f, -1.8f, 3.5f, Y_GROUND, true, -1));
        // Mid landing at Y = 3.5 (X = -21..-16.5, Z = -15..-11)
        addSolidBox(SECTOR_GROUND, TextureManager.TEX_CONCRETE, -21.2f, 3.1f, -15.2f, -16.5f, 3.5f, -11.0f, 0.4f, 0.85f);
        addVisualBox(SECTOR_UPPER, TextureManager.TEX_CONCRETE, -21.2f, 3.1f, -15.2f, -16.5f, 3.5f, -11.0f, 0.4f, 0.85f);
        // Flight B (turns East for L-shape!): X = -16.5 -> -8.5, Z = -15..-11 (Y = 3.5 -> 7.0)
        // Build via sloped box steps + exact ramp collider
        for (int st = 0; st < 8; st++) {
            float sx0 = -16.5f + st * 1.0f;
            float sy1 = 3.5f + (st + 1) * (3.5f / 8f);
            addVisualBox(SECTOR_GROUND, TextureManager.TEX_RUST, sx0, sy1 - 0.35f, -15f, sx0 + 1.05f, sy1, -11f, 0.5f, 0.88f);
            addVisualBox(SECTOR_UPPER, TextureManager.TEX_RUST, sx0, sy1 - 0.35f, -15f, sx0 + 1.05f, sy1, -11f, 0.5f, 0.88f);
        }
        ramps.add(new Ramp(-16.7f, -8.3f, -15.2f, -10.8f, 3.5f, Y_UPPER, false, -1));

        // === 2. L-SHAPED STAIRCASE DOWN (MAIN): TÉRREO (Y=0) -> SUBSOLO (Y=-7) (East Wing) ===
        // Flight A: X = 17..21, Z = -2 -> -11 (Y = 0 -> -3.5)
        builders[SECTOR_GROUND][TextureManager.TEX_SUBSOIL].addRampZ(17f, 21f, Y_GROUND, -2f, -3.5f, -11f, 0.35f, 0.85f);
        builders[SECTOR_SUBSOIL][TextureManager.TEX_SUBSOIL].addRampZ(17f, 21f, Y_GROUND, -2f, -3.5f, -11f, 0.35f, 0.85f);
        ramps.add(new Ramp(16.8f, 21.2f, -11.2f, -1.8f, -3.5f, Y_GROUND, true, -1));
        // Mid landing at Y = -3.5 (X = 16.5..21.2, Z = -15..-11)
        addSolidBox(SECTOR_SUBSOIL, TextureManager.TEX_SUBSOIL, 16.5f, -3.9f, -15.2f, 21.2f, -3.5f, -11.0f, 0.4f, 0.8f);
        addVisualBox(SECTOR_GROUND, TextureManager.TEX_SUBSOIL, 16.5f, -3.9f, -15.2f, 21.2f, -3.5f, -11.0f, 0.4f, 0.8f);
        // Flight B (turns West for L-shape!): X = 16.5 -> 8.5, Z = -15..-11 (Y = -3.5 -> -7.0)
        for (int st = 0; st < 8; st++) {
            float sx1 = 16.5f - st * 1.0f;
            float sy1 = -3.5f - (st + 1) * (3.5f / 8f);
            addVisualBox(SECTOR_SUBSOIL, TextureManager.TEX_RUST, sx1 - 1.05f, sy1 - 0.35f, -15f, sx1, sy1, -11f, 0.5f, 0.82f);
            addVisualBox(SECTOR_GROUND, TextureManager.TEX_RUST, sx1 - 1.05f, sy1 - 0.35f, -15f, sx1, sy1, -11f, 0.5f, 0.82f);
        }
        ramps.add(new Ramp(8.3f, 16.7f, -15.2f, -10.8f, Y_SUBSOIL, -3.5f, false, -1));

        // === 3. ALTERNATE SERVICE STAIRCASE DOWN (North-West Escape Route, NEVER blocked!) ===
        // X = -22..-18, Z = -16 -> -25 (Y = 0 -> -7.0)
        builders[SECTOR_GROUND][TextureManager.TEX_RUST].addRampZ(-22f, -18f, Y_GROUND, -16f, Y_SUBSOIL, -25f, 0.35f, 0.85f);
        builders[SECTOR_SUBSOIL][TextureManager.TEX_RUST].addRampZ(-22f, -18f, Y_GROUND, -16f, Y_SUBSOIL, -25f, 0.35f, 0.85f);
        ramps.add(new Ramp(-22.2f, -17.8f, -25.2f, -15.8f, Y_SUBSOIL, Y_GROUND, true, -1));
    }

    private void buildCameras() {
        cctvCameras.add(new SecurityCamera("CAM-01 // TÉRREO - SAGUÃO E MATO", SECTOR_GROUND, -14f, Y_GROUND + 5.2f, 14f, -35f, -22f));
        cctvCameras.add(new SecurityCamera("CAM-02 // TÉRREO - PÁTIO / EXTRAÇÃO", SECTOR_GROUND, 14f, Y_GROUND + 5.0f, 18f, 145f, -20f));
        cctvCameras.add(new SecurityCamera("CAM-03 // TÉRREO - ESCADA SUBSOLO", SECTOR_GROUND, 12f, Y_GROUND + 4.8f, 4f, -145f, -22f));
        cctvCameras.add(new SecurityCamera("CAM-04 // SUPERIOR - LAJES FRÁGEIS", SECTOR_UPPER, -11f, Y_UPPER + 5.0f, 7f, -135f, -28f));
        cctvCameras.add(new SecurityCamera("CAM-05 // SUPERIOR - DIV. NITROGÊNIO", SECTOR_UPPER, 13f, Y_UPPER + 4.8f, -23f, 45f, -20f));
        cctvCameras.add(new SecurityCamera("CAM-06 // SUPERIOR - SUPERCOMPUTADORES", SECTOR_UPPER, 21f, Y_UPPER + 4.8f, 9f, 125f, -22f));
        cctvCameras.add(new SecurityCamera("CAM-07 // SUBSOLO - ÁGUA-CIMENTO", SECTOR_SUBSOIL, -13f, Y_SUBSOIL + 4.8f, -11f, -135f, -25f));
        cctvCameras.add(new SecurityCamera("CAM-08 // SUBSOLO - LABORATÓRIO/FÓSSEIS", SECTOR_SUBSOIL, -11f, Y_SUBSOIL + 4.6f, 12f, 55f, -22f));
    }

    /** Determine which vertical sector a Y coordinate belongs to. */
    public static int sectorFromY(float y) {
        if (y >= 4.2f) return SECTOR_UPPER;
        if (y <= -2.8f) return SECTOR_SUBSOIL;
        return SECTOR_GROUND;
    }

    public static String sectorName(int sector) {
        if (sector == SECTOR_UPPER) return "ANDARES SUPERIORES";
        if (sector == SECTOR_SUBSOIL) return "SUBSOLO";
        return "TÉRREO";
    }

    /**
     * Checks if there is an opaque wall/floor blocking line-of-sight between two points
     * (used by Police vision, Creature LOS, and Voice muffling behind walls!).
     */
    public boolean isOccluded(float x1, float y1, float z1, float x2, float y2, float z2) {
        float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < 0.25f) return false;
        dx /= dist; dy /= dist; dz /= dist;

        int s1 = sectorFromY(y1);
        int s2 = sectorFromY(y2);
        for (int i = 0; i < colliders.size(); i++) {
            Math3D.AABB b = colliders.get(i);
            if (!b.active) continue;
            if (b.sector != -1 && b.sector != s1 && b.sector != s2) continue;
            // Ignore thin floor slabs below feet when checking same-sector horizontal LOS
            if (s1 == s2 && (b.maxY - b.minY) < 0.8f && b.maxY <= Math.min(y1, y2) - 0.1f) continue;
            float hit = Math3D.rayAABB(x1, y1, z1, dx, dy, dz, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, dist - 0.25f);
            if (hit > 0.15f && hit < dist - 0.25f) return true;
        }
        return false;
    }
}
