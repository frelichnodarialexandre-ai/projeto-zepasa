package com.zepasa.game;

import android.content.res.AssetManager;

/**
 * Loads ALL 43 real downloaded CC0 3D models (Quaternius & Scitizia):
 * - 5 Skeletally-Animated GPU Morph Characters (.zanim): Police SWAT, Teammate, Cobra, Velociraptor, T-Rex
 * - 38 Static Sculpted 3D Models (.zmesh): 9 Loot/Equipment + 29 Horror/Industrial/Architectural Props!
 */
public final class ModelLibrary {
    // Prop kind constants for procedural FactoryMap prop spawning
    public static final int PROP_VAN = 0;
    public static final int PROP_CAR = 1;
    public static final int PROP_STREET_LAMP = 2;
    public static final int PROP_FENCE = 3;
    public static final int PROP_DOOR = 4;
    public static final int PROP_CCTV = 5;
    public static final int PROP_CRATE = 6;
    public static final int PROP_CRATE_LONG = 7;
    public static final int PROP_TRASHCAN = 8;
    public static final int PROP_GAS_CAN = 9;
    public static final int PROP_HAZARD_SIGN = 10;
    public static final int PROP_CEIL_LAMP = 11;
    public static final int PROP_N2_TANK = 12;
    public static final int PROP_PIPE = 13;
    public static final int PROP_RAIL = 14;
    public static final int PROP_LAB_SHELF = 15;
    public static final int PROP_LAB_VESSEL = 16;
    public static final int PROP_BARREL = 17;
    public static final int PROP_STEEL_PILLAR = 18;
    public static final int PROP_DEAD_TREE = 19;
    public static final int PROP_DEAD_TREE2 = 20;
    public static final int PROP_COBWEB = 21;
    public static final int PROP_BONES = 22;
    public static final int PROP_RUBBLE = 23;
    public static final int PROP_WALL_VENT = 24;

    // 5 Real Skeletally-Animated GPU Morph Characters (.zanim)
    public AnimatedMesh animPolice;
    public AnimatedMesh animTeammate;
    public AnimatedMesh animSnake;
    public AnimatedMesh animCreature;     // Velociraptor (Walk, Run, Attack)
    public AnimatedMesh animCreatureBoss; // T-Rex (Walk, Run, Attack)

    // 9 Loot & Equipment Models (.zmesh)
    public GpuMesh lootSucata;
    public GpuMesh lootIndustrial;
    public GpuMesh lootGoldWatch;
    public GpuMesh lootComputer;
    public GpuMesh lootVacuumCore;
    public GpuMesh lootFossil;
    public GpuMesh eqFlashlight;
    public GpuMesh eqGeiger;
    public GpuMesh eqFilter;

    // 29 World, Vehicle, Foliage & Horror Props (.zmesh)
    public GpuMesh vacuumPod;
    public GpuMesh terminalLarge;
    public GpuMesh bush;
    public GpuMesh tallGrass;
    public final GpuMesh[] propMeshes = new GpuMesh[25];

    // Helper meshes
    public GpuMesh slabMesh;
    public GpuMesh boulderMesh;
    public GpuMesh coneMesh;
    public GpuMesh shadowDiskMesh;
    public GpuMesh sunbeamMesh;
    public GpuMesh eyeGlowMesh;
    public GpuMesh particleMesh;
    public GpuMesh skyDomeMesh;

