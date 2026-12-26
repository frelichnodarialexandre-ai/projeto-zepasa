package com.zepasa.game;

import android.content.res.AssetManager;

/**
 * Loads all 21 real sculpted CC0 3D models downloaded from Quaternius & Scitizia
 * (converted from glTF 2.0 .glb into fast OpenGL ES 3.0 binary .zmesh assets).
 */
public final class ModelLibrary {
    // Real Downloaded CC0 3D Characters & Enemies (Quaternius)
    public GpuMesh police;
    public GpuMesh teammate;
    public GpuMesh snake;
    public GpuMesh creature;       // Velociraptor!
    public GpuMesh creatureBoss;   // T-Rex!

    // Real Downloaded CC0 3D Loot & Equipment (Quaternius)
    public GpuMesh lootSucata;     // Battery / Tools
    public GpuMesh lootIndustrial; // Heavy Industrial Gear
    public GpuMesh lootGoldWatch;  // Ornate Open Gold Chronometer
    public GpuMesh lootComputer;   // Cyberpunk Computer
    public GpuMesh lootVacuumCore; // Sci-Fi Vacuum Capsule
    public GpuMesh lootFossil;     // Prehistoric Skull
    public GpuMesh eqFlashlight;   // Tactical Torch (also FP hand viewmodel!)
    public GpuMesh eqGeiger;       // Handheld Geiger / Radio Meter
    public GpuMesh eqFilter;       // Respirator Filter Canister

    // Real Downloaded CC0 3D World Props & Vehicles (Quaternius & Scitizia)
    public GpuMesh vacuumPod;      // Sci-Fi Containment Pod
    public GpuMesh terminalLarge;  // Large Supercomputer Mainframe
    public GpuMesh n2Tank;         // Cryogenic N2 Tank
    public GpuMesh barrel;         // Rusted Industrial Barrel
    public GpuMesh bush;           // 3D Overgrown Foliage Bush
    public GpuMesh van;            // Scitizia 64-bit Getaway Van
    public GpuMesh car;            // Scitizia 64-bit Abandoned Sedan

    // Simple Textured / Additive Helper Meshes
    public GpuMesh slabMesh;
    public GpuMesh boulderMesh;
    public GpuMesh coneMesh;
    public GpuMesh particleMesh;
    public GpuMesh skyDomeMesh;

    public void loadAll(AssetManager assets) {
        police         = GpuMesh.loadZMesh(assets, "models/police.zmesh");
        teammate       = GpuMesh.loadZMesh(assets, "models/teammate.zmesh");
        snake          = GpuMesh.loadZMesh(assets, "models/snake.zmesh");
        creature       = GpuMesh.loadZMesh(assets, "models/creature.zmesh");
        creatureBoss   = GpuMesh.loadZMesh(assets, "models/creature_boss.zmesh");

        lootSucata     = GpuMesh.loadZMesh(assets, "models/loot_sucata.zmesh");
        lootIndustrial = GpuMesh.loadZMesh(assets, "models/loot_industrial.zmesh");
        lootGoldWatch  = GpuMesh.loadZMesh(assets, "models/loot_watch.zmesh");
        lootComputer   = GpuMesh.loadZMesh(assets, "models/loot_computer.zmesh");
        lootVacuumCore = GpuMesh.loadZMesh(assets, "models/loot_core.zmesh");
        lootFossil     = GpuMesh.loadZMesh(assets, "models/loot_fossil.zmesh");
        eqFlashlight   = GpuMesh.loadZMesh(assets, "models/eq_flashlight.zmesh");
        eqGeiger       = GpuMesh.loadZMesh(assets, "models/eq_geiger.zmesh");
        eqFilter       = GpuMesh.loadZMesh(assets, "models/eq_filter.zmesh");

        vacuumPod      = GpuMesh.loadZMesh(assets, "models/vacuum_pod.zmesh");
        terminalLarge  = GpuMesh.loadZMesh(assets, "models/terminal_large.zmesh");
        n2Tank         = GpuMesh.loadZMesh(assets, "models/n2_tank.zmesh");
        barrel         = GpuMesh.loadZMesh(assets, "models/barrel.zmesh");
        bush           = GpuMesh.loadZMesh(assets, "models/bush.zmesh");
        van            = GpuMesh.loadZMesh(assets, "models/van.zmesh");
        car            = GpuMesh.loadZMesh(assets, "models/car.zmesh");

        buildHelpers();
    }

    private void buildHelpers() {
        MeshBuilder mb = new MeshBuilder();
        mb.addBox(0f, -0.32f, 0f, 1f, 0f, 1f, 0.35f, 1.0f);
        slabMesh = mb.build(TextureManager.TEX_FRAGILE);

        mb = new MeshBuilder();
        mb.addBox(-2.2f, 0f, -2.0f, 2.2f, 2.2f, 2.0f, 0.35f, 0.85f);
        mb.addBox(-1.6f, 2.0f, -1.5f, 1.8f, 3.6f, 1.6f, 0.35f, 0.80f);
        mb.addBox(-2.4f, 0f, 0.8f, -0.8f, 1.4f, 2.5f, 0.4f, 0.9f);
        boulderMesh = mb.build(TextureManager.TEX_SUBSOIL);

        mb = new MeshBuilder();
        mb.addConeNegZ(10.0f, 2.3f, 10);
        coneMesh = mb.build(0);

        mb = new MeshBuilder();
        mb.addBox(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 1f, 1f);
        particleMesh = mb.build(0);

        // Sky dome hemisphere
        mb = new MeshBuilder();
        int segs = 12;
        float r = 42f, yBase = -4f, yTop = 26f;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * 2.0 * Math.PI / segs);
            float a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
            float x0 = (float) Math.cos(a0) * r, z0 = (float) Math.sin(a0) * r;
            float x1 = (float) Math.cos(a1) * r, z1 = (float) Math.sin(a1) * r;
            mb.vert(x0, yBase, z0, 0, 1, 0, 0, 0, 0.0f);
            mb.vert(x0, yTop, z0, 0, 1, 0, 0, 1, 1.0f);
            mb.vert(x1, yTop, z1, 0, 1, 0, 1, 1, 1.0f);
            mb.vert(x0, yBase, z0, 0, 1, 0, 0, 0, 0.0f);
            mb.vert(x1, yTop, z1, 0, 1, 0, 1, 1, 1.0f);
            mb.vert(x1, yBase, z1, 0, 1, 0, 1, 0, 0.0f);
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
                police, teammate, snake, creature, creatureBoss,
                lootSucata, lootIndustrial, lootGoldWatch, lootComputer, lootVacuumCore, lootFossil,
                eqFlashlight, eqGeiger, eqFilter,
                vacuumPod, terminalLarge, n2Tank, barrel, bush, van, car,
                slabMesh, boulderMesh, coneMesh, particleMesh, skyDomeMesh
        };
        for (GpuMesh m : all) if (m != null) m.release();
    }
}
