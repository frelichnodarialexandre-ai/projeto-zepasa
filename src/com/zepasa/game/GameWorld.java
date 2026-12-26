package com.zepasa.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Complete Host-Authoritative Simulation for Projeto Zepasa (1-4 players).
 * Implements every GDD mechanic faithfully: vertical 3-zone physics, fragile floor weight
 * collapse (3 stages -> drop to Ground), CO2 floor-level suffocation, N2 frost/snake freeze,
 * opaque Água-Cimento shallow/deep sinking, Chemical Lakes + mask filters, Infiltration drips
 * & computer damage, Subsoil ceiling collapse blocking main stair, Vacuum chamber "PSSSHHH!",
 * dual-carry heavy loot, Geiger counter risk/reward, Police/Snake/Creature AI, CCTV Spectator,
 * and Extraction / End-Screen telemetry (DINHEIRO, FAMA, HISTÓRIA + Maior Desastre).
 */
public final class GameWorld {
    public static final int MAX_PLAYERS = 4;

    public static final int STATUS_ALIVE = 0;
    public static final int STATUS_ARRESTED = 1;
    public static final int STATUS_ELIMINATED = 2;
    public static final int STATUS_EXTRACTED = 3;

    public static final int ENEMY_POLICE = 0;
    public static final int ENEMY_SNAKE = 1;
    public static final int ENEMY_CREATURE = 2;

    public static final int AI_PATROL = 0;
    public static final int AI_INVESTIGATE = 1;
    public static final int AI_CHASE = 2;
    public static final int AI_RETREAT = 3;
    public static final int AI_FROZEN = 4;

    public interface WorldEventCallback {
        void onOpenComputerTerminal(LoreDatabase.LoreEntry lore, boolean waterDamaged);
        void onMatchEnded();
        void onAlertToast(String msg);
    }

    public static final class PlayerState {
        public int id;
        public String name;
        public boolean active = false;
        public int status = STATUS_ALIVE;

        public float x, y, z;
        public float vx, vy, vz;
        public float yawDeg = 180f, pitchDeg = 0f;
        public boolean onGround = true;
        public boolean crouching = false;
        public boolean sprinting = false;
        public boolean stealthWalk = false;

        // Equipment & inventory
        public boolean hasFlashlight = false;
        public boolean flashlightOn = false;
        public boolean hasGeiger = false;
        public boolean geigerOn = false;
        public int filterCount = 1;
        public float filterDurability = 100f; // active mask filter 0..100

        public int heldItemId = -1;
        public final List<Integer> backpackIds = new ArrayList<>();
        public float totalWeightKg = 0f;

        // Vitals & status effects
        public float health = 100f;
        public float radiation = 0f;       // 0..100
        public float co2Level = 0f;        // 0..100 silent suffocation
        public float poisonTimer = 0f;
        public float coldTimer = 0f;
        public float damageFlash = 0f;
        public float sinkDepth = 0f;       // >0 when sinking in deep Água-Cimento
        public float noiseLevel = 0f;      // 0..1 HUD meter
        public float abruptVoiceCutoff = 0f; // >0 cuts off voice abruptly on fall/sink!
        public boolean radioPtt = false;
        public float stepDistAccum = 0f;
        public float geigerClickTimer = 0f;
        public float co2BreathTimer = 0f;
        public float lastSafeY = 0f;

        // Spectator mode
        public int spectatorCamIndex = 0;

        // Telemetry for post-match "Maior Desastre" & FAMA
        public int slabsBroken = 0;
        public int policeAlerts = 0;
        public int itemsRuined = 0;
        public float peakRadiation = 0f;
        public int snakeBites = 0;
        public int loreFound = 0;
        public int extractedValue = 0;
        public String causeOfLoss = "";

        public PlayerState(int id) {
            this.id = id;
            this.name = "Ladrão " + (id + 1);
        }

        public float getEyeHeight() {
            return crouching ? 0.92f : 1.62f;
        }

        public int getSector() {
            return FactoryMap.sectorFromY(y);
        }
    }

    public static final class EnemyState {
        public final int id;
        public final int kind; // POLICE, SNAKE, CREATURE
        public final int homeSector;
        public float x, y, z;
        public float yawDeg;
        public int aiState = AI_PATROL;
        public float targetX, targetY, targetZ;
        public int targetPlayerId = -1;
        public float stateTimer = 0f;
        public float attackCooldown = 0f;
        public float alertSoundCooldown = 0f;
        public float animPhase = 0f;
        public final float[][] waypoints;
        public int wpIdx = 0;

        public EnemyState(int id, int kind, int homeSector, float[][] waypoints) {
            this.id = id;
            this.kind = kind;
            this.homeSector = homeSector;
            this.waypoints = waypoints;
            this.x = waypoints[0][0];
            this.y = waypoints[0][1];
            this.z = waypoints[0][2];
        }
    }

    public static final class Particle {
        public float x, y, z, vx, vy, vz;
        public float life, maxLife, size;
        public float r, g, b, a;
        public int sector;
        public boolean active = false;
    }

    public final FactoryMap map;
    public final AudioEngine audio;
    public final VoiceManager voice;
    public final GameSettings settings;
    public final Random rng = new Random();

    public final PlayerState[] players = new PlayerState[MAX_PLAYERS];
    public final List<LootItem> lootItems = new ArrayList<>();
    public final List<EnemyState> enemies = new ArrayList<>();
    public final Particle[] particles = new Particle[96];

    public int localPlayerId = 0;
    public boolean isHost = true;
    public boolean isMultiplayer = false;
    public boolean matchActive = false;
    public boolean matchEnded = false;
    public float worldTime = 0f;
    public float screenShake = 0f;
    public float floorPowerFlicker = 0f; // Triggered when preserved computers are turned ON!
    public boolean vaultMapRevealed = false;
    public final boolean[] loreUnlocked = new boolean[LoreDatabase.ENTRIES.length];

    // Dynamic Horror Director state (drives Bodycam post-FX, lightning, heartbeat, flicker, scares!)
    public volatile float terrorLevel = 0.15f;        // 0..1 tension meter
    public volatile int heartBpm = 72;                // 68..178 live BPM
    public volatile float lightningFlash = 0f;        // 0..1 stormy night flash
    public volatile float glitchFlash = 0f;           // 0..1 jumpscare / radiation glitch tear
    public volatile float flashlightFlickerMul = 1f;  // drops/flickers near Radiation Dinosaurs!
    private float nextLightningTimer = 9f;
    private float heartbeatTimer = 0f;
    private float ambientDroneTimer = 1.5f;
    private float hauntedSoundTimer = 14f;
    private float dinoStepTimer = 0f;
    private float jumpscareCooldown = 0f;

    // Contextual interaction prompt computed each frame for HUD
    public volatile String contextPrompt = "";
    public volatile int contextKind = 0; // 0=none, 1=loot, 2=chamber, 3=computer, 4=extract, 5=dual_carry
    public volatile int contextTargetId = -1;

    // Last HUD toast/status banner
    public volatile String statusBanner = "";
    public volatile float statusBannerTimer = 0f;

    // Round summary metrics
    public int totalExtractedValue = 0;
    public int totalLostValue = 0;
    public int totalLoreRecovered = 0;
    public String disasterAwardTitle = "";
    public String disasterAwardDesc = "";
    public String fameHighlight = "";

    private WorldEventCallback callback;
    private NetworkManager net;
    private float subsoilTimeAccum = 0f;
    private float particleSpawnAccum = 0f;

    // Local touch input state (set by HudOverlayView, read by sim)
    public volatile float inputMoveX = 0f; // -1..1 right
    public volatile float inputMoveY = 0f; // -1..1 forward
    public volatile boolean inputStealthLock = false;
    public volatile boolean inputSprintLock = false;

    public GameWorld(FactoryMap map, AudioEngine audio, VoiceManager voice, GameSettings settings) {
        this.map = map;
        this.audio = audio;
        this.voice = voice;
        this.settings = settings;
        for (int i = 0; i < MAX_PLAYERS; i++) players[i] = new PlayerState(i);
        for (int i = 0; i < particles.length; i++) particles[i] = new Particle();
    }

    public void setCallback(WorldEventCallback cb) {
        this.callback = cb;
    }

    public void setNetwork(NetworkManager net) {
        this.net = net;
    }

    public PlayerState localPlayer() {
        return players[localPlayerId];
    }

    public void showBanner(String text, float seconds) {
        statusBanner = text;
        statusBannerTimer = seconds;
        if (callback != null) callback.onAlertToast(text);
    }

    public synchronized void resetMatch(boolean multiplayer, boolean host, int localId) {
        long seed = System.nanoTime() ^ (System.currentTimeMillis() * 31L);
        resetMatchWithSeed(multiplayer, host, localId, seed);
    }

    public synchronized void resetMatchWithSeed(boolean multiplayer, boolean host, int localId, long mapSeed) {
        this.isMultiplayer = multiplayer;
        this.isHost = host;
        this.localPlayerId = localId;
        this.matchActive = true;
        this.matchEnded = false;
        this.worldTime = 0f;
        this.screenShake = 0f;
        this.floorPowerFlicker = 0f;
        this.vaultMapRevealed = false;
        this.subsoilTimeAccum = 0f;
        this.totalExtractedValue = 0;
        this.totalLostValue = 0;
        this.totalLoreRecovered = 0;
        this.terrorLevel = 0.18f;
        this.heartBpm = 74;
        this.lightningFlash = 0.85f; // Dramatic opening storm flash!
        this.glitchFlash = 0f;
        this.flashlightFlickerMul = 1.0f;
        this.nextLightningTimer = 8.0f;
        this.hauntedSoundTimer = 12.0f;
        this.jumpscareCooldown = 0f;
        for (int i = 0; i < loreUnlocked.length; i++) loreUnlocked[i] = false;
        for (Particle p : particles) p.active = false;

        // PROCEDURALLY GENERATE A DIFFERENT FACTORY LAYOUT, FLOOR COUNT & RESOURCE LEVEL EVERY MATCH!
        map.generate(mapSeed);

        // Reset players (safely in the stormy night front yard facing the towering Zepasa entrance!)
        for (int i = 0; i < MAX_PLAYERS; i++) {
            PlayerState p = players[i];
            p.active = (i == localId) || (multiplayer && i == 0);
            p.status = STATUS_ALIVE;
            p.x = (i == 0) ? 0.0f : (-2.5f + i * 1.8f);
            p.y = FactoryMap.Y_GROUND + 0.05f;
            p.z = 21.8f; // Safe Zone yard near Extraction Van & Entrance
            p.vx = p.vy = p.vz = 0f;
            p.yawDeg = 180f;
            p.pitchDeg = 0f;
            p.crouching = false;
            p.sprinting = false;
            p.stealthWalk = false;
            p.hasFlashlight = (i == 0);
            p.flashlightOn = (i == 0); // ON at stormy midnight! Safe yard protects from Police!
            p.hasGeiger = false;
            p.geigerOn = false;
            p.filterCount = (map.resourceTier == 0) ? 0 : (map.resourceTier == 2 ? 2 : 1);
            p.filterDurability = 100f;
            p.heldItemId = -1;
            p.backpackIds.clear();
            p.totalWeightKg = 0f;
            p.health = 100f;
            p.radiation = 0f;
            p.co2Level = 0f;
            p.poisonTimer = 0f;
            p.coldTimer = 0f;
            p.damageFlash = 0f;
            p.sinkDepth = 0f;
            p.noiseLevel = 0f;
            p.abruptVoiceCutoff = 0f;
            p.radioPtt = false;
            p.spectatorCamIndex = 0;
            p.slabsBroken = 0;
            p.policeAlerts = 0;
            p.itemsRuined = 0;
            p.peakRadiation = 0f;
            p.snakeBites = 0;
            p.loreFound = 0;
            p.extractedValue = 0;
            p.causeOfLoss = "";
            p.lastSafeY = p.y;
        }
        players[localId].name = settings.playerName;

        spawnLootAndEquipment(new Random(mapSeed ^ 0x1337BEEFL));
        spawnEnemies(new Random(mapSeed ^ 0xDEADBEEFL));
        audio.play(AudioEngine.SFX_THUNDER, 0.85f, 0.95f);
        showBanner("ZEPASA #" + Math.abs((int) (mapSeed % 9999)) + " — " + map.getProfileSummary(), 6.0f);
    }

