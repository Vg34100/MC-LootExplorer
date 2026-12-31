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

/** Client side: the loot table id and a row of the items it gives, most likely first. */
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
        String kind = string(data, KIND);
        if (kind.equals("spawner")) {
            tooltip.add(Component.translatable("jade.lootexplorer.spawner_rewards",
                    Component.literal(string(data, REWARDS)).withStyle(ChatFormatting.GRAY)));
        } else {
            tooltip.add(Component.translatable("jade.lootexplorer.loot_table",
                    Component.literal(table).withStyle(ChatFormatting.GRAY)));
        }
        if (bool(data, OMINOUS)) tooltip.add(Component.translatable("jade.lootexplorer.ominous").withStyle(ChatFormatting.DARK_RED));
        if (kind.equals("vault")) {
            Item key = BuiltInRegistries.ITEM.getOptional(ModIds.parse(string(data, KEY))).orElse(null);
            if (key != null) tooltip.add(Component.translatable("jade.lootexplorer.vault_key", new ItemStack(key).getHoverName()).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable(bool(data, LOOTED) ? "jade.lootexplorer.vault_looted" : "jade.lootexplorer.vault_unlooted")
                    .withStyle(bool(data, LOOTED) ? ChatFormatting.RED : ChatFormatting.GREEN));
        }
        if (bool(data, EXACT)) tooltip.add(Component.translatable("jade.lootexplorer.exact").withStyle(ChatFormatting.GRAY));
        addItems(tooltip, data);
    }

    static void addItems(ITooltip tooltip, CompoundTag data) {
        String items = string(data, ITEMS);
        if (items.isEmpty()) return;
        boolean first = true;
        for (String part : items.split(";")) {
            int star = part.indexOf('*');
            String id = star < 0 ? part : part.substring(0, star);
            Item item = BuiltInRegistries.ITEM.getOptional(ModIds.parse(id)).orElse(null);
            if (item == null) continue;
            ItemStack stack = new ItemStack(item, star < 0 ? 1 : Math.max(1, Integer.parseInt(part.substring(star + 1))));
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
