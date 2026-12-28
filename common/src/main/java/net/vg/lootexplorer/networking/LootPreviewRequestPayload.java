package net.vg.lootexplorer.networking;

//? if >=1.21 {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//? }
import net.minecraft.resources.Identifier;
import net.vg.lootexplorer.util.ModIds;

public class LootPreviewRequestPayload
        //? if >=1.21 {
        implements CustomPacketPayload
        //? }
{
    private final String lootTablePath;
    private final int mode;

    public static final Identifier ID = ModIds.id("loot_preview_request_v2");

    //? if >=1.21 {
    public static final Type<LootPreviewRequestPayload> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, LootPreviewRequestPayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeUtf(payload.lootTablePath);
                buf.writeVarInt(payload.mode);
            },
            (buf) -> new LootPreviewRequestPayload(buf.readUtf(), buf.readVarInt())
    );

    //? }

    public LootPreviewRequestPayload(String lootTablePath, int mode) {
        this.lootTablePath = lootTablePath;
        this.mode = mode;
    }

    public int mode() {
        return mode;
    }

    public String lootTablePath() {
        return lootTablePath;
    }

    //? if >=1.21 {
    @Override
    public Type<?> type() {
        return TYPE;
    }
    //? }
}
