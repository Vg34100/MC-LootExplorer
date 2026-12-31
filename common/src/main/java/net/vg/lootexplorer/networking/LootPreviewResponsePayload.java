package net.vg.lootexplorer.networking;

//? if >=1.21 {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//? }
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.vg.lootexplorer.util.ModIds;

import java.util.ArrayList;
import java.util.List;

/**
 * The server's answer: either the possible-loot summary (one stack per kind of item, stats in the
 * tooltips, count labels) or one real roll laid out in the container's slots ({@code slots} > 0).
 */
public class LootPreviewResponsePayload
        //? if >=1.21 {
        implements CustomPacketPayload
        //? }
{
    public static final int SUMMARY = 0;
    public static final int ROLL = 1;
    /** Every table that gives an item ({@code lootTablePath} is the item id); slots open those tables. */
    public static final int SOURCES = 2;
    /** Exactly what a placed container will hold (exact peek); laid out like {@link #ROLL}. */
    public static final int PLACED = 3;
    private static final int MAX_ITEMS = 4096;

    private final String lootTablePath;
    private final int mode;
    private final int slots;
    private final String info;
    private final List<ItemStack> items;
    private final List<String> labels;

    public static final Identifier ID = ModIds.id("loot_preview_response_v2");

    //? if >=1.21 {
    public static final Type<LootPreviewResponsePayload> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, LootPreviewResponsePayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeUtf(payload.lootTablePath);
                buf.writeVarInt(payload.mode);
                buf.writeVarInt(payload.slots);
                buf.writeUtf(payload.info);
                ItemStack.OPTIONAL_LIST_STREAM_CODEC.encode(buf, payload.items);
                buf.writeVarInt(payload.labels.size());
                payload.labels.forEach(buf::writeUtf);
            },
            (buf) -> {
                String path = buf.readUtf();
                int mode = buf.readVarInt();
                int slots = buf.readVarInt();
                String info = buf.readUtf();
                List<ItemStack> items = new ArrayList<>(ItemStack.OPTIONAL_LIST_STREAM_CODEC.decode(buf));
                int count = buf.readVarInt();
                if (count < 0 || count > MAX_ITEMS) throw new IllegalArgumentException("Invalid preview label count");
                List<String> labels = new ArrayList<>();
                for (int i = 0; i < count; i++) labels.add(buf.readUtf());
                return new LootPreviewResponsePayload(path, mode, slots, info, items, labels);
            }
    );
    //? }

    public LootPreviewResponsePayload(String lootTablePath, int mode, int slots, String info, List<ItemStack> items, List<String> labels) {
        this.lootTablePath = lootTablePath;
        this.mode = mode;
        this.slots = slots;
        this.info = info;
        this.items = items;
        this.labels = labels;
    }

    public String lootTablePath() { return lootTablePath; }
    public int mode() { return mode; }
    public int slots() { return slots; }
    public String info() { return info; }
    public List<ItemStack> items() { return items; }
    public List<String> labels() { return labels; }

    //? if >=1.21 {
    @Override
    public Type<?> type() {
        return TYPE;
    }
    //? }
    //? if <1.21 {
    /*public void write(net.minecraft.network.FriendlyByteBuf buffer) {
        buffer.writeUtf(lootTablePath);
        buffer.writeVarInt(mode);
        buffer.writeVarInt(slots);
        buffer.writeUtf(info);
        buffer.writeVarInt(items.size());
        items.forEach(buffer::writeItem);
        buffer.writeVarInt(labels.size());
        labels.forEach(buffer::writeUtf);
    }

    public static LootPreviewResponsePayload read(net.minecraft.network.FriendlyByteBuf buffer) {
        String path = buffer.readUtf();
        int mode = buffer.readVarInt();
        int slots = buffer.readVarInt();
        String info = buffer.readUtf();
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_ITEMS) throw new IllegalArgumentException("Invalid preview item count");
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < count; i++) items.add(buffer.readItem());
        int labelCount = buffer.readVarInt();
        if (labelCount < 0 || labelCount > MAX_ITEMS) throw new IllegalArgumentException("Invalid preview label count");
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < labelCount; i++) labels.add(buffer.readUtf());
        return new LootPreviewResponsePayload(path, mode, slots, info, items, labels);
    }
    *///? }
}
