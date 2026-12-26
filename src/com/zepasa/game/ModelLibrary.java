package com.zepasa.game;

/**
 * Procedural 3D Model Library for Projeto Zepasa.
 * Provides distinct, multi-part, recognizable low-poly 3D meshes (~80-250 tris each)
 * for every enemy, loot item, equipment piece, first-person viewmodel, vehicle, and fixture.
 */
public final class ModelLibrary {
    // Enemies & Characters
    public GpuMesh policeBody;
    public GpuMesh policeLeg;
    public GpuMesh snakeMesh;
    public GpuMesh creatureBody;
    public GpuMesh creatureLeg;
    public GpuMesh creatureEyes;
    public GpuMesh teammateBody;
    public GpuMesh teammateLeg;

    // Distinct 3D Loot & Equipment Models
    public GpuMesh lootSucata;       // Toolbox + wrench
    public GpuMesh lootIndustrial;   // Turbine gear manifold with flanges
    public GpuMesh lootGoldWatch;    // Ornate circular gold watch on velvet stand
    public GpuMesh lootComputer;     // Vintage CRT monitor + angled keyboard + tower
    public GpuMesh lootVacuumCore;   // Pressurized glowing cyan containment canister
    public GpuMesh lootFossil;       // Sculpted dinosaur skull & ribs in stone slab
    public GpuMesh eqFlashlight;     // Flared aluminum tactical torch (also FP viewmodel!)
    public GpuMesh eqGeiger;         // Yellow radiation meter + wand probe
    public GpuMesh eqFilter;         // Twin-cartridge respirator canister

    // Interactive World Fixtures
    public GpuMesh slabMesh;
    public GpuMesh vacuumChamberOuter;
    public GpuMesh computerTerminal;
    public GpuMesh boulderMesh;
    public GpuMesh coneMesh;
    public GpuMesh particleMesh;
    public GpuMesh skyDomeMesh;

    public void buildAll() {
        buildPolice();
        buildSnake();
        buildCreature();
        buildTeammate();
        buildLootModels();
        buildWorldFixtures();
        buildSkyDome();
    }

    private void buildPolice() {
        // Articulated torso, shoulders, tactical vest, utility belt, head, peaked officer cap, flashlight arm
        MeshBuilder mb = new MeshBuilder();
        // Pelvis & tactical utility belt
        mb.addBoxExactUV(-0.27f, 0.78f, -0.17f, 0.27f, 0.94f, 0.17f, 0.78f);
        // Armored vest torso
        mb.addBoxExactUV(-0.32f, 0.94f, -0.21f, 0.32f, 1.48f, 0.21f, 1.0f);
        // Shoulder pads
        mb.addBox(-0.44f, 1.32f, -0.16f, -0.30f, 1.50f, 0.16f, 1f, 0.92f);
        mb.addBox(0.30f, 1.32f, -0.16f, 0.44f, 1.50f, 0.16f, 1f, 0.92f);
        // Left arm hanging/guarding
        mb.addBox(-0.43f, 0.88f, -0.11f, -0.31f, 1.34f, 0.11f, 1f, 0.85f);
        // Right forearm aimed forward holding heavy tactical flashlight!
        mb.addBox(0.31f, 1.12f, -0.06f, 0.43f, 1.34f, 0.46f, 1f, 0.95f);
        mb.addCylinderY(0.37f, 1.16f, 0.50f, 0.06f, 0.18f, 6, 1.1f);
        // Neck & Head
        mb.addCylinderY(0f, 1.48f, 0f, 0.10f, 0.10f, 6, 0.88f);
        mb.addBox(-0.16f, 1.56f, -0.17f, 0.16f, 1.84f, 0.17f, 1f, 0.95f);
        // Peaked Police Cap + Visor brim
        mb.addBox(-0.19f, 1.82f, -0.19f, 0.19f, 1.94f, 0.19f, 1f, 0.85f);
        mb.addBox(-0.18f, 1.81f, 0.14f, 0.18f, 1.86f, 0.30f, 1f, 0.72f);
        policeBody = mb.build(TextureManager.TEX_POLICE);

        // Articulated leg + boot (pivots around hip Y=0.80)
        mb = new MeshBuilder();
        mb.addBox(-0.11f, -0.70f, -0.12f, 0.11f, 0.0f, 0.12f, 1f, 0.82f);
        mb.addBox(-0.12f, -0.80f, -0.13f, 0.12f, -0.68f, 0.21f, 1f, 0.65f); // heavy boot
        policeLeg = mb.build(TextureManager.TEX_POLICE);
    }

