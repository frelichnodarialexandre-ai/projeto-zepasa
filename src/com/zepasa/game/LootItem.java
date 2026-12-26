package com.zepasa.game;

/**
 * All 6 loot categories + 3 limited expedition equipment items with exact GDD behaviors.
 */
public final class LootItem {
    // Loot categories
    public static final int TYPE_SUCATA = 0;           // Térreo: light, low value
    public static final int TYPE_PECA_INDUSTRIAL = 1;  // Superiores: medium/heavy, abundant
    public static final int TYPE_RELOGIO_OURO = 2;     // Cofres/Subsolo: very light, high value, ticks/alarm on drop
    public static final int TYPE_COMPUTADOR = 3;       // Salas técnicas: medium/heavy, high value, burns under drips
    public static final int TYPE_NUCLEO_VACUO = 4;     // Câmaras a vácuo: heavy (dual-carry), very high value
    public static final int TYPE_FOSSIL_RARO = 5;      // Fundo subsolo: heavy & fragile (dual-carry), legendary value

    // Limited Equipment items
    public static final int TYPE_EQ_LANTERNA = 10;     // Limited strong flashlight
    public static final int TYPE_EQ_GEIGER = 11;       // ONLY 1 per match!
    public static final int TYPE_EQ_FILTRO = 12;       // Limited gas/radiation mask filter

    public final int id;
    public final int type;
    public final String nameKey;
    public final int nameArg;
    public final float weightKg;
    public final int baseValue;
    public int currentValue;
    public float integrity = 1.0f; // 1.0 = intact, drops on cracks/water damage

    public float x, y, z;
    public float vx, vy, vz;
    public int sector;

    public boolean pickedUp = false;
    public int carrierId = -1;     // Primary carrying player ID (-1 if on ground)
    public int helperId = -1;      // Secondary player ID for cooperative dual-carry!
    public boolean extracted = false;
    public boolean sunk = false;   // Lost forever in Água-Cimento!
    public boolean sealedInChamber = false;
    public int chamberId = -1;

    // Special item behaviors
    public boolean hasWatchAlarm = false;
    public float alarmTimer = 0f;
    public float tickTimer = 0f;
    public boolean waterDamaged = false;

    public LootItem(int id, int type, String nameKey, float weightKg, int baseValue,
                    float x, float y, float z, int sector) {
        this(id, type, nameKey, -1, weightKg, baseValue, x, y, z, sector);
    }

    public LootItem(int id, int type, String nameKey, int nameArg, float weightKg, int baseValue,
                    float x, float y, float z, int sector) {
        this.id = id;
        this.type = type;
        this.nameKey = nameKey;
        this.nameArg = nameArg;
        this.weightKg = weightKg;
        this.baseValue = baseValue;
        this.currentValue = baseValue;
        this.x = x;
        this.y = y;
        this.z = z;
        this.sector = sector;
    }

    public String getDisplayName() {
        return nameArg >= 0 ? Lang.f(nameKey, nameArg) : Lang.t(nameKey);
    }

    public boolean isEquipment() {
        return type >= 10;
    }

    public boolean supportsDualCarry() {
        return type == TYPE_NUCLEO_VACUO || type == TYPE_FOSSIL_RARO;
    }

    public boolean isFragile() {
        return type == TYPE_FOSSIL_RARO || type == TYPE_COMPUTADOR;
    }

    public void applyDamage(float fraction) {
        integrity = Math3D.clamp(integrity - fraction, 0.1f, 1.0f);
        currentValue = Math.max(0, Math.round(baseValue * integrity));
    }

    public String getCategoryLabel() {
        switch (type) {
            case TYPE_SUCATA: return "Sucata / Ferramenta";
            case TYPE_PECA_INDUSTRIAL: return "Peça Industrial";
            case TYPE_RELOGIO_OURO: return "Relógio de Ouro";
            case TYPE_COMPUTADOR: return "Computador Preservado";
            case TYPE_NUCLEO_VACUO: return "Núcleo de Vácuo";
            case TYPE_FOSSIL_RARO: return "Fóssil Raro";
            case TYPE_EQ_LANTERNA: return "Equipamento: Lanterna";
            case TYPE_EQ_GEIGER: return "Equipamento: Contador Geiger";
            case TYPE_EQ_FILTRO: return "Equipamento: Filtro de Máscara";
            default: return "Item";
        }
    }

    public int getTextureId() {
        switch (type) {
            case TYPE_RELOGIO_OURO: return TextureManager.TEX_GOLD;
            case TYPE_COMPUTADOR: return TextureManager.TEX_COMPUTER;
            case TYPE_NUCLEO_VACUO: return TextureManager.TEX_FROST;
            case TYPE_FOSSIL_RARO: return TextureManager.TEX_FOSSIL;
            case TYPE_PECA_INDUSTRIAL: return TextureManager.TEX_RUST;
            case TYPE_EQ_GEIGER: return TextureManager.TEX_SIGN_LAB;
            case TYPE_EQ_FILTRO: return TextureManager.TEX_FROST;
            default: return TextureManager.TEX_RUST;
        }
    }
}
