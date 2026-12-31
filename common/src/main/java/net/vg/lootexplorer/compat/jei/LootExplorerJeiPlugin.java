package net.vg.lootexplorer.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.vg.lootexplorer.LootExplorer;
import net.vg.lootexplorer.util.LootHandler;

import java.util.List;

@JeiPlugin
public final class LootExplorerJeiPlugin implements IModPlugin {
    private static final Identifier PLUGIN_ID = net.vg.lootexplorer.util.ModIds.id(LootExplorer.MOD_ID, "jei_plugin");

    @Override
    public Identifier getPluginUid() {
        return PLUGIN_ID;
    }

    private static IJeiRuntime runtime;

    /** The item under the mouse in JEI's ingredient list or bookmarks, for the preview key. */
    public static ItemStack hovered() {
        if (runtime == null) return null;
        var listed = runtime.getIngredientListOverlay().getIngredientUnderMouse(VanillaTypes.ITEM_STACK);
        if (listed != null) return listed;
        return runtime.getBookmarkOverlay().getIngredientUnderMouse(VanillaTypes.ITEM_STACK);
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        LootExplorerJeiPlugin.runtime = runtime;
        //? if >=26.1 {
        List<ItemStack> previews = runtime.getIngredientManager().getAllItemStacks().stream()
        //? } else {
        /*List<ItemStack> previews = runtime.getIngredientManager().getAllIngredients(VanillaTypes.ITEM_STACK).stream()
        *///? }
                .filter(LootHandler::isGeneratedPreview)
                .toList();
        if (!previews.isEmpty()) {
            runtime.getIngredientManager().removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, previews);
        }
    }
}
