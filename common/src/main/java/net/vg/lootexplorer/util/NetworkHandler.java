package net.vg.lootexplorer.util;

import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import dev.architectury.utils.Env;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.vg.lootexplorer.Constants;
import net.vg.lootexplorer.networking.LootPreviewRequestPayload;
import net.vg.lootexplorer.networking.LootPreviewResponsePayload;

import java.util.ArrayList;
import java.util.List;

/** Common packet registration, with the S2C receiver isolated in client code. */
public final class NetworkHandler {
    private NetworkHandler() {}

    public static void register() {
        //? if >=1.21 {
        NetworkManager.registerReceiver(NetworkManager.c2s(), LootPreviewRequestPayload.TYPE,
                LootPreviewRequestPayload.CODEC, (payload, context) ->
                        context.queue(() -> handleLootPreviewRequest(payload.lootTablePath(), payload.mode(), context)));
        if (Platform.getEnvironment() == Env.SERVER) {
            NetworkManager.registerS2CPayloadType(LootPreviewResponsePayload.TYPE, LootPreviewResponsePayload.CODEC);
        }
        //? } else {
        /*NetworkManager.registerReceiver(NetworkManager.c2s(), LootPreviewRequestPayload.ID, (buffer, context) -> {
            String path = buffer.readUtf();
            int mode = buffer.readVarInt();
            context.queue(() -> handleLootPreviewRequest(path, mode, context));
        });
        *///? }
    }

    /** Whether the server has Loot Explorer and can answer preview requests. */
    public static boolean serverCanPreview() {
        //? if >=1.21 {
        return NetworkManager.canServerReceive(LootPreviewRequestPayload.TYPE);
        //? } else {
        /*return NetworkManager.canServerReceive(LootPreviewRequestPayload.ID);
        *///? }
    }

    public static void requestLootPreview(String lootTablePath, int mode) {
        // Optional server installation: never send a channel the peer lacks.
        if (!serverCanPreview()) return;
        //? if >=1.21 {
        NetworkManager.sendToServer(new LootPreviewRequestPayload(lootTablePath, mode));
        //? } else {
        /*var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            buffer.writeUtf(lootTablePath);
            buffer.writeVarInt(mode);
            NetworkManager.sendToServer(LootPreviewRequestPayload.ID, buffer);
        } catch (RuntimeException failed) { buffer.release(); throw failed; } // once sent, the packet owns the buffer
        *///? }
    }

    private static void handleLootPreviewRequest(String path, int mode, NetworkManager.PacketContext context) {
        if (context.getEnvironment() != Env.SERVER || !(context.getPlayer() instanceof ServerPlayer player)
                || path.length() > 256 || net.minecraft.resources.Identifier.tryParse(path) == null) return;
        sendPreview(player, path, mode);
    }

    /** Computes and sends a preview of a table to a player; also used by /lootexplorer preview. */
    public static void sendPreview(ServerPlayer player, String path, int mode) {
        Constants.LOGGER.debug("Loot preview request for {} (mode {})", path, mode);
        LootPreviewResponsePayload response;
        LootFamily family = LootFamily.of(ModIds.parse(path));
        if (mode == LootPreviewResponsePayload.ROLL) {
            List<ItemStack> roll = LootSummary.rollOnce(player, path);
            int slots = family.containerSize > 1 ? family.containerSize : Math.max(1, Math.min(54, roll.size()));
            String info = "One real roll: " + family.label.toLowerCase(java.util.Locale.ROOT);
            response = new LootPreviewResponsePayload(path, mode, slots, info, roll, List.of());
        } else {
            LootSummary summary = LootSummary.get(player, path);
            String info;
            if (summary.missing) info = "No loot table with this name";
            else if (summary.failed) info = "Rolling failed, see the log";
            else {
                info = summary.rolls + " rolls as " + family.label.toLowerCase(java.util.Locale.ROOT);
                if (summary.emptyRolls > 0) info += String.format(", empty %.0f%%", 100.0 * summary.emptyRolls / Math.max(1, summary.rolls));
            }
            response = new LootPreviewResponsePayload(path, mode, 0, info, new ArrayList<>(summary.displayStacks()), summary.labels());
        }
        //? if >=1.21 {
        if (NetworkManager.canPlayerReceive(player, LootPreviewResponsePayload.TYPE)) {
            NetworkManager.sendToPlayer(player, response);
        }
        //? } else {
        /*// Architectury 9 on Forge syncs the client's C2S ids instead of its S2C ids, so there a client with
        // Loot Explorer only shows up as able to receive the request channel.
        if (NetworkManager.canPlayerReceive(player, LootPreviewResponsePayload.ID)
                || NetworkManager.canPlayerReceive(player, LootPreviewRequestPayload.ID)) {
            var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                response.write(buffer);
                NetworkManager.sendToPlayer(player, LootPreviewResponsePayload.ID, buffer);
            } catch (RuntimeException failed) { buffer.release(); throw failed; } // once sent, the packet owns the buffer
        }
        *///? }
    }
}
