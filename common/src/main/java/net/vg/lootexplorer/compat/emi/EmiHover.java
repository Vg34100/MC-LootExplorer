package net.vg.lootexplorer.compat.emi;

import net.minecraft.world.item.ItemStack;

/** The item under the mouse in EMI's lists (only called when EMI is loaded; EMI has no 26.x release). */
public final class EmiHover {
    private EmiHover() {}

    public static ItemStack hovered(int x, int y) {
        //? if <26.1 {
        /*var interaction = dev.emi.emi.api.EmiApi.getHoveredStack(x, y, false);
        if (interaction == null || interaction.isEmpty()) return null;
        var stacks = interaction.getStack().getEmiStacks();
        if (stacks.isEmpty()) return null;
        ItemStack stack = stacks.get(0).getItemStack();
        return stack.isEmpty() ? null : stack;
        *///? } else {
        return null;
        //? }
    }
}
