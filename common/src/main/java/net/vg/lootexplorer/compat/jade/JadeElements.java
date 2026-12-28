package net.vg.lootexplorer.compat.jade;

import net.minecraft.world.item.ItemStack;
import snownee.jade.api.ITooltip;

/** Jade 26 builds elements with JadeUI; older Jade with IElementHelper. */
final class JadeElements {
    private static final float SCALE = 0.75F;

    private JadeElements() {}

    static void addItem(ITooltip tooltip, ItemStack stack) {
        //? if >=26.1 {
        tooltip.add(snownee.jade.api.ui.JadeUI.item(stack, SCALE));
        //? } else {
        /*tooltip.add(snownee.jade.api.ui.IElementHelper.get().item(stack, SCALE));
        *///? }
    }

    static void appendItem(ITooltip tooltip, ItemStack stack) {
        //? if >=26.1 {
        tooltip.append(snownee.jade.api.ui.JadeUI.item(stack, SCALE));
        //? } else {
        /*tooltip.append(snownee.jade.api.ui.IElementHelper.get().item(stack, SCALE));
        *///? }
    }
}
