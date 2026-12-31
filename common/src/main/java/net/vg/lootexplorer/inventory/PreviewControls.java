package net.vg.lootexplorer.inventory;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.vg.lootexplorer.networking.LootPreviewResponsePayload;
import net.vg.lootexplorer.util.LootFamily;
import net.vg.lootexplorer.util.ModIds;
import net.vg.lootexplorer.util.NetworkHandler;
import net.vg.lootexplorer.util.PreviewOptions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The preview screen's buttons and feel, shared by the 26.x and the older screen: the view buttons
 * under the panel, the context settings (Looting, how the mob died...) as vanilla option buttons
 * beside it, the chest sound on opening, the dice clack on Roll again and the one-roll slot fill.
 */
public final class PreviewControls {
    private PreviewControls() {}

    public static final int REVEAL_TICKS = 2;
    private static final RandomSource SOUND_RANDOM = RandomSource.create();

    public static List<Button> buttons(String table, int mode, int left, int top, int imageWidth, int imageHeight, int screenWidth) {
        List<Button> out = new ArrayList<>();
        int view = PreviewOptions.view(mode);
        int options = PreviewOptions.options(mode);
        if (table == null || !NetworkHandler.serverCanPreview() || view == LootPreviewResponsePayload.SOURCES) return out;
        boolean roll = view == LootPreviewResponsePayload.ROLL;
        int y = top + imageHeight + 16;
        int x = screenWidth / 2;
        out.add(Button.builder(Component.translatable("lootexplorer.preview.possible"),
                b -> NetworkHandler.requestLootPreview(table, PreviewOptions.with(LootPreviewResponsePayload.SUMMARY, options)))
                .bounds(x - 92, y, 90, 20).build());
        out.add(Button.builder(Component.translatable(roll ? "lootexplorer.preview.roll_again" : "lootexplorer.preview.roll_once"),
                b -> {
                    if (roll) dice();
                    NetworkHandler.requestLootPreview(table, PreviewOptions.with(LootPreviewResponsePayload.ROLL, options));
                }).bounds(x + 2, y, 90, 20).build());
        if (view == LootPreviewResponsePayload.PLACED) return out;

        List<PreviewOptions.Setting> settings = PreviewOptions.settingsFor(table, LootFamily.of(ModIds.parse(table)));
        // wide enough for the longest label any setting can show (translations run long)
        var font = Minecraft.getInstance().font;
        int widest = 0;
        for (PreviewOptions.Setting setting : settings) {
            int o = options;
            for (int step = 0; step < 5; step++, o = setting.next(o)) widest = Math.max(widest, font.width(setting.label(o)));
        }
        boolean beside = left >= 98;
        int width = beside ? Math.min(Math.max(90, widest + 12), left - 8) : 90;
        for (int i = 0; i < settings.size(); i++) {
            PreviewOptions.Setting setting = settings.get(i);
            int bx = beside ? left - width - 4 : x - 92 + (i % 2) * 94;
            int by = beside ? top + 4 + i * 22 : y + 24 + (i / 2) * 22;
            Component label = setting.label(options);
            Button button = Button.builder(label,
                    b -> NetworkHandler.requestLootPreview(table, PreviewOptions.with(view, setting.next(options))))
                    .bounds(bx, by, width, 20).build();
            // a label too long for the button scrolls like vanilla's; the tooltip shows it whole
            if (font.width(label) > width - 8) button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(label));
            out.add(button);
        }
        return out;
    }

    /** The chest opening sound, played when the panel first opens. */
    public static void opened(int mode) {
        if (PreviewOptions.view(mode) == LootPreviewResponsePayload.SOURCES) return;
        play(SimpleSoundInstance.forUI(SoundEvents.CHEST_OPEN, 0.9F + SOUND_RANDOM.nextFloat() * 0.1F, 0.5F));
    }

    /** A short clack for Roll again (an item frame turning, pitched up). */
    public static void dice() {
        play(SimpleSoundInstance.forUI(SoundEvents.ITEM_FRAME_ROTATE_ITEM, 1.4F + SOUND_RANDOM.nextFloat() * 0.3F, 0.6F));
    }

    /** One soft pop per item as the one-roll view fills, rising in pitch. */
    public static void pop(int shown, int total) {
        float pitch = 1.0F + 0.6F * shown / Math.max(1, total);
        play(SimpleSoundInstance.forUI(SoundEvents.ITEM_PICKUP, pitch, 0.15F));
    }

    /** The order items appear in the one-roll view: the filled slots, shuffled like the game scatters them. */
    public static List<Integer> revealOrder(List<net.minecraft.world.item.ItemStack> items) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) if (!items.get(i).isEmpty()) order.add(i);
        Collections.shuffle(order, new java.util.Random(items.size() * 31L + order.size()));
        return order;
    }

    private static void play(SimpleSoundInstance sound) {
        Minecraft.getInstance().getSoundManager().play(sound);
    }
}
