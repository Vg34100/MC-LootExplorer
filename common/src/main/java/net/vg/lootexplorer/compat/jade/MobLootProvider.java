package net.vg.lootexplorer.compat.jade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.vg.lootexplorer.util.ModIds;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IServerDataProvider;

import java.util.List;

import static net.vg.lootexplorer.compat.jade.LootTableProvider.*;

/** Server side: a mob's loot table and what it drops when a player kills it. */
public enum MobLootProvider implements IServerDataProvider<EntityAccessor> {
    INSTANCE;

    static final Identifier MOB_UID = ModIds.id("mob_loot");

    @Override
    public Identifier getUid() {
        return MOB_UID;
    }

    @Override
    public void appendServerData(CompoundTag data, EntityAccessor accessor) {
        String table = lootTable(accessor.getEntity());
        if (table == null) return;
        data.putString(TABLE, table);
        putItems(data, accessor.getPlayer(), List.of(table));
    }

    static String lootTable(Entity entity) {
        if (!(entity instanceof LivingEntity living)) return null;
        //? if >=26.1 {
        return living.getLootTable().map(LootTableProvider::key).orElse(null);
        //? } else if >=1.21 {
        /*var key = living.getLootTable();
        return key == null ? null : key(key);
        *///? } else {
        /*var id = living.getLootTable();
        return id == null ? null : id.toString();
        *///? }
    }
}
