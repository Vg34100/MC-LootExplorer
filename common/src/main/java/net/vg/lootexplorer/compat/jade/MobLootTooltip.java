package net.vg.lootexplorer.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.vg.lootexplorer.compat.jade.LootTableProvider.*;

/** Client side: a mob's drops, shown while the Jade details key (shift) is held. */
public enum MobLootTooltip implements IEntityComponentProvider {
    INSTANCE;

    @Override
    public Identifier getUid() {
        return MobLootProvider.MOB_UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        if (!accessor.showDetails()) return;
        CompoundTag data = accessor.getServerData();
        String table = string(data, TABLE);
        if (table.isEmpty() || string(data, ITEMS).isEmpty()) return;
        tooltip.add(Component.translatable("jade.lootexplorer.mob_loot",
                Component.literal(table).withStyle(ChatFormatting.GRAY)));
        LootTableTooltip.addItems(tooltip, data);
    }

}
