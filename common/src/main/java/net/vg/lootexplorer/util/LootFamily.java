package net.vg.lootexplorer.util;

import net.minecraft.resources.Identifier;
import net.vg.lootexplorer.config.LootExplorerConfig;

/**
 * What a loot table is used for, read from its folder. It decides which context the table is
 * rolled with (a chest, a killed mob, a fishing bobber...) and which preview item stands for it.
 */
public enum LootFamily {
    CONTAINER("Chest loot", 27, true),
    VAULT("Vault reward", 0, true),
    POT("Decorated pot", 1, true),
    DISPENSER("Dispenser", 9, true),
    BRUSHABLE("Suspicious block", 1, true),
    SPAWNER("Trial spawner reward", 0, true),
    ENTITY("Mob drops", 0, true),
    CHARGED_CREEPER("Charged creeper head drop", 0, true),
    FISHING("Fishing", 0, true),
    GIFT("Mob gift", 0, true),
    BARTER("Piglin bartering", 0, true),
    SHEARING("Shearing", 0, true),
    EQUIPMENT("Mob equipment", 0, true),
    INTERACT("Block or mob interaction", 0, true),
    BLOCK("Block drops", 0, false),
    OTHER("Unknown use", 0, false);

    public final String label;
    /** Slots of the real container when it rolls into one; 0 means the drops are a plain list. */
    public final int containerSize;
    /** Whether Loot Explorer makes a preview item for tables of this family. */
    public final boolean shown;

    LootFamily(String label, int containerSize, boolean shown) {
        this.label = label;
        this.containerSize = containerSize;
        this.shown = shown;
    }

    public static LootFamily of(Identifier table) {
        return of(table.getPath());
    }

    /** {@code path} is relative to the loot table folder, e.g. {@code chests/simple_dungeon}. */
    public static LootFamily of(String path) {
        String folderPath = "loot_table/" + path;
        if (path.startsWith("chests/trial_chambers/reward")) return VAULT;
        if (path.startsWith("pots/")) return POT;
        if (path.startsWith("dispensers/")) return DISPENSER;
        if (path.startsWith("spawners/")) return SPAWNER;
        if (path.startsWith("entities/")) return ENTITY;
        if (path.startsWith("charged_creeper/")) return CHARGED_CREEPER;
        if (path.startsWith("gameplay/fishing")) return FISHING;
        if (path.startsWith("gameplay/piglin_bartering")) return BARTER;
        if (path.startsWith("gameplay/")) return GIFT;
        if (path.startsWith("shearing/")) return SHEARING;
        if (path.startsWith("equipment/")) return EQUIPMENT;
        if (path.startsWith("brush/") || path.startsWith("carve/") || path.startsWith("harvest/")) return INTERACT;
        if (path.startsWith("blocks/")) return BLOCK;
        if (LootExplorerConfig.includesBrushable(folderPath)) return BRUSHABLE;
        if (LootExplorerConfig.includesContainer(folderPath)) return CONTAINER;
        return OTHER;
    }

    /** Translation key of the family's name, e.g. {@code lootexplorer.family.container}. */
    public String key() {
        return "lootexplorer.family." + name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Families whose preview items go to the container tab. */
    public boolean containerTab() {
        return this == CONTAINER || this == VAULT || this == POT || this == DISPENSER;
    }
}