    private void spawnLootAndEquipment(Random r) {
        lootItems.clear();
        int id = 0;
        final float YG = FactoryMap.Y_GROUND;
        final float YU = FactoryMap.Y_UPPER;
        final float YU2 = FactoryMap.Y_UPPER_2;
        final float YS = FactoryMap.Y_SUBSOIL;
        final float YF = FactoryMap.Y_FOSSIL_PIT;
        final float YS2 = FactoryMap.Y_SUBSOIL_2;

        // === LIMITED EQUIPMENT ON GROUND LOCKER TABLE (scales with resourceTier!) ===
        lootItems.add(new LootItem(id++, LootItem.TYPE_EQ_GEIGER, "Contador Geiger (Único!)", 0.8f, 0, -18.8f, YG + 1.05f, 13.4f, FactoryMap.SECTOR_GROUND));
        lootItems.add(new LootItem(id++, LootItem.TYPE_EQ_LANTERNA, "Lanterna Tática Potente", 0.6f, 0, -17.4f, YG + 1.05f, 13.4f, FactoryMap.SECTOR_GROUND));
        int extraFilters = 1 + map.resourceTier; // 1 (Escassa), 2 (Normal), 3 (Abundante)
        for (int f = 0; f < extraFilters; f++) {
            lootItems.add(new LootItem(id++, LootItem.TYPE_EQ_FILTRO, "Filtro de Máscara P3", 0.3f, 0, -16.4f + f * 0.6f, YG + 1.05f, 13.4f, FactoryMap.SECTOR_GROUND));
        }

        // === 1. TÉRREO: SUCATA (2 to 6 items) ===
        int sucataN = 2 + map.resourceTier * 2;
        for (int i = 0; i < sucataN; i++) {
            float sx = -10f + r.nextFloat() * 20f;
            float sz = -16f + r.nextFloat() * 22f;
            lootItems.add(new LootItem(id++, LootItem.TYPE_SUCATA,
                    (i % 2 == 0) ? "Bateria Industrial" : "Cabos e Ferramentas",
                    1.2f + r.nextFloat() * 0.9f, 180 + r.nextInt(180), sx, YG + 0.3f, sz, FactoryMap.SECTOR_GROUND));
        }

        // === 2. ANDARES SUPERIORES (0, 1 ou 2 andares!) ===
        for (int fl = 0; fl < map.upperFloorCount; fl++) {
            float uy = (fl == 0) ? YU : YU2;
            int partsN = 4 + map.resourceTier * 2;
            for (int i = 0; i < partsN; i++) {
                float px = -14f + r.nextFloat() * 28f;
                float pz = (i % 2 == 0) ? (6f + r.nextFloat() * 7f) : (-22f + r.nextFloat() * 14f);
                lootItems.add(new LootItem(id++, LootItem.TYPE_PECA_INDUSTRIAL,
                        "Peça Industrial Pesada #" + (fl * 10 + i + 1),
                        6.5f + r.nextFloat() * 2.5f, 950 + r.nextInt(550), px, uy + 0.4f, pz, FactoryMap.SECTOR_UPPER));
            }
            int watchesN = 1 + map.resourceTier;
            for (int i = 0; i < watchesN; i++) {
                LootItem w = new LootItem(id++, LootItem.TYPE_RELOGIO_OURO,
                        "Relógio de Ouro Zepasa 24k", 0.5f, 4000 + r.nextInt(1400),
                        -16f + r.nextFloat() * 30f, uy + 0.45f, 10.5f + r.nextFloat() * 3.5f, FactoryMap.SECTOR_UPPER);
                w.hasWatchAlarm = true;
                lootItems.add(w);
            }
            lootItems.add(new LootItem(id++, LootItem.TYPE_COMPUTADOR,
                    "Mainframe Preservado (Sup. " + (fl + 1) + ")", 7.5f, 5200 + fl * 900,
                    12.5f + r.nextFloat() * 4f, uy + 0.4f, -4.5f + r.nextFloat() * 5f, FactoryMap.SECTOR_UPPER));
        }

        // === 3. SUBSOLO 1 & FOSSO DOS FÓSSEIS ===
        LootItem ws1 = new LootItem(id++, LootItem.TYPE_RELOGIO_OURO, "Caixa de Relógios de Ouro", 0.6f, 5400, 18.5f, YS + 0.4f, 10.2f, FactoryMap.SECTOR_SUBSOIL);
        ws1.hasWatchAlarm = true;
        lootItems.add(ws1);
        LootItem ws2 = new LootItem(id++, LootItem.TYPE_RELOGIO_OURO, "Relógio Protótipo Dourado", 0.4f, 4800, -2.0f, YS + 0.35f, 0.0f, FactoryMap.SECTOR_SUBSOIL);
        ws2.hasWatchAlarm = true;
        lootItems.add(ws2);

        lootItems.add(new LootItem(id++, LootItem.TYPE_COMPUTADOR, "Terminal Zepasa Preservado", 7.2f, 5800, -13.5f, YS + 0.4f, -12.6f, FactoryMap.SECTOR_SUBSOIL));
        if (map.resourceTier >= 1) {
            lootItems.add(new LootItem(id++, LootItem.TYPE_COMPUTADOR, "Servidor de Dados B2", 8.0f, 6400, -14.8f, YS + 0.4f, 9.8f, FactoryMap.SECTOR_SUBSOIL));
        }

        // Sealed Vacuum Cores matching map.vacuumChambers!
        for (FactoryMap.VacuumChamber vc : map.vacuumChambers) {
            LootItem core = new LootItem(vc.lootItemId, LootItem.TYPE_NUCLEO_VACUO,
                    "Núcleo da Câmara a Vácuo #" + (vc.id + 1), 11.2f, 11000 + vc.id * 1800,
                    vc.x, vc.y + 0.8f, vc.z, FactoryMap.SECTOR_SUBSOIL);
            core.sealedInChamber = true;
            core.chamberId = vc.id;
            lootItems.add(core);
        }

        // Rare Fossils in Fossil Pit (and extra Legendary Fossil in Deep Abyssal Subsoil 2!)
        lootItems.add(new LootItem(50, LootItem.TYPE_FOSSIL_RARO, "Fóssil Raro: Crânio Irradiado", 13.0f, 22000, -10.0f, YF + 1.05f, 19.2f, FactoryMap.SECTOR_SUBSOIL));
        if (map.resourceTier >= 1) {
            lootItems.add(new LootItem(51, LootItem.TYPE_FOSSIL_RARO, "Fóssil Raro: Espinha Mutante", 13.5f, 25000, 8.0f, YF + 1.05f, 19.2f, FactoryMap.SECTOR_SUBSOIL));
        }
        if (map.subsoilFloorCount >= 2) {
            lootItems.add(new LootItem(52, LootItem.TYPE_FOSSIL_RARO, "FÓSSIL LENDÁRIO DO ABISMO", 14.0f, 34000, -6.0f, YS2 + 0.45f, -12.0f, FactoryMap.SECTOR_SUBSOIL));
            lootItems.add(new LootItem(61, LootItem.TYPE_EQ_FILTRO, "Filtro P3 do Abismo", 0.3f, 0, 4.0f, YS2 + 0.4f, -6.0f, FactoryMap.SECTOR_SUBSOIL));
        }
        lootItems.add(new LootItem(60, LootItem.TYPE_EQ_FILTRO, "Filtro de Máscara Reserva", 0.3f, 0, -14.0f, YS + 0.4f, -15.5f, FactoryMap.SECTOR_SUBSOIL));
    }

    private void spawnEnemies(Random r) {
        enemies.clear();
        final float YG = FactoryMap.Y_GROUND;
        final float YU = FactoryMap.Y_UPPER;
        final float YU2 = FactoryMap.Y_UPPER_2;
        final float YS = FactoryMap.Y_SUBSOIL;
        final float YS2 = FactoryMap.Y_SUBSOIL_2;

        // === POLÍCIA (1 a 3 patrulhas conforme tamanho da fábrica — SEMPRE no interior, NUNCA no pátio!) ===
        int policeN = (map.sizeTier == 0) ? 1 : (map.sizeTier == 2 ? 3 : 2);
        enemies.add(new EnemyState(0, ENEMY_POLICE, FactoryMap.SECTOR_GROUND, new float[][]{
                {10f, YG, 2f}, {10f, YG, -12f}, {-4f, YG, -12f}, {-4f, YG, 2f}
        }));
        if (policeN >= 2) {
            enemies.add(new EnemyState(1, ENEMY_POLICE, FactoryMap.SECTOR_GROUND, new float[][]{
                    {-12f, YG, -18f}, {12f, YG, -18f}, {12f, YG, -6f}, {-10f, YG, -6f}
            }));
        }
        if (policeN >= 3) {
            enemies.add(new EnemyState(2, ENEMY_POLICE, FactoryMap.SECTOR_GROUND, new float[][]{
                    {-16f, YG, 4f}, {-16f, YG, -14f}, {0f, YG, -16f}, {0f, YG, 2f}
            }));
        }

        // === COBRAS (3 a 8 cobras distribuídas pelos 1 ou 2 Andares Superiores!) ===
        int eid = 10;
        for (int fl = 0; fl < map.upperFloorCount; fl++) {
            float uy = (fl == 0) ? YU : YU2;
            int snakesHere = 3 + map.sizeTier;
            for (int k = 0; k < snakesHere; k++) {
                float sx = -14f + r.nextFloat() * 28f;
                float sz = (k % 2 == 0) ? (7f + r.nextFloat() * 5f) : (-19f + r.nextFloat() * 8f);
                enemies.add(new EnemyState(eid++, ENEMY_SNAKE, FactoryMap.SECTOR_UPPER, new float[][]{
                        {sx, uy, sz}, {Math3D.clamp(sx + 5f, -18f, 18f), uy, Math3D.clamp(sz + 3f, -22f, 12f)}
                }));
            }
        }

        // === CRIATURAS DA RADIAÇÃO (Velociraptor + T-Rex no Subsolo 1 e Abismo Subsolo 2!) ===
        enemies.add(new EnemyState(20, ENEMY_CREATURE, FactoryMap.SECTOR_SUBSOIL, new float[][]{
                {-15f, YS, -10f}, {-15f, YS, 6f}, {-4f, YS, 11f}, {6f, YS, -11f}
        }));
        enemies.add(new EnemyState(21, ENEMY_CREATURE, FactoryMap.SECTOR_SUBSOIL, new float[][]{
                {4f, YS, -16f}, {-12f, YS, -20f}, {-16f, YS, 9f}, {0f, FactoryMap.Y_FOSSIL_PIT, 18.5f}
        }));
        if (map.subsoilFloorCount >= 2) {
            // Extra Abyssal T-Rex guardian on Subsoil Floor 2!
            enemies.add(new EnemyState(23, ENEMY_CREATURE, FactoryMap.SECTOR_SUBSOIL, new float[][]{
                    {-10f, YS2, -4f}, {8f, YS2, -4f}, {8f, YS2, -16f}, {-10f, YS2, -16f}
            }));
        }
    }

    /** Emit an acoustic sound event that directly alerts Police (Térreo), Snakes (Superiores), or Creatures (Subsolo). */
    public void emitAcousticEvent(float x, float y, float z, float radius, int sourcePlayerId, String reason) {
        int sec = FactoryMap.sectorFromY(y);
        for (int i = 0; i < enemies.size(); i++) {
            EnemyState e = enemies.get(i);
            if (e.aiState == AI_FROZEN) continue;
            // Police ONLY react inside Ground Floor interior (never in exterior Safe Yard Z > 15.2f!)
            if (e.kind == ENEMY_POLICE && (sec != FactoryMap.SECTOR_GROUND || z > 15.2f)) continue;
            // Creatures ONLY react in Subsoil (or right at subsoil stair mouth)
            if (e.kind == ENEMY_CREATURE && sec != FactoryMap.SECTOR_SUBSOIL) continue;
            // Snakes ONLY react on Upper Floor to close vibrations
            if (e.kind == ENEMY_SNAKE && sec != FactoryMap.SECTOR_UPPER) continue;

            float d = Math3D.dist(e.x, e.y, e.z, x, y, z);
            float effectiveR = (e.kind == ENEMY_SNAKE) ? Math.min(radius, 7.5f) : radius;
            if (d <= effectiveR) {
                e.targetX = x;
                e.targetY = y;
                e.targetZ = z;
                if (e.kind == ENEMY_CREATURE && d < radius * 0.75f) {
                    e.aiState = AI_CHASE;
                    e.targetPlayerId = sourcePlayerId;
                    e.stateTimer = 8.5f;
                    if (e.alertSoundCooldown <= 0f) {
                        e.alertSoundCooldown = 4.0f;
                        PlayerState lp = localPlayer();
                        audio.play3D(AudioEngine.SFX_CREATURE_ROAR, e.x, e.y, e.z, lp.x, lp.y, lp.z, 26f, 0.95f);
                    }
                } else if (e.kind == ENEMY_POLICE) {
                    if (e.aiState != AI_CHASE) {
                        e.aiState = AI_INVESTIGATE;
                        e.stateTimer = 7.0f;
                    }
                    if ("DESABAMENTO".equals(reason) || "ALARME".equals(reason)) {
                        e.aiState = AI_CHASE;
                        e.targetPlayerId = sourcePlayerId;
                        e.stateTimer = 10.0f;
                        if (sourcePlayerId >= 0 && sourcePlayerId < MAX_PLAYERS) {
                            players[sourcePlayerId].policeAlerts++;
                        }
                        if (e.alertSoundCooldown <= 0f) {
                            e.alertSoundCooldown = 4.5f;
                            PlayerState lp = localPlayer();
                            audio.play3D(AudioEngine.SFX_POLICE_ALERT, e.x, e.y, e.z, lp.x, lp.y, lp.z, 30f, 0.95f);
                        }
                    }
                } else if (e.kind == ENEMY_SNAKE && d < 6.0f) {
                    e.aiState = AI_CHASE;
                    e.targetPlayerId = sourcePlayerId;
                    e.stateTimer = 4.0f;
                }
            }
        }
    }