    private void buildSnake() {
        // S-curved segmented serpent with flared cobra hood & striking viper head
        MeshBuilder mb = new MeshBuilder();
        float[][] segs = {
                {-0.45f, 0.05f, -0.45f, 0.07f},
                {-0.22f, 0.06f, -0.38f, 0.09f},
                {0.05f, 0.07f, -0.25f, 0.11f},
                {0.25f, 0.08f, -0.05f, 0.12f},
                {0.15f, 0.10f, 0.18f, 0.12f},
                {-0.08f, 0.14f, 0.25f, 0.11f},
                {0.00f, 0.28f, 0.22f, 0.10f},
                {0.00f, 0.44f, 0.26f, 0.11f}
        };
        for (float[] s : segs) {
            float r = s[3];
            mb.addBox(s[0] - r, s[1] - r * 0.7f, s[2] - r, s[0] + r, s[1] + r * 0.7f, s[2] + r, 2f, 0.92f);
        }
        // Flared cobra hood
        mb.addBox(-0.24f, 0.34f, 0.16f, 0.24f, 0.56f, 0.28f, 1.5f, 1.05f);
        // Triangular viper snout & jaw
        mb.addBox(-0.13f, 0.48f, 0.22f, 0.13f, 0.62f, 0.54f, 1.5f, 1.12f);
        snakeMesh = mb.build(TextureManager.TEX_CREATURE);
    }

    private void buildCreature() {
        // Deformed Irradiated Dinosaur Boss: hunched spine, rib plates, curved tail, elongated skull, claws!
        MeshBuilder mb = new MeshBuilder();
        // Muscular hunched torso (3 angled segments)
        mb.addBox(-0.46f, 0.95f, -0.78f, 0.46f, 1.65f, -0.15f, 0.8f, 0.88f);
        mb.addBox(-0.54f, 1.08f, -0.22f, 0.54f, 1.98f, 0.62f, 0.8f, 1.0f);
        // Jagged dorsal bone spines & irradiated pustules along back
        for (int i = 0; i < 5; i++) {
            float z = -0.70f + i * 0.32f;
            float y = 1.62f + (i >= 2 ? 0.32f : i * 0.14f);
            mb.addBox(-0.10f, y, z - 0.08f, 0.10f, y + 0.34f, z + 0.08f, 1f, 1.2f);
        }
        // Long segmented counterbalancing dinosaur tail
        mb.addBox(-0.30f, 1.08f, -1.42f, 0.30f, 1.54f, -0.74f, 0.8f, 0.85f);
        mb.addBox(-0.20f, 1.16f, -2.05f, 0.20f, 1.46f, -1.38f, 0.8f, 0.80f);
        mb.addBox(-0.11f, 1.22f, -2.60f, 0.11f, 1.38f, -2.00f, 0.8f, 0.75f);
        // Thick muscular neck + elongated predatory skull + open lower jaw!
        mb.addBox(-0.28f, 1.50f, 0.50f, 0.28f, 2.08f, 1.02f, 0.8f, 0.98f);
        mb.addBox(-0.30f, 1.82f, 0.88f, 0.30f, 2.26f, 1.72f, 0.8f, 1.08f); // upper skull & snout
        mb.addBox(-0.24f, 1.52f, 0.90f, 0.24f, 1.72f, 1.64f, 0.8f, 0.92f); // lower open jaw
        // Hunched clawed predator forelimbs
        mb.addBox(-0.76f, 1.18f, 0.18f, -0.50f, 1.62f, 0.62f, 1f, 0.92f);
        mb.addBox(-0.74f, 0.92f, 0.44f, -0.54f, 1.24f, 0.92f, 1f, 1.0f);
        mb.addBox(0.50f, 1.18f, 0.18f, 0.76f, 1.62f, 0.62f, 1f, 0.92f);
        mb.addBox(0.54f, 0.92f, 0.44f, 0.74f, 1.24f, 0.92f, 1f, 1.0f);
        creatureBody = mb.build(TextureManager.TEX_CREATURE);

        // Digitigrade dinosaur hind leg + 3-toed talon foot (pivots around hip Y=1.08)
        mb = new MeshBuilder();
        mb.addBox(-0.20f, -0.45f, -0.22f, 0.20f, 0.08f, 0.24f, 0.8f, 0.92f);  // thigh
        mb.addBox(-0.14f, -0.95f, -0.28f, 0.14f, -0.38f, 0.06f, 0.8f, 0.85f); // shin
        mb.addBox(-0.22f, -1.08f, -0.14f, 0.22f, -0.92f, 0.36f, 0.8f, 0.78f); // clawed foot
        creatureLeg = mb.build(TextureManager.TEX_CREATURE);

        // Glowing radioactive green eyes + throat pustules (rendered additive unlit!)
        mb = new MeshBuilder();
        mb.addBox(-0.32f, 2.02f, 1.12f, -0.22f, 2.12f, 1.26f, 1f, 1f);
        mb.addBox(0.22f, 2.02f, 1.12f, 0.32f, 2.12f, 1.26f, 1f, 1f);
        mb.addBox(-0.14f, 1.98f, 0.25f, 0.14f, 2.12f, 0.50f, 1f, 1f);
        creatureEyes = mb.build(0);
    }

