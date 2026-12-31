package net.vg.lootexplorer.compat.rei;

// REI's Category"Identifier" is spelled with a \u0049 escape: the build's ResourceLocation/Identifier rename would otherwise rewrite it on 1.20.1-1.21.1.
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.Category\u0049dentifier;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.vg.lootexplorer.util.LootNames;
import net.vg.lootexplorer.util.ViewerLoot;

import java.util.ArrayList;
import java.util.List;

/** The table's item and name on top, then up to four rows of the items it can give, like a chest. */
public class LootCategory implements DisplayCategory<LootDisplay> {
    @Override
    public Category\u0049dentifier<? extends LootDisplay> getCategory\u0049dentifier() {
        return LootDisplay.ID;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("lootexplorer.viewer.category");
    }

    @Override
    public Renderer getIcon() {
        return EntryStacks.of(Items.CHEST);
    }

    @Override
    public int getDisplayWidth(LootDisplay display) {
        return 9 * 18 + 10;
    }

    @Override
    public int getDisplayHeight() {
        return 27 + 18 * (ViewerLoot.PER_PAGE / 9) + 5;
    }

    @Override
    public List<Widget> setupDisplay(LootDisplay display, Rectangle bounds) {
        List<Widget> widgets = new ArrayList<>();
        widgets.add(Widgets.createRecipeBase(bounds));
        widgets.add(Widgets.createSlot(new Point(bounds.x + 5, bounds.y + 5)).entries(display.getInputEntries().get(0)).markInput());
        Component title = LootNames.title(display.page.table());
        String text = Minecraft.getInstance().font.plainSubstrByWidth(title.getString(), bounds.width - 34);
        widgets.add(Widgets.createLabel(new Point(bounds.x + 27, bounds.y + 10), Component.literal(text))
                .leftAligned().noShadow().color(0xFF404040, 0xFFBBBBBB));
        var outputs = display.getOutputEntries();
        for (int i = 0; i < outputs.size(); i++) {
            widgets.add(Widgets.createSlot(new Point(bounds.x + 5 + (i % 9) * 18, bounds.y + 27 + (i / 9) * 18))
                    .entries(outputs.get(i)).markOutput());
        }
        return widgets;
    }
}