    public synchronized void update(float dt) {
        if (!matchActive || matchEnded) return;
        dt = Math.min(dt, 0.05f);
        worldTime += dt;

        if (statusBannerTimer > 0f) statusBannerTimer -= dt;
        if (screenShake > 0f) screenShake = Math.max(0f, screenShake - dt * 2.2f);
        if (floorPowerFlicker > 0f) floorPowerFlicker = Math.max(0f, floorPowerFlicker - dt * 0.4f);

        // Update local player movement & physics
        PlayerState lp = localPlayer();
        if (lp.status == STATUS_ALIVE) {
            updateLocalPlayerPhysics(lp, dt);
        } else {
            lp.noiseLevel = 0f;
            lp.co2Level = Math.max(0f, lp.co2Level - dt * 20f);
        }

        // Feed live Android microphone volume directly into acoustic detection!
        float micLoud = voice.getCurrentLoudness();
        if (lp.status == STATUS_ALIVE && micLoud > 0.14f) {
            lp.noiseLevel = Math.max(lp.noiseLevel, micLoud);
            if (micLoud > 0.25f) {
                emitAcousticEvent(lp.x, lp.y, lp.z, 8f + micLoud * 16f, lp.id, "VOZ");
            }
        }

        // Update radio static proportional to local radiation + nearest creature proximity!
        float creatureThreat = getNearestCreatureProximity(lp);
        audio.radioActive = lp.radioPtt;
        audio.radioStaticIntensity = Math3D.clamp((lp.radiation / 100f) * 0.65f + creatureThreat * 0.65f, 0.05f, 1.0f);

        // Host-authoritative simulation (or Solo)
        if (isHost || !isMultiplayer) {
            updateAllPlayerWeights();
            updateFragileSlabs(dt);
            updateEnvironmentalHazards(dt);
            updateDripsAndCollapses(dt);
            updateLootItems(dt);
            updateEnemies(dt);
            checkMatchEndConditions();
        } else {
            // Clients still update local cosmetic drips, item carrying visuals & context prompt
            updateDripVisualsOnly(dt);
            updateLocalCarriedItems();
        }

        updateHorrorDirector(dt);
        updateParticles(dt);
        computeContextPrompt(lp);
    }

    /** Dynamic Horror Director: storm lightning, heartbeat BPM, flashlight flicker, dino stomps, jumpscares & haunted audio! */
    private void updateHorrorDirector(float dt) {
        PlayerState lp = localPlayer();
        if (lightningFlash > 0f) lightningFlash = Math.max(0f, lightningFlash - dt * 2.8f);
        if (glitchFlash > 0f) glitchFlash = Math.max(0f, glitchFlash - dt * 2.4f);
        if (jumpscareCooldown > 0f) jumpscareCooldown = Math.max(0f, jumpscareCooldown - dt);

        // 1. Stormy Midnight Lightning + Thunderclaps on Ground Floor!
        nextLightningTimer -= dt;
        if (nextLightningTimer <= 0f) {
            nextLightningTimer = 14f + rng.nextFloat() * 18f;
            if (lp.getSector() == FactoryMap.SECTOR_GROUND) {
                lightningFlash = 1.0f;
                audio.play(AudioEngine.SFX_THUNDER, 0.85f, 0.88f + rng.nextFloat() * 0.22f);
            }
        }

        // 2. Eerie Abandoned Factory Sub-Bass Ambient Drone
        ambientDroneTimer -= dt;
        if (ambientDroneTimer <= 0f) {
            ambientDroneTimer = 5.5f + rng.nextFloat() * 4.0f;
            float vol = (lp.getSector() == FactoryMap.SECTOR_SUBSOIL) ? 0.42f : 0.24f;
            audio.play(AudioEngine.SFX_AMBIENT_DRONE, vol, 0.90f + rng.nextFloat() * 0.16f);
        }

        // 3. Random Haunted Distant Metal Bangs & Creepy Subsoil EVP Whispers!
        hauntedSoundTimer -= dt;
        if (hauntedSoundTimer <= 0f) {
            hauntedSoundTimer = 11f + rng.nextFloat() * 15f;
            if (lp.getSector() == FactoryMap.SECTOR_SUBSOIL && rng.nextBoolean()) {
                audio.play(AudioEngine.SFX_WHISPER_STATIC, 0.45f, 0.85f + rng.nextFloat() * 0.3f);
            } else {
                audio.play(AudioEngine.SFX_METAL_BANG, 0.42f, 0.82f + rng.nextFloat() * 0.3f);
            }
        }

        // 4. Compute live Terror Level & Heartbeat BPM from nearest enemy + darkness!
        float nearestThreat = 0f;
        float nearestDino = 0f;
        for (EnemyState e : enemies) {
            if (e.homeSector != lp.getSector() || e.aiState == AI_FROZEN) continue;
            float d = Math3D.dist(lp.x, lp.y, lp.z, e.x, e.y, e.z);
            if (e.kind == ENEMY_CREATURE && d < 15.0f) {
                float prox = 1.0f - (d / 15.0f);
                nearestDino = Math.max(nearestDino, prox);
                nearestThreat = Math.max(nearestThreat, prox * (e.aiState == AI_CHASE ? 1.15f : 0.85f));
                // Jumpscare sting + glitch tear when Dinosaur lunges very close!
                if (d < 4.8f && jumpscareCooldown <= 0f) {
                    jumpscareCooldown = 7.5f;
                    glitchFlash = 1.0f;
                    screenShake = Math.max(screenShake, 0.65f);
                    audio.play(AudioEngine.SFX_JUMPSCARE, 0.95f, 0.95f + rng.nextFloat() * 0.12f);
                }
            } else if (e.kind == ENEMY_POLICE && d < 12.0f && lp.z < 15.2f) {
                float prox = 1.0f - (d / 12.0f);
                nearestThreat = Math.max(nearestThreat, prox * (e.aiState == AI_CHASE ? 1.0f : 0.55f));
            } else if (e.kind == ENEMY_SNAKE && d < 5.5f) {
                nearestThreat = Math.max(nearestThreat, (1.0f - d / 5.5f) * 0.75f);
            }
        }

        float baseDarkTerror = (lp.getSector() == FactoryMap.SECTOR_SUBSOIL) ? 0.24f
                : (lp.getSector() == FactoryMap.SECTOR_UPPER ? 0.14f : 0.08f);
        if (!lp.flashlightOn && lp.getSector() != FactoryMap.SECTOR_GROUND) baseDarkTerror += 0.18f;
        float targetTerror = Math3D.clamp(Math.max(baseDarkTerror, nearestThreat), 0f, 1.0f);
        terrorLevel = Math3D.lerp(terrorLevel, targetTerror, dt * 2.5f);
        heartBpm = Math.round(Math3D.lerp(68f, 176f, terrorLevel));

        // 5. Pounding Heartbeat Audio when Terror > 0.30!
        if (terrorLevel > 0.30f && lp.status == STATUS_ALIVE) {
            heartbeatTimer -= dt;
            if (heartbeatTimer <= 0f) {
                heartbeatTimer = 60.0f / Math.max(heartBpm, 70);
                audio.play(AudioEngine.SFX_HEARTBEAT, (terrorLevel - 0.22f) * 0.95f, 0.95f + terrorLevel * 0.15f);
            }
        }

        // 6. Dinosaur Electromagnetic Flashlight Flicker + Heavy Stomping Footsteps!
        if (nearestDino > 0.28f) {
            if (rng.nextFloat() < dt * (2.5f + nearestDino * 7.5f)) {
                flashlightFlickerMul = (rng.nextFloat() < 0.45f) ? 0.12f : 0.45f;
                if (lp.flashlightOn) audio.play(AudioEngine.SFX_FLASH_FLICKER, 0.45f, 1.0f);
            } else {
                flashlightFlickerMul = Math3D.lerp(flashlightFlickerMul, 1.0f, dt * 10.0f);
            }
            dinoStepTimer -= dt;
            if (dinoStepTimer <= 0f) {
                dinoStepTimer = Math3D.lerp(0.95f, 0.42f, nearestDino);
                audio.play(AudioEngine.SFX_CREATURE_STEP, 0.35f + nearestDino * 0.60f, 0.85f + rng.nextFloat() * 0.2f);
                screenShake = Math.max(screenShake, nearestDino * 0.28f);
            }
        } else {
            flashlightFlickerMul = 1.0f;
        }
    }

    private float getNearestCreatureProximity(PlayerState p) {
        float best = 0f;
        for (EnemyState e : enemies) {
            if (e.kind != ENEMY_CREATURE) continue;
            float d = Math3D.dist(p.x, p.y, p.z, e.x, e.y, e.z);
            if (d < 16f) {
                best = Math.max(best, 1f - d / 16f);
            }
        }
        return best;
    }