    public void loadAll(AssetManager assets) {
        animPolice       = AnimatedMesh.load(assets, "models/police.zanim");
        animTeammate     = AnimatedMesh.load(assets, "models/teammate.zanim");
        animSnake        = AnimatedMesh.load(assets, "models/snake.zanim");
        animCreature     = AnimatedMesh.load(assets, "models/creature.zanim");
        animCreatureBoss = AnimatedMesh.load(assets, "models/creature_boss.zanim");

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
        bush           = GpuMesh.loadZMesh(assets, "models/bush.zmesh");
        tallGrass      = GpuMesh.loadZMesh(assets, "models/tall_grass.zmesh");

        propMeshes[PROP_VAN]          = GpuMesh.loadZMesh(assets, "models/van.zmesh");
        propMeshes[PROP_CAR]          = GpuMesh.loadZMesh(assets, "models/car.zmesh");
        propMeshes[PROP_STREET_LAMP]  = GpuMesh.loadZMesh(assets, "models/street_lamp.zmesh");
        propMeshes[PROP_FENCE]        = GpuMesh.loadZMesh(assets, "models/ind_fence.zmesh");
        propMeshes[PROP_DOOR]         = GpuMesh.loadZMesh(assets, "models/ind_door.zmesh");
        propMeshes[PROP_CCTV]         = GpuMesh.loadZMesh(assets, "models/cctv_monitor.zmesh");
        propMeshes[PROP_CRATE]        = GpuMesh.loadZMesh(assets, "models/sci_crate.zmesh");
        propMeshes[PROP_CRATE_LONG]   = GpuMesh.loadZMesh(assets, "models/sci_crate_long.zmesh");
        propMeshes[PROP_TRASHCAN]     = GpuMesh.loadZMesh(assets, "models/trashcan.zmesh");
        propMeshes[PROP_GAS_CAN]      = GpuMesh.loadZMesh(assets, "models/gas_can.zmesh");
        propMeshes[PROP_HAZARD_SIGN]  = GpuMesh.loadZMesh(assets, "models/hazard_sign.zmesh");
        propMeshes[PROP_CEIL_LAMP]    = GpuMesh.loadZMesh(assets, "models/ceil_lamp.zmesh");
        propMeshes[PROP_N2_TANK]      = GpuMesh.loadZMesh(assets, "models/n2_tank.zmesh");
        propMeshes[PROP_PIPE]         = GpuMesh.loadZMesh(assets, "models/ind_pipe.zmesh");
        propMeshes[PROP_RAIL]         = GpuMesh.loadZMesh(assets, "models/rail_long.zmesh");
        propMeshes[PROP_LAB_SHELF]    = GpuMesh.loadZMesh(assets, "models/lab_shelf.zmesh");
        propMeshes[PROP_LAB_VESSEL]   = GpuMesh.loadZMesh(assets, "models/lab_vessel.zmesh");
        propMeshes[PROP_BARREL]       = GpuMesh.loadZMesh(assets, "models/barrel.zmesh");
        propMeshes[PROP_STEEL_PILLAR] = GpuMesh.loadZMesh(assets, "models/steel_pillar.zmesh");
        propMeshes[PROP_DEAD_TREE]    = GpuMesh.loadZMesh(assets, "models/dead_tree.zmesh");
        propMeshes[PROP_DEAD_TREE2]   = GpuMesh.loadZMesh(assets, "models/dead_tree2.zmesh");
        propMeshes[PROP_COBWEB]       = GpuMesh.loadZMesh(assets, "models/cobweb.zmesh");
        propMeshes[PROP_BONES]        = GpuMesh.loadZMesh(assets, "models/bones.zmesh");
        propMeshes[PROP_RUBBLE]       = GpuMesh.loadZMesh(assets, "models/rubble_rock.zmesh");
        propMeshes[PROP_WALL_VENT]    = GpuMesh.loadZMesh(assets, "models/wall_vent.zmesh");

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
        mb.addConeNegZ(11.5f, 2.6f, 10);
        coneMesh = mb.build(0);

        // Soft 12-gon contact shadow disk
        mb = new MeshBuilder();
        int segs = 12;
        for (int i = 0; i < segs; i++) {
            float a0 = (float) (i * 2.0 * Math.PI / segs);
            float a1 = (float) ((i + 1) * 2.0 * Math.PI / segs);
            mb.vert(0f, 0.03f, 0f, 0, 1, 0, 0.5f, 0.5f, 1f);
            mb.vert((float) Math.cos(a1), 0.03f, (float) Math.sin(a1), 0, 1, 0, 1, 0, 1f);
            mb.vert((float) Math.cos(a0), 0.03f, (float) Math.sin(a0), 0, 1, 0, 0, 0, 1f);
        }
        shadowDiskMesh = mb.build(0);

        // Eerie moonlight / window volumetric shaft
        mb = new MeshBuilder();
        mb.quad(-1.6f, 0.0f, -2.2f, 0, 0, 1.6f, 0.0f, -2.2f, 1, 0, 1.1f, 5.4f, 1.2f, 1, 1, -1.1f, 5.4f, 1.2f, 0, 1, 0, 1, 0, 1f);
        mb.quad(1.6f, 0.0f, -2.2f, 0, 0, -1.6f, 0.0f, -2.2f, 1, 0, -1.1f, 5.4f, 1.2f, 1, 1, 1.1f, 5.4f, 1.2f, 0, 1, 0, 1, 0, 1f);
        sunbeamMesh = mb.build(0);

        // Piercing bioluminescent predator eyes piercing pitch darkness!
        mb = new MeshBuilder();
        mb.addBox(-0.22f, -0.06f, -0.06f, -0.10f, 0.06f, 0.06f, 1f, 1f);
        mb.addBox(0.10f, -0.06f, -0.06f, 0.22f, 0.06f, 0.06f, 1f, 1f);
        eyeGlowMesh = mb.build(0);

        mb = new MeshBuilder();
        mb.addBox(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 1f, 1f);
        particleMesh = mb.build(0);

        mb = new MeshBuilder();
        float r = 54f, yBase = -4f, yTop = 32f;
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
        if (animPolice != null) animPolice.release();
        if (animTeammate != null) animTeammate.release();
        if (animSnake != null) animSnake.release();
        if (animCreature != null) animCreature.release();
        if (animCreatureBoss != null) animCreatureBoss.release();
        for (GpuMesh m : propMeshes) if (m != null) m.release();
        GpuMesh[] all = {
                lootSucata, lootIndustrial, lootGoldWatch, lootComputer, lootVacuumCore, lootFossil,
                eqFlashlight, eqGeiger, eqFilter, vacuumPod, terminalLarge, bush, tallGrass,
                slabMesh, boulderMesh, coneMesh, shadowDiskMesh, sunbeamMesh, eyeGlowMesh, particleMesh, skyDomeMesh
        };
        for (GpuMesh m : all) if (m != null) m.release();
    }
}
