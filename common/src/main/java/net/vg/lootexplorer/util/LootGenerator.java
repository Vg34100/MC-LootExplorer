package net.vg.lootexplorer.util;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.List;

/** Rolls a loot table with the context its family uses (see {@link LootContexts}). */
public class LootGenerator {

    public static List<ItemStack> generateLootItems(Player player, String lootTableLocation, int samples) {
        Identifier id = ModIds.parse(lootTableLocation);
        LootTable lootTable = LootTables.get(player.level().getServer(), id);
        LootParams params = LootContexts.params(player, id, LootFamily.of(id), false, new LootContexts.Session());
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < samples; i++) all.addAll(lootTable.getRandomItems(params));
        return all;
    }

    public static LootParams createLootParams(Player player, ServerLevel serverLevel, LootTable table) {
        return createLootParams(player, serverLevel, table, ModIds.id("minecraft", "chests/unknown"));
    }

    public static LootParams createLootParams(Player player, ServerLevel serverLevel, LootTable table, Identifier id) {
        return LootContexts.params(player, id, LootFamily.of(id), false, new LootContexts.Session());
    }
}
