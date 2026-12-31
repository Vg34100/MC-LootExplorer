package net.vg.lootexplorer.compat.emi;

//? if <26.1 {
/*import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.vg.lootexplorer.util.ItemPreviewData;
import net.vg.lootexplorer.util.LootNames;
import net.vg.lootexplorer.util.ModIds;
import net.vg.lootexplorer.util.ViewerLoot;

import java.util.List;

// Optional EMI support (EMI has no 26.x release): a "Loot" category, so an item's recipes list the
// chests, mobs and other loot tables that give it; the generated preview items stay out of EMI's list.
@EmiEntrypoint
public class LootExplorerEmiPlugin implements EmiPlugin {
    static final EmiRecipeCategory LOOT = new EmiRecipeCategory(ModIds.id("lootexplorer", "loot"), EmiStack.of(Items.CHEST));

    @Override
    public void register(EmiRegistry registry) {
        registry.addCategory(LOOT);
        registry.removeEmiStacks(stack -> stack.getItemStack() != null && ItemPreviewData.isPreview(stack.getItemStack()));
        List<ViewerLoot.Page> pages = ViewerLoot.pages();
        for (int i = 0; i < pages.size(); i++) registry.addRecipe(new LootRecipe(pages.get(i), i));
    }

    static final class LootRecipe implements EmiRecipe {
        private final ViewerLoot.Page page;
        private final ResourceLocation id;
        private final List<EmiIngredient> inputs;
        private final List<EmiStack> outputs;

        LootRecipe(ViewerLoot.Page page, int index) {
            this.page = page;
            ResourceLocation table = ModIds.parse(page.table());
            this.id = ModIds.id("lootexplorer", "/loot/" + table.getNamespace() + "/" + table.getPath() + "/" + index);
            this.inputs = List.of(EmiStack.of(page.icon()));
            this.outputs = page.items().stream().map(EmiStack::of).toList();
        }

        @Override public EmiRecipeCategory getCategory() { return LOOT; }
        @Override public ResourceLocation getId() { return id; }
        @Override public List<EmiIngredient> getInputs() { return inputs; }
        @Override public List<EmiStack> getOutputs() { return outputs; }
        @Override public int getDisplayWidth() { return 9 * 18; }
        @Override public int getDisplayHeight() { return 22 + 18 * ((outputs.size() + 8) / 9); }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(inputs.get(0), 0, 0);
            String title = Minecraft.getInstance().font.plainSubstrByWidth(LootNames.title(page.table()).getString(), getDisplayWidth() - 24);
            widgets.addText(Component.literal(title), 22, 5, 0xFF404040, false);
            for (int i = 0; i < outputs.size(); i++) widgets.addSlot(outputs.get(i), (i % 9) * 18, 22 + (i / 9) * 18).recipeContext(this);
        }
    }
}
*///? } else {
/** EMI has no 26.x release; nothing to load on these targets. */
public final class LootExplorerEmiPlugin { private LootExplorerEmiPlugin() {} }
//? }