    private void buildTeammate() {
        MeshBuilder mb = new MeshBuilder();
        mb.addBoxExactUV(-0.28f, 0.82f, -0.18f, 0.28f, 1.48f, 0.18f, 0.95f); // tactical jacket
        mb.addBox(-0.40f, 0.92f, -0.11f, -0.28f, 1.44f, 0.11f, 1f, 0.88f);   // left arm
        mb.addBox(0.28f, 1.05f, -0.06f, 0.40f, 1.44f, 0.38f, 1f, 0.92f);     // right torch arm
        mb.addBox(-0.16f, 1.50f, -0.16f, 0.16f, 1.82f, 0.16f, 1f, 0.95f);    // masked head
        // Large thief loot backpack with straps
        mb.addBox(-0.24f, 0.88f, -0.44f, 0.24f, 1.46f, -0.18f, 1f, 0.85f);
        teammateBody = mb.build(TextureManager.TEX_RUST);

        mb = new MeshBuilder();
        mb.addBox(-0.10f, -0.82f, -0.11f, 0.10f, 0.0f, 0.11f, 1f, 0.82f);
        teammateLeg = mb.build(TextureManager.TEX_SUBSOIL);
    }

    private void buildLootModels() {
        MeshBuilder mb;

        // 1. Sucata / Ferramentas: Industrial Toolbox with handle & latch
        mb = new MeshBuilder();
        mb.addBoxExactUV(-0.28f, 0f, -0.16f, 0.28f, 0.24f, 0.16f, 1.0f);
        mb.addBox(-0.26f, 0.24f, -0.14f, 0.26f, 0.30f, 0.14f, 1f, 0.92f); // lid
        mb.addBox(-0.12f, 0.30f, -0.03f, 0.12f, 0.37f, 0.03f, 1f, 0.85f); // handle
        lootSucata = mb.build(TextureManager.TEX_RUST);

        // 2. Peça Industrial: Heavy steel valve/turbine manifold with twin cylinders & flanges
        mb = new MeshBuilder();
        mb.addBox(-0.34f, 0f, -0.26f, 0.34f, 0.14f, 0.26f, 1f, 0.88f);      // heavy base plate
        mb.addCylinderY(-0.16f, 0.14f, 0f, 0.16f, 0.42f, 8, 1.0f);          // turbine drum 1
        mb.addCylinderY(0.18f, 0.14f, 0f, 0.13f, 0.34f, 8, 0.95f);          // drum 2
        mb.addPipeX(-0.38f, 0.38f, 0.34f, 0f, 0.07f, 6, 1.05f);             // crossbar pipe
        lootIndustrial = mb.build(TextureManager.TEX_RUST);

        // 3. Relógio de Ouro: Ornate circular golden chronometer on display stand
        mb = new MeshBuilder();
        mb.addBox(-0.18f, 0f, -0.18f, 0.18f, 0.08f, 0.18f, 1f, 0.72f);      // velvet base
        mb.addCylinderY(0f, 0.08f, 0f, 0.17f, 0.10f, 10, 1.15f);            // 24k gold watch case
        mb.addBoxExactUV(-0.13f, 0.18f, -0.13f, 0.13f, 0.22f, 0.13f, 1.2f); // dial face
        mb.addBox(0.16f, 0.10f, -0.03f, 0.22f, 0.16f, 0.03f, 1f, 1.15f);    // gold crown knob
        lootGoldWatch = mb.build(TextureManager.TEX_GOLD);

        // 4. Computador Preservado: Retro CRT Monitor + Tower + Keyboard!
        mb = new MeshBuilder();
        mb.addBoxExactUV(-0.32f, 0f, -0.26f, 0.32f, 0.16f, 0.24f, 0.92f);   // desktop CPU case
        mb.addBoxExactUV(-0.26f, 0.16f, -0.22f, 0.26f, 0.56f, 0.18f, 1.08f);// CRT monitor box
        mb.addBox(-0.24f, 0.0f, 0.26f, 0.24f, 0.06f, 0.42f, 1f, 0.95f);     // keyboard
        lootComputer = mb.build(TextureManager.TEX_COMPUTER);

        // 5. Núcleo de Câmara a Vácuo: Pressurized glowing cyan containment canister with metal endcaps!
        mb = new MeshBuilder();
        mb.addCylinderY(0f, 0.0f, 0f, 0.28f, 0.12f, 10, 0.85f);             // bottom steel flange
        mb.addCylinderY(0f, 0.12f, 0f, 0.21f, 0.56f, 10, 1.25f);            // glowing vacuum core cylinder
        mb.addCylinderY(0f, 0.68f, 0f, 0.28f, 0.12f, 10, 0.85f);            // top steel flange
        mb.addBox(-0.31f, 0.10f, -0.04f, -0.24f, 0.72f, 0.04f, 1f, 0.8f);   // side strut L
        mb.addBox(0.24f, 0.10f, -0.04f, 0.31f, 0.72f, 0.04f, 1f, 0.8f);     // side strut R
        lootVacuumCore = mb.build(TextureManager.TEX_FROST);

        // 6. Fóssil Raro: Sculpted Dinosaur Skull & Ribcage embedded in limestone display slab!
        mb = new MeshBuilder();
        mb.addBoxExactUV(-0.46f, 0f, -0.34f, 0.46f, 0.18f, 0.34f, 0.95f);   // fossil matrix slab
        mb.addBox(-0.28f, 0.18f, -0.14f, 0.26f, 0.44f, 0.14f, 1f, 1.15f);   // dinosaur skull cranium
        mb.addBox(0.18f, 0.18f, -0.10f, 0.44f, 0.34f, 0.10f, 1f, 1.12f);    // fossilized snout
        mb.addBox(-0.38f, 0.18f, -0.22f, -0.24f, 0.32f, 0.22f, 1f, 1.08f);  // fossil ribs
        lootFossil = mb.build(TextureManager.TEX_FOSSIL);

        // 7. Lanterna Tática (also used as first-person right-hand viewmodel!)
        mb = new MeshBuilder();
        mb.addPipeX(-0.18f, 0.12f, 0.06f, 0f, 0.045f, 8, 0.92f);            // grip barrel
        mb.addPipeX(0.12f, 0.22f, 0.06f, 0f, 0.072f, 8, 1.15f);             // flared bezel lens
        eqFlashlight = mb.build(TextureManager.TEX_RUST);

        // 8. Contador Geiger (ÚNICO): Yellow industrial box + handheld probe wand!
        mb = new MeshBuilder();
        mb.addBoxExactUV(-0.16f, 0f, -0.10f, 0.16f, 0.18f, 0.10f, 1.1f);    // Geiger body
        mb.addBox(-0.10f, 0.18f, -0.03f, 0.10f, 0.24f, 0.03f, 1f, 0.85f);   // handle
        mb.addPipeX(0.14f, 0.34f, 0.08f, 0f, 0.035f, 6, 0.95f);             // radiation sensor wand
        eqGeiger = mb.build(TextureManager.TEX_SIGN_LAB);

        // 9. Filtro de Máscara P3: Twin respirator cartridges
        mb = new MeshBuilder();
        mb.addCylinderY(-0.10f, 0f, 0f, 0.09f, 0.14f, 8, 1.0f);
        mb.addCylinderY(0.10f, 0f, 0f, 0.09f, 0.14f, 8, 1.0f);
        mb.addBox(-0.12f, 0.04f, -0.04f, 0.12f, 0.10f, 0.04f, 1f, 0.85f);
        eqFilter = mb.build(TextureManager.TEX_FROST);
    }

