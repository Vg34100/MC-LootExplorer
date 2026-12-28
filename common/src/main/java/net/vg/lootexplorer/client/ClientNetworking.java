package net.vg.lootexplorer.client;

import dev.architectury.networking.NetworkManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.vg.lootexplorer.inventory.LootPreviewMenu;
import net.vg.lootexplorer.inventory.LootPreviewScreen;
import net.vg.lootexplorer.networking.LootPreviewResponsePayload;
import net.vg.lootexplorer.util.ModKeyMaps;


/** Physical-client registration; common/server bootstrap never loads this class. */
public final class ClientNetworking {
    private ClientNetworking() {}

    public static void init() {
        ModKeyMaps.register();
        //? if >=1.21 {
        NetworkManager.registerReceiver(NetworkManager.s2c(), LootPreviewResponsePayload.TYPE,
                LootPreviewResponsePayload.CODEC, (payload, context) ->
                        context.queue(() -> displayLootPreview(payload)));
        //? } else {
        /*NetworkManager.registerReceiver(NetworkManager.s2c(), LootPreviewResponsePayload.ID, (buffer, context) -> {
            LootPreviewResponsePayload payload = LootPreviewResponsePayload.read(buffer);
            context.queue(() -> displayLootPreview(payload));
        });
        *///? }
    }

    /** Opens (or replaces) the preview screen with the server's answer. */
    private static void displayLootPreview(LootPreviewResponsePayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        String table = payload.lootTablePath();
        String shortName = table.startsWith("minecraft:") ? table.substring(10) : table;
        String title = (payload.mode() == LootPreviewResponsePayload.ROLL ? "One roll: " : "Possible loot: ") + shortName;
        LootPreviewMenu menu = new LootPreviewMenu(0, minecraft.player.getInventory());
        LootPreviewScreen screen = new LootPreviewScreen(menu, minecraft.player.getInventory(), Component.literal(title),
                payload.items(), payload.labels(), table, payload.mode(), payload.slots(), payload.info());
        //? if >=26.2 {
        /*minecraft.gui.setScreen(screen);
        *///? } else {
        minecraft.setScreen(screen);
        //? }
    }
}