    private void updateLocalPlayerPhysics(PlayerState p, float dt) {
        if (p.damageFlash > 0f) p.damageFlash = Math.max(0f, p.damageFlash - dt * 2.5f);
        if (p.poisonTimer > 0f) {
            p.poisonTimer -= dt;
            p.health -= dt * 4.5f;
        }
        if (p.coldTimer > 0f) p.coldTimer = Math.max(0f, p.coldTimer - dt);
        if (p.abruptVoiceCutoff > 0f) p.abruptVoiceCutoff = Math.max(0f, p.abruptVoiceCutoff - dt);

        // Calculate speed based on crouch, stealth, sprint, backpack weight, dual-carry bonus, sludge, poison
        p.stealthWalk = inputStealthLock && !inputSprintLock;
        p.sprinting = inputSprintLock && !p.crouching && p.totalWeightKg < 22f;

        float baseSpeed = 4.6f;
        if (p.crouching) baseSpeed = 2.35f;
        else if (p.stealthWalk) baseSpeed = 2.15f;
        else if (p.sprinting) baseSpeed = 6.75f;

        // Weight slowdown (heavy loot / fossils slow you down unless dual-carried!)
        float effectiveWeight = p.totalWeightKg;
        if (p.heldItemId >= 0) {
            LootItem held = findLoot(p.heldItemId);
            if (held != null && held.helperId >= 0) {
                effectiveWeight *= 0.45f; // Cooperative dual-carry makes Cores & Fossils much faster!
            }
        }
        float weightFactor = Math3D.clamp(1.0f - effectiveWeight * 0.022f, 0.42f, 1.0f);
        baseSpeed *= weightFactor;

        if (p.poisonTimer > 0f) baseSpeed *= 0.65f;
        if (p.coldTimer > 0f) baseSpeed *= 0.72f;

        // Check Água-Cimento shallow slowdown / deep sinking
        boolean inSludge = false;
        boolean inGrass = false;
        if (p.getSector() == FactoryMap.SECTOR_SUBSOIL) {
            for (FactoryMap.WaterPool wp : map.waterPools) {
                if (wp.kind == FactoryMap.WaterPool.KIND_CEMENT && wp.containsXZ(p.x, p.z) && p.y <= wp.surfaceY + 0.6f) {
                    float depth = wp.getDepth(p.x, p.z);
                    if (depth >= 0.70f) {
                        // DEEP ÁGUA-CIMENTO: Sinking!
                        inSludge = true;
                        baseSpeed *= 0.25f;
                        p.sinkDepth += dt * 0.55f;
                        p.y = wp.surfaceY - p.sinkDepth;
                        p.vy = 0f;
                        p.onGround = false;
                        p.abruptVoiceCutoff = 2.0f; // Abrupt voice cutoff while sinking!
                        if (p.sinkDepth >= 1.35f) {
                            eliminatePlayer(p, "Afundou na Água-Cimento do Subsolo");
                            return;
                        }
                    } else if (depth > 0.05f) {
                        inSludge = true;
                        baseSpeed *= 0.48f;
                        p.sinkDepth = Math.max(0f, p.sinkDepth - dt * 1.5f);
                    }
                }
            }
        } else {
            p.sinkDepth = 0f;
        }

        // Convert joystick input (X right, Y forward) to world XZ velocity using yaw
        float rad = p.yawDeg * Math3D.DEG2RAD;
        float fwdX = (float) Math.sin(rad);
        float fwdZ = (float) Math.cos(rad);
        float rightX = -fwdZ;
        float rightZ = fwdX;

        float mag = (float) Math.sqrt(inputMoveX * inputMoveX + inputMoveY * inputMoveY);
        float mx = inputMoveX, my = inputMoveY;
        if (mag > 1f) { mx /= mag; my /= mag; mag = 1f; }
        // If user gently pushes joystick (<0.45), treat as quiet stealth walk automatically!
        boolean slowMove = p.stealthWalk || p.crouching || (mag < 0.45f && !p.sprinting);

        float moveX = (rightX * mx + fwdX * my) * baseSpeed;
        float moveZ = (rightZ * mx + fwdZ * my) * baseSpeed;
        p.vx = moveX;
        p.vz = moveZ;

        // Horizontal movement with AABB sliding collision
        float radius = 0.42f;
        float height = p.crouching ? 1.15f : 1.78f;

        float nx = p.x + p.vx * dt;
        if (!collidesWorld(nx, p.y + 0.35f, p.z, radius, height - 0.35f)) {
            p.x = nx;
        } else {
            // Fragile fossil collision check when running into walls!
            checkFossilImpactDamage(p, Math.abs(p.vx));
        }
        float nz = p.z + p.vz * dt;
        if (!collidesWorld(p.x, p.y + 0.35f, nz, radius, height - 0.35f)) {
            p.z = nz;
        } else {
            checkFossilImpactDamage(p, Math.abs(p.vz));
        }

        // Vertical physics + Staircase ramps + Gravity
        if (p.sinkDepth <= 0.02f) {
            p.vy -= 18.5f * dt;
            float nextY = p.y + p.vy * dt;

            // Check walkable ramps first (smooth stair climbing!)
            float rampY = sampleRampHeight(p.x, p.z, p.y);
            boolean landed = false;
            if (!Float.isNaN(rampY) && nextY <= rampY + 0.25f && p.y >= rampY - 0.9f) {
                if (p.vy < -8.5f) onHardLanding(p, -p.vy);
                p.y = rampY;
                p.vy = 0f;
                p.onGround = true;
                landed = true;
            }

            if (!landed) {
                float floorY = findFloorBelow(p.x, p.y, p.z, radius);
                if (nextY <= floorY) {
                    if (p.vy < -9.0f) onHardLanding(p, -p.vy);
                    p.y = floorY;
                    p.vy = 0f;
                    p.onGround = true;
                } else {
                    p.y = nextY;
                    p.onGround = false;
                }
            }
            // Clamp to world safety bounds (supports Deep Abyssal Subsoil Floor 2 at Y=-14!)
            if (p.y < FactoryMap.Y_SUBSOIL_2 - 2.0f) {
                p.y = FactoryMap.Y_SUBSOIL_2;
                p.vy = 0f;
                p.onGround = true;
            }
        }

        // Check tall grass rustling on Ground Floor
        if (p.getSector() == FactoryMap.SECTOR_GROUND) {
            for (FactoryMap.GrassPatch gp : map.grassPatches) {
                float d = Math3D.distXZ(p.x, p.z, gp.cx, gp.cz);
                if (d < gp.radius) {
                    inGrass = true;
                    if (mag > 0.15f) gp.swayAmount = Math.min(1f, gp.swayAmount + dt * 4f);
                } else {
                    gp.swayAmount = Math.max(0f, gp.swayAmount - dt * 1.5f);
                }
            }
        }

        // Footsteps & acoustic noise calculation
        float horizSpeed = (float) Math.sqrt(p.vx * p.vx + p.vz * p.vz);
        float targetNoise = 0f;
        if (p.onGround && horizSpeed > 0.35f) {
            p.stepDistAccum += horizSpeed * dt;
            float stride = p.sprinting ? 2.15f : 1.75f;
            targetNoise = slowMove ? 0.14f : (p.sprinting ? 0.85f : 0.46f);
            if (inGrass && !slowMove) targetNoise = Math.max(targetNoise, 0.82f);
            if (inSludge) targetNoise = Math.max(targetNoise, 0.88f);

            if (p.stepDistAccum >= stride) {
                p.stepDistAccum = 0f;
                if (inSludge) {
                    audio.play(AudioEngine.SFX_STEP_SLUDGE, 0.72f, 0.9f + rng.nextFloat() * 0.2f);
                    emitAcousticEvent(p.x, p.y, p.z, 15.0f, p.id, "LAMA");
                } else if (inGrass) {
                    audio.play(AudioEngine.SFX_STEP_GRASS, slowMove ? 0.25f : 0.75f, 0.92f + rng.nextFloat() * 0.16f);
                    if (!slowMove) emitAcousticEvent(p.x, p.y, p.z, 16.0f, p.id, "MATO");
                } else {
                    audio.play(AudioEngine.SFX_STEP_CONCRETE, slowMove ? 0.18f : (p.sprinting ? 0.65f : 0.38f), 0.92f + rng.nextFloat() * 0.16f);
                    if (!slowMove) {
                        emitAcousticEvent(p.x, p.y, p.z, p.sprinting ? 14.0f : 7.5f, p.id, "PASSOS");
                    }
                }
            }
        }
        p.noiseLevel = Math3D.lerp(p.noiseLevel, targetNoise, dt * 6.0f);
    }

    private void onHardLanding(PlayerState p, float impactSpeed) {
        if (impactSpeed > 11.5f) {
            // Fell from Upper Floor straight to Ground Floor!
            float dmg = (impactSpeed - 10f) * 4.5f;
            p.health -= dmg;
            p.damageFlash = 1.0f;
            screenShake = 0.85f;
            p.abruptVoiceCutoff = 2.5f; // Voice cuts off abruptly on floor fall!
            audio.play(AudioEngine.SFX_COLLAPSE, 1.0f, 0.95f);
            emitAcousticEvent(p.x, p.y, p.z, 32.0f, p.id, "DESABAMENTO");
            showBanner("QUEDA NO TÉRREO! Estrondo alertou a Polícia!", 3.5f);
            checkFossilImpactDamage(p, impactSpeed);
            if (p.health <= 0f) {
                eliminatePlayer(p, "Caiu de um piso desabado dos Andares Superiores");
            }
        }
    }

    private void checkFossilImpactDamage(PlayerState p, float speed) {
        if (speed < 5.8f || p.heldItemId < 0) return;
        LootItem item = findLoot(p.heldItemId);
        if (item != null && item.type == LootItem.TYPE_FOSSIL_RARO) {
            item.applyDamage(0.18f);
            p.itemsRuined++;
            audio.play(AudioEngine.SFX_FOSSIL_CRACK, 0.85f, 1.0f);
            showBanner("FÓSSIL RACHADO! Valor caiu para R$ " + item.currentValue, 2.5f);
        }
    }

    private float sampleRampHeight(float x, float z, float curY) {
        float bestY = Float.NaN;
        float bestDiff = 2.2f;
        for (int i = 0; i < map.ramps.size(); i++) {
            float ry = map.ramps.get(i).sampleY(x, z);
            if (!Float.isNaN(ry)) {
                float diff = Math.abs(ry - curY);
                if (diff < bestDiff) {
                    bestDiff = diff;
                    bestY = ry;
                }
            }
        }
        return bestY;
    }

    private float findFloorBelow(float x, float curY, float z, float r) {
        float best = -999f;
        for (int i = 0; i < map.colliders.size(); i++) {
            Math3D.AABB b = map.colliders.get(i);
            if (!b.active) continue;
            if (x + r > b.minX && x - r < b.maxX && z + r > b.minZ && z - r < b.maxZ) {
                if (b.maxY <= curY + 0.55f && b.maxY > best) {
                    best = b.maxY;
                }
            }
        }
        return best;
    }

    private boolean collidesWorld(float x, float y, float z, float r, float h) {
        for (int i = 0; i < map.colliders.size(); i++) {
            Math3D.AABB b = map.colliders.get(i);
            if (b.intersects(x, y, z, r, h)) return true;
        }
        return false;
    }

    private void updateAllPlayerWeights() {
        for (PlayerState p : players) {
            if (!p.active) continue;
            float w = 0f;
            if (p.heldItemId >= 0) {
                LootItem it = findLoot(p.heldItemId);
                if (it != null) w += it.weightKg;
            }
            for (int bid : p.backpackIds) {
                LootItem it = findLoot(bid);
                if (it != null) w += it.weightKg;
            }
            p.totalWeightKg = w;
        }
    }

    /** Fragile Floor Slabs on Upper Floor: sums weights of ALL players on slab -> 3 warnings -> collapse to Ground! */
    private void updateFragileSlabs(float dt) {
        PlayerState lp = localPlayer();
        for (FactoryMap.FragileSlab slab : map.fragileSlabs) {
            if (slab.collapsed) continue;
            float totalWeight = 0f;
            int culpritId = -1;
            for (PlayerState p : players) {
                if (!p.active || p.status != STATUS_ALIVE) continue;
                if (Math.abs(p.y - slab.y) < 0.75f && slab.containsXZ(p.x, p.z)) {
                    // Each player adds 75kg body base mapped to loot scale: base 10 + carried kg!
                    // Multiple players standing together immediately stack weights!
                    totalWeight += (10.0f + p.totalWeightKg);
                    culpritId = p.id;
                }
            }
            slab.currentWeightKg = totalWeight;
            float limit = slab.getEffectiveLimitKg();

            if (totalWeight > limit * 0.65f) {
                float rate = (totalWeight > limit) ? 1.55f : 0.45f;
                slab.stress += dt * rate;
                int newStage = slab.warningStage;
                if (slab.stress >= 2.8f) newStage = 3;
                else if (slab.stress >= 1.5f) newStage = 2;
                else if (slab.stress >= 0.45f) newStage = 1;

                if (newStage > slab.warningStage) {
                    slab.warningStage = newStage;
                    float cx = (slab.minX + slab.maxX) * 0.5f;
                    float cz = (slab.minZ + slab.maxZ) * 0.5f;
                    if (newStage == 1) {
                        // Warning 1: Dust falling!
                        spawnBurstParticles(cx, slab.y - 0.1f, cz, FactoryMap.SECTOR_UPPER, 8, 0.72f, 0.68f, 0.62f, 0.7f);
                        audio.play3D(AudioEngine.SFX_CREAK, cx, slab.y, cz, lp.x, lp.y, lp.z, 18f, 0.45f);
                        if (culpritId == localPlayerId) showBanner("PISO FRÁGIL: Poeira caindo! Alivie o peso!", 2.0f);
                    } else if (newStage == 2) {
                        // Warning 2: Loud metallic creaks & cracks!
                        spawnBurstParticles(cx, slab.y - 0.1f, cz, FactoryMap.SECTOR_UPPER, 12, 0.65f, 0.55f, 0.48f, 0.9f);
                        audio.play3D(AudioEngine.SFX_CREAK, cx, slab.y, cz, lp.x, lp.y, lp.z, 22f, 0.95f);
                        if (culpritId == localPlayerId) {
                            screenShake = 0.4f;
                            showBanner("ESTALOS METÁLICOS! O piso vai desabar!", 2.0f);
                        }
                    } else if (newStage == 3) {
                        // Stage 3: COLLAPSE!
                        slab.collapsed = true;
                        if (slab.floorCollider != null) slab.floorCollider.active = false;
                        if (culpritId >= 0) players[culpritId].slabsBroken++;
                        spawnBurstParticles(cx, slab.y, cz, FactoryMap.SECTOR_UPPER, 16, 0.55f, 0.50f, 0.45f, 1.0f);
                        audio.play3D(AudioEngine.SFX_COLLAPSE, cx, slab.y, cz, lp.x, lp.y, lp.z, 32f, 1.0f);
                        emitAcousticEvent(cx, FactoryMap.Y_GROUND, cz, 35.0f, culpritId, "DESABAMENTO");
                    }
                }
            } else {
                slab.stress = Math.max(0f, slab.stress - dt * 0.25f);
            }
        }
    }