    private void buildWorldFixtures() {
        MeshBuilder mb;

        // Fragile floor slab
        mb = new MeshBuilder();
        mb.addBox(0f, -0.32f, 0f, 1f, 0f, 1f, 0.35f, 1.0f);
        slabMesh = mb.build(TextureManager.TEX_FRAGILE);

        // Detailed Vacuum Chamber: heavy steel base + ringed containment cylinder + top manifold
        mb = new MeshBuilder();
        mb.addCylinderY(0f, 0f, 0f, 1.15f, 0.32f, 10, 0.85f);
        mb.addCylinderY(0f, 0.32f, 0f, 0.92f, 2.25f, 10, 1.1f);
        mb.addCylinderY(0f, 2.55f, 0f, 1.18f, 0.35f, 10, 0.85f);
        vacuumChamberOuter = mb.build(TextureManager.TEX_FROST);

        // Detailed Preserved Supercomputer Server Rack (Reference Photo 3!)
        mb = new MeshBuilder();
        mb.addBoxExactUV(-0.62f, 0f, -0.48f, 0.62f, 2.15f, 0.48f, 1.0f);
        mb.addBox(-0.68f, 2.15f, -0.52f, 0.68f, 2.28f, 0.52f, 1f, 0.82f); // top cornice
        mb.addBox(-0.55f, 0.85f, 0.48f, 0.55f, 0.95f, 0.72f, 1f, 0.90f);  // protruding console desk
        computerTerminal = mb.build(TextureManager.TEX_COMPUTER);

        // Jagged collapsed ceiling rubble pile
        mb = new MeshBuilder();
        mb.addBox(-2.2f, 0f, -2.0f, 2.2f, 2.2f, 2.0f, 0.35f, 0.85f);
        mb.addBox(-1.6f, 2.0f, -1.5f, 1.8f, 3.6f, 1.6f, 0.35f, 0.80f);
        mb.addBox(-2.4f, 0f, 0.8f, -0.8f, 1.4f, 2.5f, 0.4f, 0.9f);
        boulderMesh = mb.build(TextureManager.TEX_SUBSOIL);

        // Additive flashlight cone
        mb = new MeshBuilder();
        mb.addConeNegZ(10.0f, 2.3f, 10);
        coneMesh = mb.build(0);

        // Particle cube
        mb = new MeshBuilder();
        mb.addBox(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 1f, 1f);
        particleMesh = mb.build(0);
    }

