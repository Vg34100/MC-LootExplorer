package net.vg.lootexplorer.compat.rei;

import me.shedaniel.math.Point;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

/** The item under the mouse in REI's lists (only called when REI is loaded). */
public final class ReiHover {
    private ReiHover() {}

    public static ItemStack hovered(Screen screen, int x, int y) {
        var stack = ScreenRegistry.getInstance().getFocusedStack(screen, new Point(x, y));
        return stack != null && stack.getValue() instanceof ItemStack item ? item : null;
    }
}
