package com.zepasa.game;

/**
 * Complete multi-language lore archive of Megacorporação Zepasa integrated into computers and signs.
 * Dynamically resolves all 6 archive entries in the currently active language via Lang.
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

        public String getBody() {
            return Lang.t("lore_" + id + "_body");
        }

        public String getVaultHint() {
            return Lang.t("lore_" + id + "_hint");
        }
    }

    public static final LoreEntry[] ENTRIES = new LoreEntry[] {
            new LoreEntry(0, "ZEP-DOC-01"),
            new LoreEntry(1, "ZEP-AUD-404"),
            new LoreEntry(2, "ZEP-LOG-09"),
            new LoreEntry(3, "ZEP-LOG-12"),
            new LoreEntry(4, "ZEP-LOG-18"),
            new LoreEntry(5, "ZEP-POL-99")
    };
}