    /** CO2 crouch suffocation, N2 cold damage, Chemical Lake vapor + filter drain, Radiation + Geiger counter. */
    private void updateEnvironmentalHazards(float dt) {
        PlayerState lp = localPlayer();
        for (PlayerState p : players) {
            if (!p.active || p.status != STATUS_ALIVE) continue;
            int sec = p.getSector();
            float headY = p.y + p.getEyeHeight();

            // 1. CO2 & N2 Gas Zones (Upper Floor)
            boolean inCO2 = false;
            boolean inN2 = false;
            if (sec == FactoryMap.SECTOR_UPPER) {
                for (FactoryMap.GasZone gz : map.gasZones) {
                    if (gz.type == FactoryMap.GasZone.TYPE_CO2) {
                        // CO2 is invisible & heavier than air -> suffocates ONLY when head is low (crouched on floor)!
                        if (gz.contains(p.x, headY, p.z)) {
                            inCO2 = true;
                        }
                    } else if (gz.type == FactoryMap.GasZone.TYPE_N2) {
                        if (gz.contains(p.x, p.y + 0.8f, p.z)) {
                            inN2 = true;
                        }
                    }
                }
            }

            if (inCO2) {
                p.co2Level = Math.min(100f, p.co2Level + dt * 26.0f);
                p.co2BreathTimer -= dt;
                if (p.id == localPlayerId && p.co2BreathTimer <= 0f) {
                    p.co2BreathTimer = 1.6f;
                    audio.play(AudioEngine.SFX_CO2_BREATH, 0.75f, 1.0f);
                    if (p.co2Level > 35f) {
                        showBanner("SUFOCAÇÃO POR CO2! Levante-se ou suba em uma caixa!", 2.2f);
                    }
                }
                if (p.co2Level >= 100f) {
                    p.health -= dt * 22f;
                    if (p.health <= 0f) eliminatePlayer(p, "Sufocou silenciosamente no gás CO2");
                }
            } else {
                p.co2Level = Math.max(0f, p.co2Level - dt * 30.0f);
            }

            if (inN2) {
                p.coldTimer = 1.5f;
                p.health -= dt * 10.5f;
                p.damageFlash = Math.max(p.damageFlash, 0.35f);
                if (p.id == localPlayerId && rng.nextFloat() < dt * 1.4f) {
                    audio.play(AudioEngine.SFX_GAS_HISS, 0.5f, 1.1f);
                }
                if (p.health <= 0f) eliminatePlayer(p, "Congelado pelo vazamento de Nitrogênio Líquido");
            }

            // 2. Subsoil Radiation, Água-Cimento & Chemical Lakes
            float radRate = 0f;
            boolean inChemVapor = false;
            if (sec == FactoryMap.SECTOR_SUBSOIL) {
                radRate = 0.6f; // faint background subsoil radiation
                for (FactoryMap.WaterPool wp : map.waterPools) {
                    if (wp.kind == FactoryMap.WaterPool.KIND_CEMENT && wp.containsXZ(p.x, p.z) && p.y <= wp.surfaceY + 0.8f) {
                        radRate += 5.5f;
                    } else if (wp.kind == FactoryMap.WaterPool.KIND_CHEMICAL) {
                        float dx = Math.max(0f, Math.max(wp.minX - p.x, p.x - wp.maxX));
                        float dz = Math.max(0f, Math.max(wp.minZ - p.z, p.z - wp.maxZ));
                        float distEdge = (float) Math.sqrt(dx * dx + dz * dz);
                        if (distEdge < 1.8f) {
                            inChemVapor = true;
                            radRate += 8.0f;
                            if (wp.containsXZ(p.x, p.z) && p.y <= wp.surfaceY + 0.35f) {
                                // Stepped directly into corrosive chemical lake!
                                p.health -= dt * 24.0f;
                                p.damageFlash = 0.7f;
                            }
                        }
                    }
                }
                // Radiation from nearby Creatures
                float cProx = getNearestCreatureProximity(p);
                radRate += cProx * 10.5f;
            }

            // Mask Filter mitigation!
            if (inChemVapor || radRate > 3.0f) {
                if (p.filterDurability > 0f) {
                    float drain = inChemVapor ? 14.0f : 4.0f;
                    p.filterDurability -= dt * drain;
                    radRate *= 0.22f; // Filter blocks 78% of radiation & all vapor burns!
                    if (p.filterDurability <= 0f) {
                        if (p.filterCount > 0) {
                            p.filterCount--;
                            p.filterDurability = 100f;
                            if (p.id == localPlayerId) showBanner("Filtro de máscara trocado automaticamente! Restam: " + p.filterCount, 2.5f);
                        } else {
                            p.filterDurability = 0f;
                            if (p.id == localPlayerId) showBanner("FILTROS ESGOTADOS! Vapor corrosivo e radiação ativos!", 2.8f);
                        }
                    }
                } else if (inChemVapor) {
                    p.health -= dt * 11.0f;
                    p.damageFlash = Math.max(p.damageFlash, 0.45f);
                }
            }

            if (radRate > 0f) {
                p.radiation = Math.min(100f, p.radiation + radRate * dt);
                p.peakRadiation = Math.max(p.peakRadiation, p.radiation);
                if (p.radiation >= 100f) {
                    p.health -= dt * 16.0f;
                    if (p.health <= 0f) eliminatePlayer(p, "Dose letal de radiação no Subsolo");
                }
            } else {
                p.radiation = Math.max(0f, p.radiation - dt * 1.5f);
            }

            if (p.health <= 0f && p.status == STATUS_ALIVE) {
                eliminatePlayer(p, "Sucumbiu aos perigos químicos da Zepasa");
            }

            // 3. Single Contador Geiger clicking (warns of radiation & creatures, BUT attracts enemies if left ON!)
            if (p.hasGeiger && p.geigerOn) {
                float intensity = Math3D.clamp(radRate / 12.0f + getNearestCreatureProximity(p), 0.08f, 1.0f);
                p.geigerClickTimer -= dt;
                if (p.geigerClickTimer <= 0f) {
                    p.geigerClickTimer = Math3D.lerp(0.55f, 0.055f, intensity);
                    audio.play3D(AudioEngine.SFX_GEIGER, p.x, p.y, p.z, lp.x, lp.y, lp.z, 16f, 0.55f + intensity * 0.4f);
                    if (intensity > 0.30f) {
                        // Geiger clicks attract Creatures & Police if you don't turn it OFF!
                        emitAcousticEvent(p.x, p.y, p.z, 7.5f + intensity * 9.0f, p.id, "GEIGER");
                    }
                }
            }
        }
    }

    /** Subsoil ceiling infiltration drips (sparks + computer water damage) & ceiling collapses blocking main stair! */
    private void updateDripsAndCollapses(float dt) {
        PlayerState lp = localPlayer();
        boolean anyInSubsoil = false;
        for (PlayerState p : players) {
            if (p.active && p.status == STATUS_ALIVE && p.getSector() == FactoryMap.SECTOR_SUBSOIL) {
                anyInSubsoil = true;
                break;
            }
        }

        // Infiltration drips
        for (FactoryMap.DripZone dz : map.dripZones) {
            if (dz.sparkFlash > 0f) dz.sparkFlash = Math.max(0f, dz.sparkFlash - dt * 4.0f);
            dz.dropTimer -= dt;
            if (dz.dropTimer <= 0f) {
                dz.dropY -= dt * 7.5f;
                if (dz.dropY <= dz.floorY) {
                    dz.dropY = dz.ceilingY;
                    dz.dropTimer = 0.8f + rng.nextFloat() * 1.4f;
                    if (lp.getSector() == FactoryMap.SECTOR_SUBSOIL) {
                        audio.play3D(AudioEngine.SFX_DRIP, dz.x, dz.floorY, dz.z, lp.x, lp.y, lp.z, 14f, 0.35f);
                    }
                    if (dz.overElectricPanel && rng.nextFloat() < 0.42f) {
                        dz.sparkFlash = 1.0f;
                        spawnBurstParticles(dz.x, dz.floorY + 1.2f, dz.z, FactoryMap.SECTOR_SUBSOIL, 6, 1.0f, 0.85f, 0.35f, 1.0f);
                        audio.play3D(AudioEngine.SFX_SPARK, dz.x, dz.floorY, dz.z, lp.x, lp.y, lp.z, 18f, 0.6f);
                    }
                    // Damage preserved computers exposed to ceiling drips!
                    for (LootItem it : lootItems) {
                        if (!it.pickedUp && !it.extracted && it.type == LootItem.TYPE_COMPUTADOR && it.sector == FactoryMap.SECTOR_SUBSOIL) {
                            if (Math3D.distXZ(it.x, it.z, dz.x, dz.z) < 1.8f) {
                                it.applyDamage(0.06f);
                                it.waterDamaged = true;
                            }
                        }
                    }
                    for (FactoryMap.ComputerTerminal ct : map.terminals) {
                        if (ct.sector == FactoryMap.SECTOR_SUBSOIL && Math3D.distXZ(ct.x, ct.z, dz.x, dz.z) < 1.8f) {
                            if (worldTime > 75f) ct.damagedByWater = true;
                        }
                    }
                }
            }
        }

        // Subsoil Ceiling Collapses (gradually destabilize once players explore Subsoil)
        if (anyInSubsoil) subsoilTimeAccum += dt;
        for (FactoryMap.CollapseZone cz : map.collapseZones) {
            if (cz.collapsed) continue;
            float triggerAt = cz.blocksMainStair ? 65.0f : 110.0f;
            if (subsoilTimeAccum >= triggerAt) {
                cz.timer += dt;
                int nextStage = (cz.timer >= 6.0f) ? 3 : (cz.timer >= 3.0f ? 2 : 1);
                if (nextStage > cz.warningStage) {
                    cz.warningStage = nextStage;
                    if (nextStage == 1) {
                        spawnBurstParticles(cz.cx, cz.y + 4.5f, cz.cz, FactoryMap.SECTOR_SUBSOIL, 10, 0.55f, 0.54f, 0.50f, 0.8f);
                        if (lp.getSector() == FactoryMap.SECTOR_SUBSOIL) {
                            showBanner("ALERTA NO SUBSOLO: Poeira caindo do teto da escada!", 2.8f);
                        }
                    } else if (nextStage == 2) {
                        audio.play3D(AudioEngine.SFX_CREAK, cz.cx, cz.y + 3f, cz.cz, lp.x, lp.y, lp.z, 30f, 0.95f);
                        if (lp.getSector() == FactoryMap.SECTOR_SUBSOIL) {
                            screenShake = 0.55f;
                            showBanner("TETO RACHANDO! Desabamento iminente na escada principal!", 2.8f);
                        }
                    } else if (nextStage == 3) {
                        cz.collapsed = true;
                        if (cz.blockerCollider != null) cz.blockerCollider.active = true;
                        spawnBurstParticles(cz.cx, cz.y + 2.0f, cz.cz, FactoryMap.SECTOR_SUBSOIL, 18, 0.45f, 0.44f, 0.42f, 1.0f);
                        audio.play3D(AudioEngine.SFX_COLLAPSE, cz.cx, cz.y, cz.cz, lp.x, lp.y, lp.z, 38f, 1.0f);
                        emitAcousticEvent(cz.cx, cz.y, cz.cz, 34.0f, -1, "DESABAMENTO_SUBSOLO");
                        if (lp.getSector() == FactoryMap.SECTOR_SUBSOIL) {
                            screenShake = 1.0f;
                            showBanner(cz.blocksMainStair
                                    ? "ESCADA PRINCIPAL BLOQUEADA! Use a Escada Alternativa (Noroeste)!"
                                    : "DESABAMENTO NO SUBSOLO! Tremores danificam fósseis soltos!", 4.5f);
                        }
                        // Tremor cracks any carried or ground Fossils in Subsoil!
                        for (LootItem it : lootItems) {
                            if (it.type == LootItem.TYPE_FOSSIL_RARO && it.sector == FactoryMap.SECTOR_SUBSOIL && !it.extracted) {
                                it.applyDamage(0.15f);
                                audio.play3D(AudioEngine.SFX_FOSSIL_CRACK, it.x, it.y, it.z, lp.x, lp.y, lp.z, 22f, 0.8f);
                            }
                        }
                    }
                }
            }
        }
    }

    private void updateDripVisualsOnly(float dt) {
        for (FactoryMap.DripZone dz : map.dripZones) {
            if (dz.sparkFlash > 0f) dz.sparkFlash = Math.max(0f, dz.sparkFlash - dt * 4f);
            dz.dropY -= dt * 7.5f;
            if (dz.dropY <= dz.floorY) dz.dropY = dz.ceilingY;
        }
    }

    private void updateLocalCarriedItems() {
        for (LootItem it : lootItems) {
            if (it.pickedUp && it.carrierId >= 0 && it.carrierId < MAX_PLAYERS) {
                PlayerState c = players[it.carrierId];
                float rad = c.yawDeg * Math3D.DEG2RAD;
                it.x = c.x + (float) Math.sin(rad) * 0.7f;
                it.y = c.y + c.getEyeHeight() - 0.35f;
                it.z = c.z + (float) Math.cos(rad) * 0.7f;
                it.sector = c.getSector();
            }
        }
    }

