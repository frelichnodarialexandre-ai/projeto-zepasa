package com.zepasa.game;

import android.content.res.AssetManager;

/**
 * Loads ALL 37 real downloaded CC0 3D models (Quaternius & Scitizia):
 * - 5 Skeletally-Animated GPU Morph Characters (.zanim): Police SWAT, Teammate, Cobra, Velociraptor, T-Rex
 * - 32 Static Sculpted 3D Models (.zmesh): 9 Loot/Equipment + 23 Architectural & Industrial World Props!
 */
public final class ModelLibrary {
    // 5 Real Skeletally-Animated GPU Morph Characters (.zanim)
    public AnimatedMesh animPolice;
    public AnimatedMesh animTeammate;
    public AnimatedMesh animSnake;
    public AnimatedMesh animCreature;     // Velociraptor (Walk, Run, Attack)
    public AnimatedMesh animCreatureBoss; // T-Rex (Walk, Run, Attack)

    // 9 Real Downloaded 3D Loot & Equipment Models (.zmesh)
    public GpuMesh lootSucata;
    public GpuMesh lootIndustrial;
    public GpuMesh lootGoldWatch;
    public GpuMesh lootComputer;
    public GpuMesh lootVacuumCore;
    public GpuMesh lootFossil;
    public GpuMesh eqFlashlight;
    public GpuMesh eqGeiger;
    public GpuMesh eqFilter;

    // 23 Real Downloaded 3D Architectural, Vehicle & Industrial World Props (.zmesh)
    public GpuMesh vacuumPod;
    public GpuMesh terminalLarge;
    public GpuMesh n2Tank;
    public GpuMesh barrel;
    public GpuMesh bush;
    public GpuMesh tallGrass;
    public GpuMesh van;
    public GpuMesh car;
    public GpuMesh indDoor;
    public GpuMesh indFence;
    public GpuMesh indPipe;
    public GpuMesh streetLamp;
    public GpuMesh ceilLamp;
    public GpuMesh steelPillar;
    public GpuMesh railLong;
    public GpuMesh hazardSign;
    public GpuMesh cctvMonitor;
    public GpuMesh sciCrate;
    public GpuMesh sciCrateLong;
    public GpuMesh labShelf;
    public GpuMesh labVessel;
    public GpuMesh gasCan;
    public GpuMesh trashcan;

    // Helper meshes (slabs, rubble, flashlight cone, soft contact shadow disk, sunbeam shaft, particles, sky)
    public GpuMesh slabMesh;
    public GpuMesh boulderMesh;
    public GpuMesh coneMesh;
    public GpuMesh shadowDiskMesh;
    public GpuMesh sunbeamMesh;
    public GpuMesh particleMesh;
    public GpuMesh skyDomeMesh;

