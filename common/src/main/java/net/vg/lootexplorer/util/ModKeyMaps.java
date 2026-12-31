package net.vg.lootexplorer.util;

import com.mojang.blaze3d.platform.InputConstants;
import dev.architectury.event.events.client.ClientTickEvent;
import dev.architectury.registry.client.keymappings.KeyMappingRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
//? if >=1.21 {
import net.minecraft.core.component.DataComponents;
//? }
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
//? if >=1.21 {
import net.minecraft.world.item.component.SeededContainerLoot;
//? }
import net.vg.lootexplorer.Constants;
import net.vg.lootexplorer.inventory.LootPreviewInventory;
import net.vg.lootexplorer.inventory.LootPreviewMenu;
import net.vg.lootexplorer.inventory.LootPreviewScreen;

import java.util.List;

public class ModKeyMaps {

    //? if >=26.1 {
    public static final KeyMapping.Category LOOT_EXPLORER_CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Constants.MOD_ID, "misc"));
    //? } else {
    /*private static final String LOOT_EXPLORER_CATEGORY = "category.lootexplorer";
    *///? }

    public static final KeyMapping CUSTOM_KEYMAPPING = new KeyMapping(
            "key.copy_loot_table",
            //? if >=26.3 {
            /*InputConstants.Type.KEYBOARD,
            *///? } else {
            InputConstants.Type.KEYSYM,
            //? }
            // 26.2 added a vanilla Friends key on O; a shared key only fires one of them
            //? if >=26.2 {
            /*InputConstants.KEY_J,
            *///? } else {
            InputConstants.KEY_O,
            //? }
            LOOT_EXPLORER_CATEGORY
    );

    public static final KeyMapping PREVIEW_LOOT_TABLE_KEY = new KeyMapping(
            "key.preview_loot_table",
            //? if >=26.3 {
            /*InputConstants.Type.KEYBOARD,
            *///? } else {
            InputConstants.Type.KEYSYM,
            //? }
            InputConstants.KEY_INSERT,
            LOOT_EXPLORER_CATEGORY
    );

    public static void register() {
        KeyMappingRegistry.register(CUSTOM_KEYMAPPING);
        KeyMappingRegistry.register(PREVIEW_LOOT_TABLE_KEY);

        ClientTickEvent.CLIENT_POST.register(minecraft -> {
            while (CUSTOM_KEYMAPPING.consumeClick()) {
                handleCopyLootTable(minecraft);
            }
            while (PREVIEW_LOOT_TABLE_KEY.consumeClick()) {
                net.vg.lootexplorer.client.PreviewKey.fromWorld(minecraft);
            }
        });

        // In a screen the key mapping doesn't fire; the item under the mouse is previewed instead.
        //? if >=26.1 {
        dev.architectury.event.events.client.ClientScreenInputEvent.KEY_PRESSED_PRE.register((minecraft, screen, event) -> {
            if (!PREVIEW_LOOT_TABLE_KEY.matches(event)) return dev.architectury.event.EventResult.pass();
        //? } else {
        /*dev.architectury.event.events.client.ClientScreenInputEvent.KEY_PRESSED_PRE.register((minecraft, screen, keyCode, scanCode, modifiers) -> {
            if (!PREVIEW_LOOT_TABLE_KEY.matches(keyCode, scanCode)) return dev.architectury.event.EventResult.pass();
        *///? }
            if (screen instanceof LootPreviewScreen || screen.getFocused() instanceof net.minecraft.client.gui.components.EditBox)
                return dev.architectury.event.EventResult.pass();
            return net.vg.lootexplorer.client.PreviewKey.fromScreen(minecraft, screen)
                    ? dev.architectury.event.EventResult.interruptTrue() : dev.architectury.event.EventResult.pass();
        });
    }

    /** Opens a table's possible loot: rolled by the server, or the items its JSON names if the server lacks the mod. */
    public static void previewTable(Minecraft minecraft, String table) {
        if (NetworkHandler.serverCanPreview()) {
            NetworkHandler.requestLootPreview(table, net.vg.lootexplorer.networking.LootPreviewResponsePayload.SUMMARY);
            return;
        }
        List<ItemStack> items = LootHandler.lootTableItemMap.get(table);
        if (items == null) {
            net.vg.lootexplorer.client.ClientMessages.overlay(minecraft, Component.translatable("lootexplorer.message.no_server_roll", table));
            return;
        }
        LootPreviewMenu menu = new LootPreviewMenu(0, minecraft.player.getInventory());
        LootPreviewScreen screen = new LootPreviewScreen(menu, minecraft.player.getInventory(),
                Component.translatable("lootexplorer.title.named", LootNames.title(table)), items);
        //? if >=26.2 {
        /*minecraft.gui.setScreen(screen);
        *///? } else {
        minecraft.setScreen(screen);
        //? }
    }

    private static void handleCopyLootTable(Minecraft minecraft) {
        if (minecraft.player != null && minecraft.player.getMainHandItem() != null) {
            ItemStack mainHandItem = minecraft.player.getMainHandItem();

            if (!ItemPreviewData.lore(mainHandItem).isEmpty()) {
                List<Component> lore = ItemPreviewData.lore(mainHandItem);
                if (!lore.isEmpty()) {
                    Component loreText = lore.get(0);
                    String loreString = loreText.getString();

                    loreString = net.minecraft.util.StringUtil.stripColor(loreString);
                    minecraft.keyboardHandler.setClipboard(loreString);
                    net.vg.lootexplorer.client.ClientMessages.overlay(minecraft, Component.translatable("lootexplorer.message.copied", loreString));
                }
            }
        }
    }

}
