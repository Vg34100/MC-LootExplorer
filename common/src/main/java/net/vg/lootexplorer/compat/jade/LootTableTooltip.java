package net.vg.lootexplorer.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.vg.lootexplorer.util.ModIds;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import static net.vg.lootexplorer.compat.jade.LootTableProvider.*;

/** Client side: the loot table id and a row of the items it can roll. */
public enum LootTableTooltip implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public Identifier getUid() {
        return UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        String table = string(data, TABLE);
        if (table.isEmpty()) return;
        tooltip.add(Component.translatable("jade.lootexplorer.loot_table",
                Component.literal(table).withStyle(ChatFormatting.GRAY)));

        String items = string(data, ITEMS);
        if (items.isEmpty()) return;
        boolean first = true;
        for (String id : items.split(";")) {
            Item item = BuiltInRegistries.ITEM.getOptional(ModIds.parse(id)).orElse(null);
            if (item == null) continue;
            ItemStack stack = new ItemStack(item);
            if (first) JadeElements.addItem(tooltip, stack);
            else JadeElements.appendItem(tooltip, stack);
            first = false;
        }
        int more = integer(data, MORE);
        if (more > 0 && !first) {
            tooltip.append(Component.translatable("jade.lootexplorer.more", more).withStyle(ChatFormatting.GRAY));
        }
    }
}
