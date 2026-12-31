package net.vg.lootexplorer.util;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Loot pages for recipe viewers: one page per shown table (split every 36 items), the table's
 * stand-in item and the items its JSON can give. Filled from the integrated server, so in
 * single player; on a remote server the client has no loot tables and the category stays empty.
 */
public final class ViewerLoot {
    public static final int PER_PAGE = 36;

    private ViewerLoot() {}

    public record Page(String table, ItemStack icon, List<ItemStack> items) {}

    public static List<Page> pages() {
        List<Page> pages = new ArrayList<>();
        for (String table : new ArrayList<>(LootHandler.tables)) {
            List<ItemStack> named = LootHandler.lootTableItemMap.get(table);
            if (named == null || named.isEmpty()) continue;
            List<ItemStack> plain = new ArrayList<>();
            for (ItemStack stack : named) plain.add(new ItemStack(stack.getItem()));
            ItemStack icon = LootSources.iconStack(table);
            for (int from = 0; from < plain.size(); from += PER_PAGE)
                pages.add(new Page(table, icon, List.copyOf(plain.subList(from, Math.min(plain.size(), from + PER_PAGE)))));
        }
        return pages;
    }
}
