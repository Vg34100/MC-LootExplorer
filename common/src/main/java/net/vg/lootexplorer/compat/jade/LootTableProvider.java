package net.vg.lootexplorer.compat.jade;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.vg.lootexplorer.util.LootSummary;
import net.vg.lootexplorer.util.ModIds;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

import java.util.*;

/**
 * Server side: the loot table of a container, decorated pot or suspicious block that has not been
 * opened/brushed yet, a vault's reward table (and whether this player already opened it), or a
 * trial spawner's reward tables, plus the items those tables really give, most likely first.
 */
public enum LootTableProvider implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    static final Identifier UID = ModIds.id("loot_table");
    static final String TABLE = "LootExplorerTable";
    static final String ITEMS = "LootExplorerItems";
    static final String MORE = "LootExplorerMore";
    static final String KIND = "LootExplorerKind";
    static final String LOOTED = "LootExplorerLooted";
    static final String KEY = "LootExplorerKey";
    static final String OMINOUS = "LootExplorerOminous";
    static final String REWARDS = "LootExplorerRewards";
    static final String EXACT = "LootExplorerExact";
    private static final int SHOWN = 9;

    @Override
    public Identifier getUid() {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        BlockEntity blockEntity = accessor.getBlockEntity();
        Player player = accessor.getPlayer();
        //? if >=1.21 {
        if (blockEntity instanceof net.minecraft.world.level.block.entity.vault.VaultBlockEntity vault) {
            String table = key(vault.getConfig().lootTable());
            data.putString(KIND, "vault");
            data.putString(TABLE, table);
            data.putString(KEY, BuiltInRegistries.ITEM.getKey(vault.getConfig().keyItem().getItem()).toString());
            data.putBoolean(OMINOUS, accessor.getBlockState().getValue(net.minecraft.world.level.block.VaultBlock.OMINOUS));
            data.putBoolean(LOOTED, rewarded(vault, player));
            putItems(data, player, List.of(table));
            return;
        }
        if (blockEntity instanceof net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity spawner) {
            var trial = spawner.getTrialSpawner();
            //? if >=26.1 {
            var config = trial.activeConfig();
            //? } else {
            /*var config = trial.getConfig();
            *///? }
            List<String> tables = new ArrayList<>();
            List<String> rewards = new ArrayList<>();
            int total = 0;
            //? if >=26.1 {
            for (var weighted : config.lootTablesToEject().unwrap()) total += weighted.weight();
            for (var weighted : config.lootTablesToEject().unwrap()) {
                tables.add(key(weighted.value()));
                rewards.add(shortName(key(weighted.value())) + " " + Math.round(100.0 * weighted.weight() / Math.max(1, total)) + "%");
            }
            //? } else {
            /*for (var weighted : config.lootTablesToEject().unwrap()) total += weighted.getWeight().asInt();
            for (var weighted : config.lootTablesToEject().unwrap()) {
                tables.add(key(weighted.data()));
                rewards.add(shortName(key(weighted.data())) + " " + Math.round(100.0 * weighted.getWeight().asInt() / Math.max(1, total)) + "%");
            }
            *///? }
            if (tables.isEmpty()) return;
            data.putString(KIND, "spawner");
            data.putString(TABLE, tables.get(0));
            data.putString(REWARDS, String.join(", ", rewards));
            data.putBoolean(OMINOUS, trial.isOminous());
            putItems(data, player, tables);
            return;
        }
        //? }
        String table = lootTable(blockEntity);
        if (table == null || table.isEmpty()) return;
        data.putString(TABLE, table);
        var exact = player != null && net.vg.lootexplorer.config.LootExplorerConfig.exactPeek()
                ? net.vg.lootexplorer.util.ContainerLoot.exact(player, blockEntity) : null;
        if (exact != null) {
            putExact(data, exact);
            return;
        }
        putItems(data, player, List.of(table));
    }

    /** Exact peek: what the container will hold, as "id*count" joined by ';', biggest stacks first. */
    static void putExact(CompoundTag data, List<net.minecraft.world.item.ItemStack> exact) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (var stack : exact) {
            if (stack.isEmpty()) continue;
            counts.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Integer::sum);
        }
        List<String> ids = new ArrayList<>(counts.keySet());
        List<String> shown = new ArrayList<>();
        for (String id : ids.subList(0, Math.min(SHOWN, ids.size()))) shown.add(id + "*" + counts.get(id));
        data.putBoolean(EXACT, true);
        data.putString(ITEMS, String.join(";", shown));
        data.putInt(MORE, Math.max(0, ids.size() - SHOWN));
    }

    /** The items the tables give, most likely first, as ids joined by ';'. */
    static void putItems(CompoundTag data, Player player, List<String> tables) {
        if (player == null) return;
        Map<String, Double> chance = new LinkedHashMap<>();
        for (String table : tables) {
            LootSummary summary = LootSummary.get(player, table);
            for (LootSummary.Entry entry : summary.entries) {
                if (entry.item() == null) continue;
                String id = BuiltInRegistries.ITEM.getKey(entry.item()).toString();
                chance.merge(id, entry.rollsOnly ? entry.chance(summary.rolls) : 0.0, Math::max);
            }
        }
        List<String> ids = new ArrayList<>(chance.keySet());
        ids.sort(Comparator.comparingDouble((String id) -> -chance.get(id)));
        data.putString(ITEMS, String.join(";", ids.subList(0, Math.min(SHOWN, ids.size()))));
        data.putInt(MORE, Math.max(0, ids.size() - SHOWN));
    }

    //? if >=1.21 {
    /** Whether this vault already gave this player its reward (saved in the vault's server data). */
    private static boolean rewarded(net.minecraft.world.level.block.entity.vault.VaultBlockEntity vault, Player player) {
        if (player == null) return false;
        CompoundTag saved = vault.saveWithoutMetadata(vault.getLevel().registryAccess());
        //? if >=26.1 {
        var list = saved.getCompound("server_data").flatMap(c -> c.getList("rewarded_players")).orElse(null);
        if (list == null) return false;
        for (var tag : list) {
            if (tag instanceof net.minecraft.nbt.IntArrayTag ints && ints.getAsIntArray().length == 4
                    && net.minecraft.core.UUIDUtil.uuidFromIntArray(ints.getAsIntArray()).equals(player.getUUID())) return true;
        }
        //? } else {
        /*var list = saved.getCompound("server_data").getList("rewarded_players", net.minecraft.nbt.Tag.TAG_INT_ARRAY);
        for (int i = 0; i < list.size(); i++) {
            int[] ints = list.getIntArray(i);
            if (ints.length == 4 && net.minecraft.core.UUIDUtil.uuidFromIntArray(ints).equals(player.getUUID())) return true;
        }
        *///? }
        return false;
    }

    static String key(net.minecraft.resources.ResourceKey<?> key) {
        //? if >=26.1 {
        return key.identifier().toString();
        //? } else {
        /*return key.location().toString();
        *///? }
    }
    //? }

    static String shortName(String table) {
        return table.substring(table.lastIndexOf('/') + 1).replace('_', ' ');
    }

    /** The unrolled loot table id, or null once the block has been opened or brushed. */
    static String lootTable(BlockEntity blockEntity) {
        if (blockEntity == null) return null;
        //? if >=1.21 {
        if (blockEntity instanceof net.minecraft.world.RandomizableContainer container) {
            var key = container.getLootTable();
            return key == null ? null : key(key);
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

    static boolean bool(CompoundTag tag, String key) {
        //? if >=26.1 {
        return tag.getBooleanOr(key, false);
        //? } else {
        /*return tag.getBoolean(key);
        *///? }
    }

    static boolean has(CompoundTag tag, String key) {
        return tag.contains(key);
    }
}
