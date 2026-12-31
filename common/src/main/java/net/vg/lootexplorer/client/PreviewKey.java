package net.vg.lootexplorer.client;

import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.vg.lootexplorer.networking.LootPreviewResponsePayload;
import net.vg.lootexplorer.util.ItemPreviewData;
import net.vg.lootexplorer.util.NetworkHandler;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * What the preview key opens. A loot item (held or hovered) opens its table; looking at a placed loot
 * container opens that container; any other item opens "where does this come from".
 */
public final class PreviewKey {
    private PreviewKey() {}

    /** Key pressed with no screen open: the held item, else the container under the crosshair. */
    public static void fromWorld(Minecraft minecraft) {
        if (minecraft.player == null) return;
        ItemStack held = minecraft.player.getMainHandItem();
        if (ItemPreviewData.lootTableOf(held) != null) {
            preview(minecraft, held);
            return;
        }
        if (minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && minecraft.level != null
                && minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof net.minecraft.world.Container) {
            if (!serverReady(minecraft)) return;
            var pos = hit.getBlockPos();
            NetworkHandler.requestLootPreview(pos.getX() + " " + pos.getY() + " " + pos.getZ(), LootPreviewResponsePayload.PLACED);
            return;
        }
        if (!held.isEmpty()) preview(minecraft, held);
    }

    /** Key pressed in a screen: the item under the mouse (slot, JEI, REI or EMI list). True if it was used. */
    public static boolean fromScreen(Minecraft minecraft, Screen screen) {
        ItemStack hovered = hovered(minecraft, screen);
        if (hovered == null || hovered.isEmpty()) return false;
        preview(minecraft, hovered);
        return true;
    }

    public static void preview(Minecraft minecraft, ItemStack stack) {
        String table = ItemPreviewData.lootTableOf(stack);
        if (table != null) {
            net.vg.lootexplorer.util.ModKeyMaps.previewTable(minecraft, table);
            return;
        }
        if (!serverReady(minecraft)) return;
        NetworkHandler.requestLootPreview(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), LootPreviewResponsePayload.SOURCES);
    }

    private static boolean serverReady(Minecraft minecraft) {
        if (NetworkHandler.serverCanPreview()) return true;
        ClientMessages.overlay(minecraft, Component.translatable("lootexplorer.message.no_server"));
        return false;
    }

    private static ItemStack hovered(Minecraft minecraft, Screen screen) {
        if (screen instanceof AbstractContainerScreen<?> container) {
            Slot slot = hoveredSlot(container);
            if (slot != null && slot.hasItem()) return slot.getItem();
        }
        double scale = (double) minecraft.getWindow().getGuiScaledWidth() / Math.max(1, minecraft.getWindow().getScreenWidth());
        int x = (int) (minecraft.mouseHandler.xpos() * scale);
        int y = (int) (minecraft.mouseHandler.ypos() * scale);
        ItemStack found = null;
        try {
            if (Platform.isModLoaded("jei")) found = net.vg.lootexplorer.compat.jei.LootExplorerJeiPlugin.hovered();
            if (found == null && Platform.isModLoaded("emi")) found = net.vg.lootexplorer.compat.emi.EmiHover.hovered(x, y);
            if (found == null && Platform.isModLoaded("roughlyenoughitems")) found = net.vg.lootexplorer.compat.rei.ReiHover.hovered(screen, x, y);
        } catch (LinkageError | RuntimeException ignored) {
            // a recipe viewer whose API changed: the slot under the mouse still works
        }
        return found;
    }

    private static Field hoveredField;
    private static boolean searched;

    /** AbstractContainerScreen.hoveredSlot: Forge/NeoForge expose it, Fabric needs the runtime field name. */
    static Slot hoveredSlot(AbstractContainerScreen<?> screen) {
        try {
            Method method = screen.getClass().getMethod("getSlotUnderMouse");
            return (Slot) method.invoke(screen);
        } catch (ReflectiveOperationException ignored) {
        }
        if (!searched) {
            searched = true;
            for (String name : new String[]{"hoveredSlot", "field_2787"}) {
                try {
                    hoveredField = AbstractContainerScreen.class.getDeclaredField(name);
                    hoveredField.setAccessible(true);
                    break;
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        }
        try {
            return hoveredField == null ? null : (Slot) hoveredField.get(screen);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }
}