    private void updateLootItems(float dt) {
        PlayerState lp = localPlayer();
        for (LootItem it : lootItems) {
            if (it.extracted || it.sunk) continue;
            if (it.pickedUp && it.carrierId >= 0) {
                PlayerState c = players[it.carrierId];
                float rad = c.yawDeg * Math3D.DEG2RAD;
                it.x = c.x + (float) Math.sin(rad) * 0.65f;
                it.y = c.y + c.getEyeHeight() - 0.35f;
                it.z = c.z + (float) Math.cos(rad) * 0.65f;
                it.sector = c.getSector();
                // Check dual-carry helper distance
                if (it.helperId >= 0) {
                    PlayerState h = players[it.helperId];
                    if (!h.active || h.status != STATUS_ALIVE || Math3D.dist(c.x, c.y, c.z, h.x, h.y, h.z) > 3.6f) {
                        it.helperId = -1;
                    }
                }
            } else if (!it.sealedInChamber) {
                // Thrown/dropped item gravity physics!
                if (Math.abs(it.vx) > 0.05f || Math.abs(it.vz) > 0.05f || it.vy != 0f) {
                    it.vy -= 16.0f * dt;
                    it.x += it.vx * dt;
                    it.z += it.vz * dt;
                    it.y += it.vy * dt;
                    it.vx *= (1f - dt * 2.5f);
                    it.vz *= (1f - dt * 2.5f);

                    float fy = findFloorBelow(it.x, it.y + 0.2f, it.z, 0.25f);
                    if (it.y <= fy + 0.2f) {
                        float impact = Math.abs(it.vy);
                        it.y = fy + 0.2f;
                        it.vy = 0f;
                        it.vx *= 0.2f;
                        it.vz *= 0.2f;
                        it.sector = FactoryMap.sectorFromY(it.y);
                        if (impact > 3.5f) {
                            audio.play3D(AudioEngine.SFX_PICKUP, it.x, it.y, it.z, lp.x, lp.y, lp.z, 18f, 0.7f);
                            emitAcousticEvent(it.x, it.y, it.z, 13.0f, -1, "ITEM_CAIU");
                            if (it.type == LootItem.TYPE_FOSSIL_RARO) {
                                it.applyDamage(0.30f);
                                audio.play3D(AudioEngine.SFX_FOSSIL_CRACK, it.x, it.y, it.z, lp.x, lp.y, lp.z, 20f, 0.9f);
                                showBanner("FÓSSIL CAIU E RACHOU! Valor: R$ " + it.currentValue, 2.5f);
                            }
                            if (it.type == LootItem.TYPE_RELOGIO_OURO && it.hasWatchAlarm) {
                                it.alarmTimer = 5.5f;
                                audio.play3D(AudioEngine.SFX_WATCH_ALARM, it.x, it.y, it.z, lp.x, lp.y, lp.z, 24f, 0.95f);
                                emitAcousticEvent(it.x, it.y, it.z, 22.0f, -1, "ALARME");
                                showBanner("ALARME DO RELÓGIO DE OURO DISPAROU!", 2.5f);
                            }
                        }
                    }

                    // Check if dropped item sinks forever in Água-Cimento!
                    if (it.sector == FactoryMap.SECTOR_SUBSOIL) {
                        for (FactoryMap.WaterPool wp : map.waterPools) {
                            if (wp.kind == FactoryMap.WaterPool.KIND_CEMENT && wp.getDepth(it.x, it.z) >= 0.65f && it.y <= wp.surfaceY + 0.45f) {
                                it.sunk = true;
                                totalLostValue += it.baseValue;
                                audio.play3D(AudioEngine.SFX_STEP_SLUDGE, it.x, it.y, it.z, lp.x, lp.y, lp.z, 18f, 0.8f);
                                showBanner(it.name + " AFUNDOU NA ÁGUA-CIMENTO!", 3.0f);
                            }
                        }
                    }
                }
            }

            // Gold watch ticking & active alarm ringing
            if (it.type == LootItem.TYPE_RELOGIO_OURO && it.alarmTimer > 0f) {
                it.alarmTimer -= dt;
                it.tickTimer -= dt;
                if (it.tickTimer <= 0f) {
                    it.tickTimer = 1.1f;
                    audio.play3D(AudioEngine.SFX_WATCH_ALARM, it.x, it.y, it.z, lp.x, lp.y, lp.z, 22f, 0.7f);
                    emitAcousticEvent(it.x, it.y, it.z, 18.0f, it.carrierId, "ALARME");
                }
            }
        }
    }

    /** Police (Ground ONLY), Snakes (Upper ONLY, frozen near N2), Radiation Creatures (Subsoil ONLY, retreat at daylight!). */
    private void updateEnemies(float dt) {
        PlayerState lp = localPlayer();
        for (EnemyState e : enemies) {
            e.animPhase += dt * 5.0f;
            if (e.attackCooldown > 0f) e.attackCooldown -= dt;
            if (e.alertSoundCooldown > 0f) e.alertSoundCooldown -= dt;

            if (e.kind == ENEMY_POLICE) {
                updatePoliceAI(e, dt, lp);
            } else if (e.kind == ENEMY_SNAKE) {
                updateSnakeAI(e, dt, lp);
            } else if (e.kind == ENEMY_CREATURE) {
                updateCreatureAI(e, dt, lp);
            }
        }
    }

    private void updatePoliceAI(EnemyState e, float dt, PlayerState lp) {
        // Vision check against ALIVE players INSIDE the Ground Floor (Z < 15.2f — Front Yard is a SAFE ZONE!)
        for (PlayerState p : players) {
            if (!p.active || p.status != STATUS_ALIVE || p.getSector() != FactoryMap.SECTOR_GROUND) continue;
            if (p.z > 15.2f) continue; // Safe exterior front yard!
            float d = Math3D.dist(e.x, e.y, e.z, p.x, p.y, p.z);
            float sightRange = p.flashlightOn ? 14.5f : (p.crouching ? 6.2f : 9.8f);
            if (d < sightRange) {
                float dx = (p.x - e.x) / Math.max(d, 0.01f);
                float dz = (p.z - e.z) / Math.max(d, 0.01f);
                float fx = (float) Math.sin(e.yawDeg * Math3D.DEG2RAD);
                float fz = (float) Math.cos(e.yawDeg * Math3D.DEG2RAD);
                float dot = dx * fx + dz * fz;
                if ((dot > 0.55f || d < 2.6f) && !map.isOccluded(e.x, e.y + 1.5f, e.z, p.x, p.y + p.getEyeHeight(), p.z)) {
                    if (e.aiState == AI_PATROL) {
                        // Progressive suspicion: investigate first & warn player instead of instant unfair chase!
                        e.aiState = AI_INVESTIGATE;
                        e.targetX = p.x; e.targetY = p.y; e.targetZ = p.z;
                        e.stateTimer = 4.5f;
                        e.attackCooldown = 1.2f; // Grace timer before full chase!
                        if (p.id == localPlayerId) {
                            showBanner("⚠ POLÍCIA TE VIU! Esconda-se ou desligue a lanterna!", 2.2f);
                        }
                    } else if (e.aiState == AI_INVESTIGATE && e.attackCooldown <= 0f) {
                        e.aiState = AI_CHASE;
                        e.targetPlayerId = p.id;
                        e.targetX = p.x; e.targetY = p.y; e.targetZ = p.z;
                        e.stateTimer = 7.0f;
                        e.attackCooldown = 1.1f; // Brief grace before cuffs lock!
                        p.policeAlerts++;
                        if (e.alertSoundCooldown <= 0f) {
                            e.alertSoundCooldown = 5.0f;
                            audio.play3D(AudioEngine.SFX_POLICE_ALERT, e.x, e.y, e.z, lp.x, lp.y, lp.z, 28f, 0.90f);
                        }
                        if (p.id == localPlayerId) showBanner("POLÍCIA EM PERSEGUIÇÃO! Corra para fora ou suba as escadas!", 2.8f);
                        for (EnemyState other : enemies) {
                            if (other.kind == ENEMY_POLICE && other.id != e.id && other.aiState == AI_PATROL) {
                                other.aiState = AI_INVESTIGATE;
                                other.targetX = p.x; other.targetY = p.y; other.targetZ = p.z;
                                other.stateTimer = 6.5f;
                            }
                        }
                    } else if (e.aiState == AI_CHASE) {
                        e.targetPlayerId = p.id;
                        e.targetX = p.x; e.targetY = p.y; e.targetZ = p.z;
                        e.stateTimer = 6.5f;
                    }
                }
            }
        }

        // Balanced speed: slower than player walk (4.6) & sprint (6.75) so escaping is ALWAYS fair & fun!
        float speed = (e.aiState == AI_CHASE) ? 3.85f : (e.aiState == AI_INVESTIGATE ? 2.65f : 1.85f);
        if (e.aiState == AI_CHASE && e.targetPlayerId >= 0) {
            PlayerState tp = players[e.targetPlayerId];
            if (!tp.active || tp.status != STATUS_ALIVE || tp.getSector() != FactoryMap.SECTOR_GROUND || tp.z > 15.2f) {
                e.aiState = AI_PATROL;
                e.targetPlayerId = -1;
            } else {
                e.targetX = tp.x; e.targetZ = Math.min(tp.z, 14.2f);
                if (Math3D.distXZ(e.x, e.z, tp.x, tp.z) < 1.25f) {
                    if (e.attackCooldown <= 0f) {
                        arrestPlayer(tp);
                        e.aiState = AI_PATROL;
                        e.targetPlayerId = -1;
                        return;
                    } else {
                        tp.damageFlash = 0.6f;
                        if (tp.id == localPlayerId) showBanner("POLICIAL QUASE TE AGARROU! CORRA!", 1.2f);
                    }
                }
            }
            e.stateTimer -= dt;
            if (e.stateTimer <= 0f) e.aiState = AI_PATROL;
        } else if (e.aiState == AI_INVESTIGATE) {
            e.stateTimer -= dt;
            if (Math3D.distXZ(e.x, e.z, e.targetX, e.targetZ) < 1.2f || e.stateTimer <= 0f) {
                e.aiState = AI_PATROL;
            }
        } else {
            float[] wp = e.waypoints[e.wpIdx];
            e.targetX = wp[0]; e.targetZ = wp[2];
            if (Math3D.distXZ(e.x, e.z, e.targetX, e.targetZ) < 1.0f) {
                e.wpIdx = (e.wpIdx + 1) % e.waypoints.length;
            }
        }

        // Keep Police strictly inside factory interior (never entering Safe Yard Z > 14.5!)
        e.targetZ = Math.min(e.targetZ, 14.2f);
        moveEnemyHoriz(e, speed, dt);
        e.z = Math.min(e.z, 14.4f);
        e.y = FactoryMap.Y_GROUND;
    }

    private void updateSnakeAI(EnemyState e, float dt, PlayerState lp) {
        // Mandatory GDD interaction: Liquid Nitrogen cold slows/paralyzes Snakes!
        boolean frozen = false;
        for (FactoryMap.GasZone gz : map.gasZones) {
            if (gz.type == FactoryMap.GasZone.TYPE_N2) {
                if (Math3D.distXZ(e.x, e.z, gz.cx, gz.cz) < gz.radius + 1.5f) {
                    frozen = true;
                    break;
                }
            }
        }
        if (frozen) {
            e.aiState = AI_FROZEN;
            return;
        } else if (e.aiState == AI_FROZEN) {
            e.aiState = AI_PATROL;
        }

        // Detect close players on the SAME Upper Floor level
        for (PlayerState p : players) {
            if (!p.active || p.status != STATUS_ALIVE || p.getSector() != FactoryMap.SECTOR_UPPER) continue;
            if (Math.abs(p.y - e.y) > 3.0f) continue;
            float d = Math3D.distXZ(e.x, e.z, p.x, p.z);
            if (d < 4.5f) {
                e.aiState = AI_CHASE;
                e.targetPlayerId = p.id;
                e.targetX = p.x; e.targetZ = p.z;
                e.stateTimer = 4.5f;
            }
            if (d < 1.25f && e.attackCooldown <= 0f) {
                e.attackCooldown = 2.6f;
                p.poisonTimer = 4.5f;
                p.health -= 18f;
                p.damageFlash = 0.85f;
                p.snakeBites++;
                audio.play3D(AudioEngine.SFX_SNAKE_HISS, e.x, e.y, e.z, lp.x, lp.y, lp.z, 16f, 0.95f);
                if (p.id == localPlayerId) showBanner("PICADA DE COBRA! Veneno e lentidão!", 2.5f);
                if (p.health <= 0f) eliminatePlayer(p, "Envenenado por cobras dos Andares Superiores");
            }
        }

        float speed = (e.aiState == AI_CHASE) ? 3.4f : 1.1f;
        if (e.aiState == AI_CHASE) {
            e.stateTimer -= dt;
            if (e.stateTimer <= 0f) e.aiState = AI_PATROL;
        } else {
            float[] wp = e.waypoints[e.wpIdx];
            e.targetX = wp[0]; e.targetZ = wp[2];
            if (Math3D.distXZ(e.x, e.z, e.targetX, e.targetZ) < 0.8f) {
                e.wpIdx = (e.wpIdx + 1) % e.waypoints.length;
            }
        }
        moveEnemyHoriz(e, speed, dt);
        e.y = e.waypoints[0][1];
    }

