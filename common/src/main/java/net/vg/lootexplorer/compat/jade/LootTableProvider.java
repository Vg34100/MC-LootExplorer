package net.vg.lootexplorer.compat.jade;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.vg.lootexplorer.util.LootHandler;
import net.vg.lootexplorer.util.ModIds;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Server side: reads the loot table of a container or suspicious block that has not been
 * opened/brushed yet, plus the items Loot Explorer already parsed from that table.
 */
public enum LootTableProvider implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    static final Identifier UID = ModIds.id("loot_table");
    static final String TABLE = "LootExplorerTable";
    static final String ITEMS = "LootExplorerItems";
    static final String MORE = "LootExplorerMore";
    private static final int SHOWN = 9;

    @Override
    public Identifier getUid() {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        String table = lootTable(accessor.getBlockEntity());
        if (table == null || table.isEmpty()) return;
        data.putString(TABLE, table);

        List<ItemStack> possible = LootHandler.lootTableItemMap.get(table);
        if (possible == null) return;
        Set<String> ids = new LinkedHashSet<>();
        for (ItemStack stack : possible) {
            if (!stack.isEmpty()) ids.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        }
        data.putString(ITEMS, String.join(";", ids.stream().limit(SHOWN).toList()));
        data.putInt(MORE, Math.max(0, ids.size() - SHOWN));
    }

    /** The unrolled loot table id, or null once the block has been opened or brushed. */
    static String lootTable(BlockEntity blockEntity) {
        if (blockEntity == null) return null;
        //? if >=1.21 {
        if (blockEntity instanceof net.minecraft.world.RandomizableContainer container) {
            var key = container.getLootTable();
            //? if >=26.1 {
            return key == null ? null : key.identifier().toString();
            //? } else {
            /*return key == null ? null : key.location().toString();
            *///? }
        }
        //? }
        if (!(blockEntity instanceof BrushableBlockEntity) && !(blockEntity instanceof RandomizableContainerBlockEntity)) {
            return null;
        }
        // Suspicious blocks (and 1.20.1 containers) keep the table private; read their saved data.
        //? if >=1.21 {
        CompoundTag saved = blockEntity.saveWithoutMetadata(blockEntity.getLevel().registryAccess());
        //? } else {
        /*CompoundTag saved = blockEntity.saveWithoutMetadata();
        *///? }
        return string(saved, "LootTable");
    }

    static String string(CompoundTag tag, String key) {
        //? if >=26.1 {
        return tag.getStringOr(key, "");
        //? } else {
        /*return tag.getString(key);
        *///? }
    }

    static int integer(CompoundTag tag, String key) {
        //? if >=26.1 {
        return tag.getIntOr(key, 0);
        //? } else {
        /*return tag.getInt(key);
        *///? }
    }
}
