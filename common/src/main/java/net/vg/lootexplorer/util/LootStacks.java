package net.vg.lootexplorer.util;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
//? if >=1.21 {
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
//? }

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Item data that differs per roll (enchantments, damage, stew effect, map id) and how to group stacks without it. */
final class LootStacks {
    private LootStacks() {}

    /** A stack with only the data every roll of its entry shares. */
    static final class Key {
        final ItemStack stack;
        Key(ItemStack stack) { this.stack = stack; }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Key key)) return false;
            //? if >=1.21 {
            return ItemStack.isSameItemSameComponents(stack, key.stack);
            //? } else {
            /*return ItemStack.isSameItemSameTags(stack, key.stack);
            *///? }
        }

        @Override
        public int hashCode() {
            //? if >=1.21 {
            return ItemStack.hashItemAndComponents(stack);
            //? } else {
            /*return stack.getItem().hashCode() * 31 + Objects.hashCode(stack.getTag());
            *///? }
        }
    }

    static Key key(ItemStack stack) {
        return new Key(stable(stack));
    }

    /** A one-item copy without the per-roll data. */
    static ItemStack stable(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.setCount(1);
        //? if >=1.21 {
        copy.remove(DataComponents.ENCHANTMENTS);
        copy.remove(DataComponents.STORED_ENCHANTMENTS);
        copy.remove(DataComponents.DAMAGE);
        copy.remove(DataComponents.REPAIR_COST);
        copy.remove(DataComponents.SUSPICIOUS_STEW_EFFECTS);
        copy.remove(DataComponents.MAP_ID);
        copy.remove(DataComponents.MAP_DECORATIONS);
        //? } else {
        /*if (copy.hasTag()) {
            var tag = copy.getTag();
            for (String key : List.of("Enchantments", "StoredEnchantments", "Damage", "RepairCost", "Effects", "map", "Decorations"))
                tag.remove(key);
            if (tag.isEmpty()) copy.setTag(null);
        }
        *///? }
        return copy;
    }

    /**
     * Enchantment translation key (without level) to level, stored book enchantments included. A
     * datapack enchantment with a plain-text name keeps that text, which also shows as itself.
     */
    static Map<String, Integer> enchantments(ItemStack stack) {
        Map<String, Integer> out = new LinkedHashMap<>();
        //? if >=1.21 {
        for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
            Component name = entry.getKey().value().description();
            String key = name.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : name.getString();
            out.put(key, entry.getIntValue());
        }
        //? } else {
        /*net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(stack).forEach((enchantment, level) ->
                out.put(enchantment.getDescriptionId(), level));
        *///? }
        return out;
    }

    /** A fingerprint of everything on the stack but its count, to spot data that varies per roll. */
    static int fullHash(ItemStack stack) {
        //? if >=1.21 {
        return ItemStack.hashItemAndComponents(stack);
        //? } else {
        /*return stack.getItem().hashCode() * 31 + Objects.hashCode(stack.getTag());
        *///? }
    }

    static void addLore(ItemStack stack, List<Component> extra) {
        List<Component> lore = new ArrayList<>(ItemPreviewData.lore(stack));
        lore.addAll(extra);
        ItemPreviewData.lore(stack, lore);
    }

    static Component roman(int level) {
        return Component.translatable("enchantment.level." + level);
    }
}
