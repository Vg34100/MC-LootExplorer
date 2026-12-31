package net.vg.lootexplorer.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * A placed container that still has its loot table: its table, its seed, and (exact peek) the items it
 * will hold, filled the way {@code unpackLootTable} fills it when the player opens it.
 */
public final class ContainerLoot {
    private ContainerLoot() {}

    /** The table id, or null when there is none (opened, or not a loot container). */
    public static String table(BlockEntity blockEntity) {
        if (blockEntity == null) return null;
        //? if >=1.21 {
        if (blockEntity instanceof net.minecraft.world.RandomizableContainer container) {
            var key = container.getLootTable();
            if (key == null) return null;
            //? if >=26.1 {
            return key.identifier().toString();
            //? } else {
            /*return key.location().toString();
            *///? }
        }
        return null;
        //? } else {
        /*if (!(blockEntity instanceof RandomizableContainerBlockEntity)) return null;
        String table = blockEntity.saveWithoutMetadata().getString("LootTable");
        return table.isEmpty() ? null : table;
        *///? }
    }

    /** The saved loot seed; 0 means the game picks a random one at opening, so nothing exact can be shown. */
    public static long seed(BlockEntity blockEntity) {
        //? if >=1.21 {
        if (blockEntity instanceof net.minecraft.world.RandomizableContainer container) return container.getLootTableSeed();
        return 0L;
        //? } else {
        /*CompoundTag saved = blockEntity.saveWithoutMetadata();
        return saved.getLong("LootTableSeed");
        *///? }
    }

    /** What the container will hold when {@code player} opens it, slot by slot; null if that can't be known. */
    public static List<ItemStack> exact(Player player, BlockEntity blockEntity) {
        String table = table(blockEntity);
        long seed = table == null ? 0L : seed(blockEntity);
        if (table == null || seed == 0L || !(blockEntity instanceof Container container)
                || !(blockEntity.getLevel() instanceof ServerLevel level)) return null;
        LootTable lootTable = LootTables.get(level.getServer(), ModIds.parse(table));
        if (lootTable == null) return null;
        // Exploration maps would run their structure search and make a new map; leave the position out
        // for those tables (the map stays a placeholder, every other item and slot is unchanged).
        boolean maps = !LootHandler.staticInfo(table).maps.isEmpty();
        LootParams.Builder b = new LootParams.Builder(level).withLuck(player.getLuck());
        if (!maps) b.withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(blockEntity.getBlockPos()));
        b.withParameter(LootContextParams.THIS_ENTITY, player);
        SimpleContainer copy = new SimpleContainer(container.getContainerSize());
        lootTable.fill(copy, b.create(LootContexts.ANY), seed);
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < copy.getContainerSize(); i++) out.add(copy.getItem(i));
        return out;
    }
}
