package net.vg.lootexplorer.util;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.Locale;
import java.util.Optional;

/** Readable names for loot tables: the mob's own name for mob drops, else the table's file name in words. */
public final class LootNames {
    private LootNames() {}

    public static Component title(String table) {
        Identifier id = ModIds.parse(table);
        String path = id.getPath();
        if (path.startsWith("entities/") && path.indexOf('/', "entities/".length()) < 0) {
            Optional<net.minecraft.world.entity.EntityType<?>> mob = LootContexts.mobType(id);
            if (mob.isPresent()) return mob.get().getDescription().copy().setStyle(Style.EMPTY.withItalic(false));
        }
        return Component.literal(words(path.substring(path.lastIndexOf('/') + 1))).setStyle(Style.EMPTY.withItalic(false));
    }

    /** {@code abandoned_camp_common_chest} -> {@code Abandoned Camp Common Chest}. */
    public static String words(String name) {
        StringBuilder out = new StringBuilder();
        for (String word : name.split("_")) {
            if (word.isEmpty()) continue;
            if (out.length() > 0) out.append(' ');
            out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return out.toString();
    }
}