    public void loadAll(AssetManager assets) {
        // 5 Real Skeletally-Animated Characters!
        animPolice       = AnimatedMesh.load(assets, "models/police.zanim");
        animTeammate     = AnimatedMesh.load(assets, "models/teammate.zanim");
        animSnake        = AnimatedMesh.load(assets, "models/snake.zanim");
        animCreature     = AnimatedMesh.load(assets, "models/creature.zanim");
        animCreatureBoss = AnimatedMesh.load(assets, "models/creature_boss.zanim");

        // 9 Loot & Equipment Models
        lootSucata     = GpuMesh.loadZMesh(assets, "models/loot_sucata.zmesh");
        lootIndustrial = GpuMesh.loadZMesh(assets, "models/loot_industrial.zmesh");
        lootGoldWatch  = GpuMesh.loadZMesh(assets, "models/loot_watch.zmesh");
        lootComputer   = GpuMesh.loadZMesh(assets, "models/loot_computer.zmesh");
        lootVacuumCore = GpuMesh.loadZMesh(assets, "models/loot_core.zmesh");
        lootFossil     = GpuMesh.loadZMesh(assets, "models/loot_fossil.zmesh");
        eqFlashlight   = GpuMesh.loadZMesh(assets, "models/eq_flashlight.zmesh");
        eqGeiger       = GpuMesh.loadZMesh(assets, "models/eq_geiger.zmesh");
        eqFilter       = GpuMesh.loadZMesh(assets, "models/eq_filter.zmesh");

        // 23 Architectural & Industrial Props
        vacuumPod      = GpuMesh.loadZMesh(assets, "models/vacuum_pod.zmesh");
        terminalLarge  = GpuMesh.loadZMesh(assets, "models/terminal_large.zmesh");
        n2Tank         = GpuMesh.loadZMesh(assets, "models/n2_tank.zmesh");
        barrel         = GpuMesh.loadZMesh(assets, "models/barrel.zmesh");
        bush           = GpuMesh.loadZMesh(assets, "models/bush.zmesh");
        tallGrass      = GpuMesh.loadZMesh(assets, "models/tall_grass.zmesh");
        van            = GpuMesh.loadZMesh(assets, "models/van.zmesh");
        car            = GpuMesh.loadZMesh(assets, "models/car.zmesh");
        indDoor        = GpuMesh.loadZMesh(assets, "models/ind_door.zmesh");
        indFence       = GpuMesh.loadZMesh(assets, "models/ind_fence.zmesh");
        indPipe        = GpuMesh.loadZMesh(assets, "models/ind_pipe.zmesh");
        streetLamp     = GpuMesh.loadZMesh(assets, "models/street_lamp.zmesh");
        ceilLamp       = GpuMesh.loadZMesh(assets, "models/ceil_lamp.zmesh");
        steelPillar    = GpuMesh.loadZMesh(assets, "models/steel_pillar.zmesh");
        railLong       = GpuMesh.loadZMesh(assets, "models/rail_long.zmesh");
        hazardSign     = GpuMesh.loadZMesh(assets, "models/hazard_sign.zmesh");
        cctvMonitor    = GpuMesh.loadZMesh(assets, "models/cctv_monitor.zmesh");
        sciCrate       = GpuMesh.loadZMesh(assets, "models/sci_crate.zmesh");
        sciCrateLong   = GpuMesh.loadZMesh(assets, "models/sci_crate_long.zmesh");
        labShelf       = GpuMesh.loadZMesh(assets, "models/lab_shelf.zmesh");
        labVessel      = GpuMesh.loadZMesh(assets, "models/lab_vessel.zmesh");
        gasCan         = GpuMesh.loadZMesh(assets, "models/gas_can.zmesh");
        trashcan       = GpuMesh.loadZMesh(assets, "models/trashcan.zmesh");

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
        mb.addConeNegZ(10.5f, 2.4f, 10);
        coneMesh = mb.build(0);

        // Soft 12-gon ground contact shadow disk (Y = +0.03m to prevent Z-fighting!)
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

        // Diagonal volumetric daylight sunbeam shaft for broken Ground Floor windows!
        mb = new MeshBuilder();
        mb.quad(-1.6f, 0.0f, -2.2f, 0, 0, 1.6f, 0.0f, -2.2f, 1, 0, 1.1f, 5.4f, 1.2f, 1, 1, -1.1f, 5.4f, 1.2f, 0, 1, 0, 1, 0, 1f);
        mb.quad(1.6f, 0.0f, -2.2f, 0, 0, -1.6f, 0.0f, -2.2f, 1, 0, -1.1f, 5.4f, 1.2f, 1, 1, 1.1f, 5.4f, 1.2f, 0, 1, 0, 1, 0, 1f);
        sunbeamMesh = mb.build(0);

        mb = new MeshBuilder();
        mb.addBox(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 1f, 1f);
        particleMesh = mb.build(0);

        // Sky dome hemisphere
        mb = new MeshBuilder();
        float r = 46f, yBase = -4f, yTop = 28f;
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
        GpuMesh[] all = {
                lootSucata, lootIndustrial, lootGoldWatch, lootComputer, lootVacuumCore, lootFossil,
                eqFlashlight, eqGeiger, eqFilter,
                vacuumPod, terminalLarge, n2Tank, barrel, bush, tallGrass, van, car,
                indDoor, indFence, indPipe, streetLamp, ceilLamp, steelPillar, railLong,
                hazardSign, cctvMonitor, sciCrate, sciCrateLong, labShelf, labVessel, gasCan, trashcan,
                slabMesh, boulderMesh, coneMesh, shadowDiskMesh, sunbeamMesh, particleMesh, skyDomeMesh
        };
        for (GpuMesh m : all) if (m != null) m.release();
    }
}