    private void buildSkyDome() {
        // Large low-poly sky hemisphere for exterior Ground Floor horizon depth
        MeshBuilder mb = new MeshBuilder();
        int segs = 12;
        float r = 42f;
        float yBase = -4f;
        float yTop = 26f;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * 2.0 * Math.PI / segs);
            float a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
            float x0 = (float) Math.cos(a0) * r, z0 = (float) Math.sin(a0) * r;
            float x1 = (float) Math.cos(a1) * r, z1 = (float) Math.sin(a1) * r;
            // Inward-facing quad for sky horizon -> zenith gradient (encoded in vShade: 0 = horizon, 1 = zenith)
            mb.vert(x0, yBase, z0, 0, 1, 0, 0, 0, 0.0f);
            mb.vert(x0, yTop, z0, 0, 1, 0, 0, 1, 1.0f);
            mb.vert(x1, yTop, z1, 0, 1, 0, 1, 1, 1.0f);
            mb.vert(x0, yBase, z0, 0, 1, 0, 0, 0, 0.0f);
            mb.vert(x1, yTop, z1, 0, 1, 0, 1, 1, 1.0f);
            mb.vert(x1, yBase, z1, 0, 1, 0, 1, 0, 0.0f);
            // Zenith cap
            mb.vert(0, yTop + 6f, 0, 0, 1, 0, 0.5f, 1, 1.0f);
            mb.vert(x1, yTop, z1, 0, 1, 0, 1, 1, 1.0f);
            mb.vert(x0, yTop, z0, 0, 1, 0, 0, 1, 1.0f);
        }
        skyDomeMesh = mb.build(0);
    }

    public GpuMesh getLootMesh(int lootType) {
        switch (lootType) {
            case LootItem.TYPE_SUCATA: return lootSucata;
            case LootItem.TYPE_PECA_INDUSTRIAL: return lootIndustrial;
            case LootItem.TYPE_RELOGIO_OURO: return lootGoldWatch;
            case LootItem.TYPE_COMPUTADOR: return lootComputer;
            case LootItem.TYPE_NUCLEO_VACUO: return lootVacuumCore;
            case LootItem.TYPE_FOSSIL_RARO: return lootFossil;
            case LootItem.TYPE_EQ_LANTERNA: return eqFlashlight;
            case LootItem.TYPE_EQ_GEIGER: return eqGeiger;
            case LootItem.TYPE_EQ_FILTRO: return eqFilter;
            default: return lootSucata;
        }
    }

    public void release() {
        GpuMesh[] all = {
                policeBody, policeLeg, snakeMesh, creatureBody, creatureLeg, creatureEyes,
                teammateBody, teammateLeg, lootSucata, lootIndustrial, lootGoldWatch,
                lootComputer, lootVacuumCore, lootFossil, eqFlashlight, eqGeiger, eqFilter,
                slabMesh, vacuumChamberOuter, computerTerminal, boulderMesh, coneMesh,
                particleMesh, skyDomeMesh
        };
        for (GpuMesh m : all) if (m != null) m.release();
    }
}
