package com.zepasa.game;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persistent video, performance, audio, and touch control settings.
 * Tuned specifically for entry/mid-range Android GPUs (e.g., Snapdragon 680 / Adreno 610).
 */
public final class GameSettings {
    public static final int QUALITY_VERY_LOW = 0; // Muito Baixo
    public static final int QUALITY_LOW = 1;      // Baixo
    public static final int QUALITY_MEDIUM = 2;   // Médio

    private static final String PREFS = "zepasa_settings_v1";

    public float resolutionScale = 0.75f; // 0.50f, 0.75f, 1.00f
    public int qualityPreset = QUALITY_LOW;
    public int targetFps = 60;            // 30 or 60
    public float touchSensitivity = 1.0f; // 0.4f .. 2.4f
    public boolean micEnabled = true;
    public String playerName = "Ladrão";
    public String languageCode = "";      // Empty = auto-detect device locale (default pt)
    public int unlockedLoreMask = 0;      // Persistent bitmask of discovered Zepasa Dossier files

    public void load(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        resolutionScale = sp.getFloat("res_scale", 0.75f);
        qualityPreset = sp.getInt("quality", QUALITY_LOW);
        targetFps = sp.getInt("target_fps", 60);
        touchSensitivity = sp.getFloat("touch_sens", 1.0f);
        micEnabled = sp.getBoolean("mic_enabled", true);
        languageCode = sp.getString("lang_code", "");
        unlockedLoreMask = sp.getInt("lore_mask", 0);
        playerName = sp.getString("player_name", "Player-" + (10 + (int) (Math.random() * 89)));
    }

    public void save(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit()
                .putFloat("res_scale", resolutionScale)
                .putInt("quality", qualityPreset)
                .putInt("target_fps", targetFps)
                .putFloat("touch_sens", touchSensitivity)
                .putBoolean("mic_enabled", micEnabled)
                .putString("lang_code", languageCode)
                .putInt("lore_mask", unlockedLoreMask)
                .putString("player_name", playerName)
                .apply();
    }

    public void unlockLore(int loreId) {
        if (loreId >= 0 && loreId < 30) {
            unlockedLoreMask |= (1 << loreId);
        }
    }

    public boolean isLoreUnlocked(int loreId) {
        return loreId >= 0 && loreId < 30 && ((unlockedLoreMask & (1 << loreId)) != 0);
    }

    public int getUnlockedLoreCount() {
        int count = 0;
        for (int i = 0; i < LoreDatabase.ENTRIES.length; i++) {
            if (isLoreUnlocked(i)) count++;
        }
        return count;
    }

    public float getFogEndDistance(int sector) {
        float base;
        if (sector == FactoryMap.SECTOR_SUBSOIL) {
            base = 17.5f;
        } else if (sector == FactoryMap.SECTOR_UPPER) {
            base = 21.0f;
        } else {
            base = 28.0f;
        }
        if (qualityPreset == QUALITY_VERY_LOW) return base * 0.78f;
        if (qualityPreset == QUALITY_LOW) return base * 0.92f;
        return base * 1.12f;
    }

    public int getMaxExtraLights() {
        if (qualityPreset == QUALITY_VERY_LOW) return 2;
        if (qualityPreset == QUALITY_LOW) return 3;
        return 4;
    }

    public int getParticleStep() {
        if (qualityPreset == QUALITY_VERY_LOW) return 3;
        if (qualityPreset == QUALITY_LOW) return 2;
        return 1;
    }

    public String getQualityLabel() {
        if (qualityPreset == QUALITY_VERY_LOW) return Lang.t("qual_very_low");
        if (qualityPreset == QUALITY_LOW) return Lang.t("qual_low");
        return Lang.t("qual_medium");
    }
}
