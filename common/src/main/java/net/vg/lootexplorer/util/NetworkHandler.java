package net.vg.lootexplorer.util;

import dev.architectury.networking.NetworkManager;
import dev.architectury.platform.Platform;
import dev.architectury.utils.Env;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.vg.lootexplorer.Constants;
import net.vg.lootexplorer.config.LootExplorerConfig;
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
                || path.length() > 256) return;
        if (PreviewOptions.view(mode) == LootPreviewResponsePayload.PLACED) {
            sendPlaced(player, path);
            return;
        }
        if (net.minecraft.resources.Identifier.tryParse(path) == null) return;
        sendPreview(player, path, mode);
    }

    /**
     * The container the player looks at ({@code path} is "x y z"): with exactPeek on and a saved loot
     * seed, exactly what it will hold; otherwise its table's possible loot.
     */
    private static void sendPlaced(ServerPlayer player, String path) {
        String[] parts = path.trim().split(" ");
        if (parts.length != 3) return;
        net.minecraft.core.BlockPos pos;
        try {
            pos = new net.minecraft.core.BlockPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
        } catch (NumberFormatException e) {
            return;
        }
        if (player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos)) > 16 * 16) return;
        var blockEntity = player.level().getBlockEntity(pos);
        String table = ContainerLoot.table(blockEntity);
        if (table == null) {
            overlay(player, net.minecraft.network.chat.Component.translatable("lootexplorer.message.no_table_here"));
            return;
        }
        List<ItemStack> exact = LootExplorerConfig.exactPeek() ? ContainerLoot.exact(player, blockEntity) : null;
        if (exact == null) {
            sendPreview(player, table, LootPreviewResponsePayload.SUMMARY);
            return;
        }
        send(player, new LootPreviewResponsePayload(table, LootPreviewResponsePayload.PLACED, exact.size(),
                PreviewText.encode("lootexplorer.info.exact"), exact, List.of()));
    }

    private static void overlay(ServerPlayer player, net.minecraft.network.chat.Component message) {
        //? if >=26.1 {
        player.sendOverlayMessage(message);
        //? } else {
        /*player.displayClientMessage(message, true);
        *///? }
    }

    /** Computes and sends a preview of a table to a player; also used by /lootexplorer preview. */
    public static void sendPreview(ServerPlayer player, String path, int mode) {
        Constants.LOGGER.debug("Loot preview request for {} (mode {})", path, mode);
        LootPreviewResponsePayload response;
        int view = PreviewOptions.view(mode);
        int options = PreviewOptions.options(mode);
        if (view == LootPreviewResponsePayload.SOURCES) {
            var item = LootSources.item(path);
            if (item == null) return;
            List<ItemStack> sources = LootSources.stacks(player, item);
            response = new LootPreviewResponsePayload(path, LootPreviewResponsePayload.SOURCES, 0,
                    PreviewText.encode(sources.isEmpty() ? "lootexplorer.info.no_sources" : "lootexplorer.info.sources", sources.size()),
                    sources, List.of());
            send(player, response);
            return;
        }
        LootFamily family = LootFamily.of(ModIds.parse(path));
        if (view == LootPreviewResponsePayload.ROLL) {
            List<ItemStack> roll = MobDeaths.withLooting(player, PreviewOptions.looting(options), () -> LootSummary.rollOnce(player, path, options));
            int slots = family.containerSize > 1 ? family.containerSize : Math.max(1, Math.min(54, roll.size()));
            String info = PreviewText.encode("lootexplorer.info.roll", "#" + family.key());
            response = new LootPreviewResponsePayload(path, mode, slots, info, roll, List.of());
        } else {
            LootSummary summary = LootSummary.get(player, path, options);
            String info;
            if (summary.missing) info = PreviewText.encode("lootexplorer.info.missing");
            else if (summary.failed) info = PreviewText.encode("lootexplorer.info.failed");
            else if (summary.emptyRolls > 0) info = PreviewText.encode("lootexplorer.info.rolls_empty", summary.rolls, "#" + family.key(),
                    String.format("%.0f%%", 100.0 * summary.emptyRolls / Math.max(1, summary.rolls)));
            else info = PreviewText.encode("lootexplorer.info.rolls", summary.rolls, "#" + family.key());
            response = new LootPreviewResponsePayload(path, mode, 0, info, new ArrayList<>(summary.displayStacks()), summary.labels());
        }
        send(player, response);
    }

    private static void send(ServerPlayer player, LootPreviewResponsePayload response) {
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
