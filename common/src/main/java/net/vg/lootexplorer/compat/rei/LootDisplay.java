package net.vg.lootexplorer.compat.rei;

// REI's Category"Identifier" is spelled with a \u0049 escape: the build's ResourceLocation/Identifier rename would otherwise rewrite it on 1.20.1-1.21.1.
import me.shedaniel.rei.api.common.category.Category\u0049dentifier;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.vg.lootexplorer.util.ViewerLoot;

import java.util.List;
import java.util.Optional;

/** One loot table page: the table's stand-in item as input, the items it can give as outputs. */
public class LootDisplay extends BasicDisplay {
    public static final Category\u0049dentifier<LootDisplay> ID = Category\u0049dentifier.of("lootexplorer", "loot");
    final ViewerLoot.Page page;

    public LootDisplay(ViewerLoot.Page page) {
        super(List.of(EntryIngredients.of(page.icon())),
                page.items().stream().map(EntryIngredients::of).toList(), Optional.empty());
        this.page = page;
    }

    @Override
    public Category\u0049dentifier<?> getCategory\u0049dentifier() {
        return ID;
    }

    //? if >=26.1 {
    /** Client-only display; REI never sends it over the network. */
    @Override
    public me.shedaniel.rei.api.common.display.DisplaySerializer<? extends me.shedaniel.rei.api.common.display.Display> getSerializer() {
        return null;
    }
    //? }
}