    private void updateCreatureAI(EnemyState e, float dt, PlayerState lp) {
        // Detect nearby Subsoil players
        for (PlayerState p : players) {
            if (!p.active || p.status != STATUS_ALIVE || p.getSector() != FactoryMap.SECTOR_SUBSOIL) continue;
            float d = Math3D.dist(e.x, e.y, e.z, p.x, p.y, p.z);
            float senseDist = p.flashlightOn ? 14.0f : 8.5f;
            if (d < senseDist && !map.isOccluded(e.x, e.y + 1.4f, e.z, p.x, p.y + 1.2f, p.z)) {
                if (e.aiState != AI_CHASE && e.alertSoundCooldown <= 0f) {
                    e.alertSoundCooldown = 4.5f;
                    audio.play3D(AudioEngine.SFX_CREATURE_ROAR, e.x, e.y, e.z, lp.x, lp.y, lp.z, 28f, 1.0f);
                }
                e.aiState = AI_CHASE;
                e.targetPlayerId = p.id;
                e.targetX = p.x; e.targetY = p.y; e.targetZ = p.z;
                e.stateTimer = 9.0f;
            }
            if (d < 1.65f && e.attackCooldown <= 0f) {
                e.attackCooldown = 1.6f;
                p.health -= 42f;
                p.radiation = Math.min(100f, p.radiation + 18f);
                p.damageFlash = 1.0f;
                screenShake = 0.7f;
                audio.play3D(AudioEngine.SFX_CREATURE_ROAR, e.x, e.y, e.z, lp.x, lp.y, lp.z, 28f, 1.0f);
                if (p.id == localPlayerId) showBanner("ATAQUE DE CRIATURA RADIOATIVA!", 2.4f);
                if (p.health <= 0f) eliminatePlayer(p, "Eliminado por uma Criatura da Radiação no Subsolo");
            }
        }

        // NATURAL BOUNDARY: Creatures fear the sunlit fresh air of the Ground Floor!
        // If target retreats up the stairs toward Térreo (y > -3.2f), Creature halts and retreats!
        if (e.aiState == AI_CHASE && e.targetPlayerId >= 0) {
            PlayerState tp = players[e.targetPlayerId];
            if (!tp.active || tp.status != STATUS_ALIVE || tp.y > -3.2f) {
                if (tp.active && tp.y > -3.2f && tp.id == localPlayerId) {
                    showBanner("A Criatura recuou da luz do Térreo — cuidado com a Polícia!", 3.2f);
                }
                e.aiState = AI_RETREAT;
                e.targetPlayerId = -1;
                e.targetX = e.waypoints[0][0];
                e.targetZ = e.waypoints[0][2];
                e.stateTimer = 5.0f;
            } else {
                e.targetX = tp.x; e.targetY = tp.y; e.targetZ = tp.z;
            }
            e.stateTimer -= dt;
            if (e.stateTimer <= 0f) e.aiState = AI_PATROL;
        } else if (e.aiState == AI_RETREAT || e.aiState == AI_INVESTIGATE) {
            e.stateTimer -= dt;
            if (Math3D.distXZ(e.x, e.z, e.targetX, e.targetZ) < 1.5f || e.stateTimer <= 0f) {
                e.aiState = AI_PATROL;
            }
        } else {
            float[] wp = e.waypoints[e.wpIdx];
            e.targetX = wp[0]; e.targetY = wp[1]; e.targetZ = wp[2];
            if (Math3D.distXZ(e.x, e.z, e.targetX, e.targetZ) < 1.5f) {
                e.wpIdx = (e.wpIdx + 1) % e.waypoints.length;
            }
        }

        float speed = (e.aiState == AI_CHASE) ? 5.6f : (e.aiState == AI_RETREAT ? 4.2f : 2.8f);
        moveEnemyHoriz(e, speed, dt);
        // Smooth vertical adjustment across Subsoil 1 (-7.0), Fossil Pit (-9.5), and Abyssal Subsoil 2 (-14.0)
        float targetY;
        if (e.id == 23) targetY = FactoryMap.Y_SUBSOIL_2;
        else targetY = (e.z > 14.5f) ? FactoryMap.Y_FOSSIL_PIT : FactoryMap.Y_SUBSOIL;
        e.y = Math3D.lerp(e.y, targetY, dt * 4f);
    }

    private void moveEnemyHoriz(EnemyState e, float speed, float dt) {
        float dx = e.targetX - e.x;
        float dz = e.targetZ - e.z;
        float dist = (float) Math.sqrt(dx * dx + dz * dz);
        if (dist < 0.05f) return;
        dx /= dist; dz /= dist;
        e.yawDeg = (float) Math.toDegrees(Math.atan2(dx, dz));
        float step = Math.min(dist, speed * dt);
        float lim = map.halfW - 1.5f;
        float nx = Math3D.clamp(e.x + dx * step, -lim, lim);
        float nz = Math3D.clamp(e.z + dz * step, -24.5f, 22.5f);
        if (!collidesWorld(nx, e.y + 0.5f, e.z, 0.45f, 1.3f)) e.x = nx;
        if (!collidesWorld(e.x, e.y + 0.5f, nz, 0.45f, 1.3f)) e.z = nz;
    }

    public void arrestPlayer(PlayerState p) {
        if (p.status != STATUS_ALIVE) return;
        dropAllItemsOf(p);
        p.status = STATUS_ARRESTED;
        p.causeOfLoss = "Preso pela Polícia no Térreo";
        p.spectatorCamIndex = 0;
        if (p.id == localPlayerId) {
            audio.play(AudioEngine.SFX_POLICE_ALERT, 1.0f, 0.9f);
            showBanner("VOCÊ FOI PRESO! Entrando nas Câmeras de Segurança da Zepasa (Use o Rádio)!", 5.0f);
        }
    }

    public void eliminatePlayer(PlayerState p, String reason) {
        if (p.status != STATUS_ALIVE) return;
        dropAllItemsOf(p);
        p.status = STATUS_ELIMINATED;
        p.causeOfLoss = reason;
        p.spectatorCamIndex = 6; // Start on Subsoil CCTV
        if (p.id == localPlayerId) {
            audio.play(AudioEngine.SFX_CREATURE_ROAR, 0.9f, 0.8f);
            showBanner("ELIMINADO: " + reason + " — Modo Espectador CCTV ativado!", 5.0f);
        }
    }

    private void dropAllItemsOf(PlayerState p) {
        if (p.heldItemId >= 0) {
            LootItem it = findLoot(p.heldItemId);
            if (it != null) {
                it.pickedUp = false;
                it.carrierId = -1;
                it.helperId = -1;
                it.x = p.x; it.y = p.y + 0.3f; it.z = p.z;
            }
            p.heldItemId = -1;
        }
        for (int bid : p.backpackIds) {
            LootItem it = findLoot(bid);
            if (it != null) {
                it.pickedUp = false;
                it.carrierId = -1;
                it.x = p.x + rng.nextFloat() - 0.5f;
                it.y = p.y + 0.3f;
                it.z = p.z + rng.nextFloat() - 0.5f;
            }
        }
        p.backpackIds.clear();
        p.totalWeightKg = 0f;
    }

    /** Compute contextual interactive target directly in front of player. */
    private void computeContextPrompt(PlayerState p) {
        contextPrompt = "";
        contextKind = 0;
        contextTargetId = -1;
        if (p.status != STATUS_ALIVE) return;

        // 1. Extraction Van at Ground Yard (Z ~ 24.5)
        if (p.getSector() == FactoryMap.SECTOR_GROUND && Math3D.dist(p.x, p.y, p.z, map.extractX, map.extractY, map.extractZ) < 4.5f) {
            contextPrompt = "ACIONAR FUGA / EXTRAIR EQUIPE";
            contextKind = 4;
            contextTargetId = 0;
            return;
        }

        // 2. Sealed Vacuum Chambers ("PSSSHHH!")
        for (FactoryMap.VacuumChamber vc : map.vacuumChambers) {
            if (vc.sealed && Math3D.dist(p.x, p.y, p.z, vc.x, vc.y, vc.z) < 3.0f) {
                contextPrompt = "ROMPER CÂMARA A VÁCUO (BARULHO!)";
                contextKind = 2;
                contextTargetId = vc.id;
                return;
            }
        }

        // 3. Preserved Computer Terminals (Lore & Vault Map)
        for (FactoryMap.ComputerTerminal ct : map.terminals) {
            if (Math3D.dist(p.x, p.y, p.z, ct.x, ct.y, ct.z) < 2.8f) {
                contextPrompt = ct.poweredOn ? "LER ARQUIVO ZEPASA" : "LIGAR COMPUTADOR (PUXA ENERGIA)";
                contextKind = 3;
                contextTargetId = ct.id;
                return;
            }
        }

        // 4. Cooperative Dual-Carry Helper on teammate's heavy Core/Fossil!
        for (LootItem it : lootItems) {
            if (it.pickedUp && it.carrierId != p.id && it.supportsDualCarry() && it.helperId < 0) {
                if (Math3D.dist(p.x, p.y, p.z, it.x, it.y, it.z) < 3.0f) {
                    contextPrompt = "CARREGAR EM DUPLA: " + it.name;
                    contextKind = 5;
                    contextTargetId = it.id;
                    return;
                }
            }
        }

        // 5. Pickable Loot / Equipment items
        LootItem best = null;
        float bestD = 3.1f;
        for (LootItem it : lootItems) {
            if (it.pickedUp || it.extracted || it.sunk || it.sealedInChamber) continue;
            float d = Math3D.dist(p.x, p.y + 0.8f, p.z, it.x, it.y, it.z);
            if (d < bestD) {
                bestD = d;
                best = it;
            }
        }
        if (best != null) {
            String valStr = best.isEquipment() ? "" : (" (R$ " + best.currentValue + " | " + String.format("%.1fkg", best.weightKg) + ")");
            contextPrompt = "PEGAR: " + best.name + valStr;
            contextKind = 1;
            contextTargetId = best.id;
        }
    }

    /** Player taps Interact / Contextual Action button. */
    public synchronized void actionInteract() {
        PlayerState p = localPlayer();
        if (p.status != STATUS_ALIVE) return;

        if (isMultiplayer && !isHost && net != null) {
            net.sendClientAction(NetworkManager.ACT_INTERACT, contextKind, contextTargetId);
        }
        executeInteract(p, contextKind, contextTargetId);
    }

    public synchronized void executeInteract(PlayerState p, int kind, int targetId) {
        if (kind == 4) {
            // Trigger Extraction!
            extractTeam();
            return;
        }
        if (kind == 2) {
            // Break Vacuum Chamber Seal -> "PSSSHHH!" attracting Creatures immediately!
            for (FactoryMap.VacuumChamber vc : map.vacuumChambers) {
                if (vc.id == targetId && vc.sealed) {
                    vc.sealed = false;
                    LootItem core = findLoot(vc.lootItemId);
                    if (core != null) core.sealedInChamber = false;
                    audio.play(AudioEngine.SFX_VACUUM_PSSH, 1.0f, 1.0f);
                    screenShake = 0.5f;
                    spawnBurstParticles(vc.x, vc.y + 1.2f, vc.z, FactoryMap.SECTOR_SUBSOIL, 16, 0.82f, 0.90f, 0.95f, 0.9f);
                    emitAcousticEvent(vc.x, vc.y, vc.z, 38.0f, p.id, "DESCOMPRESSAO_VACUO");
                    showBanner("PSSSHHH!! Câmara despressurizada — CRIATURAS ATRAÍDAS!", 3.5f);
                    return;
                }
            }
        }
        if (kind == 3) {
            // Turn ON / Read Preserved Computer Terminal!
            for (FactoryMap.ComputerTerminal ct : map.terminals) {
                if (ct.id == targetId) {
                    if (!ct.poweredOn) {
                        ct.poweredOn = true;
                        floorPowerFlicker = 6.0f; // Pulls floor power -> lights flicker!
                        audio.play(AudioEngine.SFX_COMPUTER_BOOT, 0.85f, 1.0f);
                        emitAcousticEvent(ct.x, ct.y, ct.z, 17.0f, p.id, "COOLER_PC");
                    }
                    if (!ct.loreCollected) {
                        ct.loreCollected = true;
                        loreUnlocked[ct.loreId] = true;
                        p.loreFound++;
                        vaultMapRevealed = true;
                    }
                    if (p.id == localPlayerId && callback != null) {
                        callback.onOpenComputerTerminal(LoreDatabase.ENTRIES[ct.loreId], ct.damagedByWater);
                    }
                    return;
                }
            }
        }
        if (kind == 5) {
            // Cooperative Dual-Carry!
            LootItem it = findLoot(targetId);
            if (it != null && it.pickedUp && it.supportsDualCarry() && it.helperId < 0) {
                it.helperId = p.id;
                audio.play(AudioEngine.SFX_PICKUP, 0.7f, 1.0f);
                showBanner("Carregamento em dupla ativado! Velocidade aumentada.", 2.5f);
                return;
            }
        }
        if (kind == 1) {
            LootItem it = findLoot(targetId);
            if (it == null || it.pickedUp || it.sealedInChamber || it.sunk) return;
            audio.play(AudioEngine.SFX_PICKUP, 0.75f, 1.05f);

            if (it.type == LootItem.TYPE_EQ_LANTERNA) {
                p.hasFlashlight = true;
                p.flashlightOn = true;
                it.extracted = true; // Consumed into equipment slot
                showBanner("Lanterna Tática equipada!", 2.0f);
                return;
            }
            if (it.type == LootItem.TYPE_EQ_GEIGER) {
                p.hasGeiger = true;
                p.geigerOn = true;
                it.extracted = true;
                showBanner("Contador Geiger (ÚNICO) equipado! Desligue para não atrair inimigos.", 3.0f);
                return;
            }
            if (it.type == LootItem.TYPE_EQ_FILTRO) {
                p.filterCount++;
                it.extracted = true;
                showBanner("Filtro de Máscara guardado! Total: " + p.filterCount, 2.0f);
                return;
            }

            // Pick up loot: heavy items go to hands; lighter items stash in backpack if hands full!
            it.pickedUp = true;
            it.carrierId = p.id;
            if (p.heldItemId < 0) {
                p.heldItemId = it.id;
            } else if (!it.supportsDualCarry() && p.backpackIds.size() < 4) {
                p.backpackIds.add(it.id);
            } else {
                // Swap held item
                LootItem old = findLoot(p.heldItemId);
                if (old != null) {
                    old.pickedUp = false;
                    old.carrierId = -1;
                    old.x = p.x; old.y = p.y + 0.35f; old.z = p.z;
                }
                p.heldItemId = it.id;
            }
            updateAllPlayerWeights();
        }
    }

