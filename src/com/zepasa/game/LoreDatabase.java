package com.zepasa.game;

/**
 * Complete 8-document corporate-horror lore archive of Megacorporação Zepasa (Plant 04).
 * Dynamically resolves title, division, forensic metadata, body, and vault hint in all 8 languages.
 */
public final class LoreDatabase {
    public static final class LoreEntry {
        public final int id;
        public final String code;

        public LoreEntry(int id, String code) {
            this.id = id;
            this.code = code;
        }

        public String getTitle() {
            return Lang.t("lore_" + id + "_title");
        }

        public String getDivision() {
            return Lang.t("lore_" + id + "_div");
        }

        public String getMeta() {
            return Lang.t("lore_" + id + "_meta");
        }

        public String getBody() {
            return Lang.t("lore_" + id + "_body");
        }

        public String getVaultHint() {
            return Lang.t("lore_" + id + "_hint");
        }
    }

    public static final LoreEntry[] ENTRIES = new LoreEntry[] {
            new LoreEntry(0, "ZEP-AUD-014"),
            new LoreEntry(1, "ZEP-VOX-404"),
            new LoreEntry(2, "ZEP-INC-0214"),
            new LoreEntry(3, "ZEP-BIO-019"),
            new LoreEntry(4, "ZEP-MAN-088"),
            new LoreEntry(5, "ZEP-POL-077"),
            new LoreEntry(6, "ZEP-EXP-009"),
            new LoreEntry(7, "REC-THIEF-03")
    };
}
