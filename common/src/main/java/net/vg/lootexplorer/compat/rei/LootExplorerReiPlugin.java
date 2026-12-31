package net.vg.lootexplorer.compat.rei;

import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.entry.EntryRegistry;
import me.shedaniel.rei.api.common.entry.EntryStack;
import net.minecraft.world.item.ItemStack;
import net.vg.lootexplorer.util.ItemPreviewData;
import net.vg.lootexplorer.util.ViewerLoot;

/**
 * Optional REI support: a "Loot" category, so an item's recipes (R) list the chests, mobs and other
 * loot tables that give it, and the generated preview items are kept out of REI's item list.
 * Loaded by REI only (Fabric "rei_client" entrypoint, Forge/NeoForge annotated subclass).
 */
public class LootExplorerReiPlugin implements REIClientPlugin {
    @Override
    public void registerCategories(CategoryRegistry registry) {
        registry.add(new LootCategory());
    }

    @Override
    public void registerDisplays(DisplayRegistry registry) {
        for (ViewerLoot.Page page : ViewerLoot.pages()) registry.add(new LootDisplay(page));
    }

    @Override
    public void registerEntries(EntryRegistry registry) {
        registry.removeEntryIf(entry -> entry.getValue() instanceof ItemStack stack && ItemPreviewData.isPreview(stack));
    }
}