    /** Drop (throwPower = 0) or Throw (throwPower > 0) currently held item or top backpack item. */
    public synchronized void actionDropOrThrow(boolean isThrow) {
        PlayerState p = localPlayer();
        if (p.status != STATUS_ALIVE) return;
        int itemId = p.heldItemId;
        if (itemId < 0 && !p.backpackIds.isEmpty()) {
            itemId = p.backpackIds.remove(p.backpackIds.size() - 1);
        }
        if (itemId < 0) return;

        if (isMultiplayer && !isHost && net != null) {
            net.sendClientAction(isThrow ? NetworkManager.ACT_THROW : NetworkManager.ACT_DROP, itemId, 0);
        }
        executeDropOrThrow(p, itemId, isThrow);
    }

    public synchronized void executeDropOrThrow(PlayerState p, int itemId, boolean isThrow) {
        LootItem it = findLoot(itemId);
        if (it == null) return;
        if (p.heldItemId == itemId) p.heldItemId = -1;
        p.backpackIds.remove(Integer.valueOf(itemId));
        it.pickedUp = false;
        it.carrierId = -1;
        it.helperId = -1;

        float rad = p.yawDeg * Math3D.DEG2RAD;
        float speed = isThrow ? 8.5f : 1.8f;
        it.x = p.x + (float) Math.sin(rad) * 0.7f;
        it.y = p.y + p.getEyeHeight() - 0.25f;
        it.z = p.z + (float) Math.cos(rad) * 0.7f;
        it.vx = (float) Math.sin(rad) * speed;
        it.vy = isThrow ? 3.8f : -0.5f;
        it.vz = (float) Math.cos(rad) * speed;
        audio.play(AudioEngine.SFX_PICKUP, 0.6f, 0.8f);
        if (isThrow) {
            emitAcousticEvent(p.x, p.y, p.z, 12.0f, p.id, "ARREMESSO");
        }
        updateAllPlayerWeights();
    }

    public void actionJump() {
        PlayerState p = localPlayer();
        if (p.status != STATUS_ALIVE || p.sinkDepth > 0.1f) return;
        if (p.onGround) {
            p.vy = 6.9f;
            p.onGround = false;
            p.crouching = false;
            audio.play(AudioEngine.SFX_STEP_CONCRETE, 0.45f, 1.1f);
        }
    }

    public void actionToggleCrouch() {
        PlayerState p = localPlayer();
        if (p.status != STATUS_ALIVE) return;
        p.crouching = !p.crouching;
    }

    public void actionToggleFlashlight() {
        PlayerState p = localPlayer();
        if (p.status != STATUS_ALIVE) return;
        if (!p.hasFlashlight) {
            showBanner("Sem lanterna! Pegue uma na Sala de Equipamentos (Oeste do Térreo).", 2.4f);
            return;
        }
        p.flashlightOn = !p.flashlightOn;
        audio.play(AudioEngine.SFX_RADIO_CLICK, 0.4f, 1.3f);
    }

    public void actionToggleGeiger() {
        PlayerState p = localPlayer();
        if (p.status != STATUS_ALIVE) return;
        if (!p.hasGeiger) {
            showBanner("A equipe só possui 1 Contador Geiger (Sala de Equipamentos).", 2.4f);
            return;
        }
        p.geigerOn = !p.geigerOn;
        audio.play(AudioEngine.SFX_GEIGER, 0.6f, 1.0f);
        showBanner(p.geigerOn ? "Contador Geiger LIGADO (Cuidado: cliques atraem inimigos!)" : "Contador Geiger DESLIGADO", 2.2f);
    }

    public void actionSetRadioPtt(boolean held) {
        PlayerState p = localPlayer();
        if (p.radioPtt != held) {
            p.radioPtt = held;
            voice.setRadioPttHeld(held);
            audio.play(AudioEngine.SFX_RADIO_CLICK, 0.55f, held ? 1.15f : 0.85f);
        }
    }

    public void actionCycleSpectatorCamera(int delta) {
        PlayerState p = localPlayer();
        if (p.status == STATUS_ALIVE) return;
        int n = map.cctvCameras.size();
        p.spectatorCamIndex = (p.spectatorCamIndex + delta + n) % n;
        audio.play(AudioEngine.SFX_RADIO_CLICK, 0.5f, 1.0f);
    }

    public synchronized void extractTeam() {
        if (matchEnded) return;
        for (PlayerState p : players) {
            if (p.active && p.status == STATUS_ALIVE) {
                p.status = STATUS_EXTRACTED;
                // Count all loot carried by surviving player!
                if (p.heldItemId >= 0) {
                    LootItem it = findLoot(p.heldItemId);
                    if (it != null && !it.extracted) {
                        it.extracted = true;
                        p.extractedValue += it.currentValue;
                        totalExtractedValue += it.currentValue;
                        totalLostValue += (it.baseValue - it.currentValue);
                    }
                }
                for (int bid : p.backpackIds) {
                    LootItem it = findLoot(bid);
                    if (it != null && !it.extracted) {
                        it.extracted = true;
                        p.extractedValue += it.currentValue;
                        totalExtractedValue += it.currentValue;
                        totalLostValue += (it.baseValue - it.currentValue);
                    }
                }
            }
        }
        finalizeMatchSummary();
    }

    private void checkMatchEndConditions() {
        int aliveCount = 0;
        for (PlayerState p : players) {
            if (p.active && p.status == STATUS_ALIVE) aliveCount++;
        }
        if (aliveCount == 0) {
            finalizeMatchSummary();
        }
    }

    private void finalizeMatchSummary() {
        if (matchEnded) return;
        matchEnded = true;
        matchActive = false;

        int loreCount = 0;
        for (boolean b : loreUnlocked) if (b) loreCount++;
        totalLoreRecovered = loreCount;

        // Compute comedic "Maior Desastre da Rodada" award
        PlayerState worst = localPlayer();
        int worstScore = -1;
        for (PlayerState p : players) {
            if (!p.active) continue;
            int s = p.slabsBroken * 3 + p.policeAlerts * 2 + p.itemsRuined * 2 + p.snakeBites * 2 + (p.status != STATUS_EXTRACTED ? 4 : 0);
            if (s > worstScore) {
                worstScore = s;
                worst = p;
            }
        }
        if (worst.slabsBroken > 0) {
            disasterAwardTitle = "PRÊMIO PESO-PESADO: " + worst.name;
            disasterAwardDesc = "Quebrou " + worst.slabsBroken + " laje(s) frágil(eis) e caiu de cabeça no Térreo!";
        } else if (worst.policeAlerts > 0) {
            disasterAwardTitle = "PRÊMIO SIRENE AMBULANTE: " + worst.name;
            disasterAwardDesc = "Chamou a Polícia " + worst.policeAlerts + " vez(es) fazendo barulho no Térreo!";
        } else if (worst.itemsRuined > 0) {
            disasterAwardTitle = "PRÊMIO MÃO DE ALFACE: " + worst.name;
            disasterAwardDesc = "Rachou/danificou " + worst.itemsRuined + " relíquia(s) valiosa(s)!";
        } else if (worst.snakeBites > 0) {
            disasterAwardTitle = "PRÊMIO ENCANTADOR DE COBRAS: " + worst.name;
            disasterAwardDesc = "Levou " + worst.snakeBites + " picada(s) nos Andares Superiores!";
        } else if (worst.peakRadiation > 40f) {
            disasterAwardTitle = "PRÊMIO LÂMPADA FLUORESCENTE: " + worst.name;
            disasterAwardDesc = "Absorveu " + Math.round(worst.peakRadiation) + "% de radiação no Subsolo!";
        } else {
            disasterAwardTitle = "PRÊMIO LADRÃO FANTASMA: " + worst.name;
            disasterAwardDesc = "Passou pela fábrica sem provocar grandes desastres!";
        }

        // FAMA pillar highlight
        if (totalExtractedValue >= 25000) {
            fameHighlight = "LENDAS DO SUBMUNDO — Assalto histórico noticiado em todos os jornais!";
        } else if (totalExtractedValue >= 10000) {
            fameHighlight = "PROFISSIONAIS AUDACIOSOS — A Zepasa nunca mais será a mesma.";
        } else if (totalExtractedValue > 0) {
            fameHighlight = "SOBREVIVENTES SORTUDOS — Saíram vivos com alguns trocados.";
        } else {
            fameHighlight = "FIASCO TOTAL — Saíram de mãos vazias (ou algemados)!";
        }

        if (callback != null) callback.onMatchEnded();
    }

    public void spawnBurstParticles(float x, float y, float z, int sector, int count,
                                    float r, float g, float b, float a) {
        int step = settings.getParticleStep();
        int spawned = 0;
        for (int i = 0; i < particles.length && spawned < count; i += step) {
            Particle pt = particles[i];
            if (!pt.active) {
                pt.active = true;
                pt.sector = sector;
                pt.x = x + (rng.nextFloat() - 0.5f) * 1.4f;
                pt.y = y + (rng.nextFloat() - 0.3f) * 0.6f;
                pt.z = z + (rng.nextFloat() - 0.5f) * 1.4f;
                pt.vx = (rng.nextFloat() - 0.5f) * 2.2f;
                pt.vy = rng.nextFloat() * 1.6f - 0.4f;
                pt.vz = (rng.nextFloat() - 0.5f) * 2.2f;
                pt.life = 0f;
                pt.maxLife = 0.8f + rng.nextFloat() * 0.9f;
                pt.size = 0.14f + rng.nextFloat() * 0.18f;
                pt.r = r; pt.g = g; pt.b = b; pt.a = a;
                spawned++;
            }
        }
    }

    private void updateParticles(float dt) {
        // Ambient N2 mist puffs & Subsoil water bubbles
        particleSpawnAccum += dt;
        if (particleSpawnAccum >= 0.22f) {
            particleSpawnAccum = 0f;
            int sec = localPlayer().getSector();
            if (sec == FactoryMap.SECTOR_UPPER) {
                for (FactoryMap.GasZone gz : map.gasZones) {
                    if (gz.type == FactoryMap.GasZone.TYPE_N2) {
                        spawnBurstParticles(gz.cx, gz.y + 0.6f, gz.cz, FactoryMap.SECTOR_UPPER, 1, 0.82f, 0.92f, 1.0f, 0.45f);
                    }
                }
            } else if (sec == FactoryMap.SECTOR_SUBSOIL) {
                // Slow rising bubbles in Água-Cimento & toxic vapor over Chemical Lake
                spawnBurstParticles(-2f + (rng.nextFloat() - 0.5f) * 12f, FactoryMap.Y_SUBSOIL - 0.05f,
                        (rng.nextFloat() - 0.5f) * 12f, FactoryMap.SECTOR_SUBSOIL, 1, 0.55f, 0.58f, 0.56f, 0.55f);
                spawnBurstParticles(14f + (rng.nextFloat() - 0.5f) * 8f, FactoryMap.Y_SUBSOIL + 0.1f,
                        2f + (rng.nextFloat() - 0.5f) * 12f, FactoryMap.SECTOR_SUBSOIL, 1, 0.65f, 0.85f, 0.28f, 0.42f);
            }
        }
        for (Particle pt : particles) {
            if (!pt.active) continue;
            pt.life += dt;
            if (pt.life >= pt.maxLife) {
                pt.active = false;
                continue;
            }
            pt.x += pt.vx * dt;
            pt.y += pt.vy * dt;
            pt.z += pt.vz * dt;
        }
    }

    public LootItem findLoot(int id) {
        for (int i = 0; i < lootItems.size(); i++) {
            if (lootItems.get(i).id == id) return lootItems.get(i);
        }
        return null;
    }
}
