package net.vg.lootexplorer.inventory;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.vg.lootexplorer.networking.LootPreviewResponsePayload;
import net.vg.lootexplorer.util.NetworkHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * Two views of a loot table. "Possible loot": every kind of item the table gives, with its chance
 * and amount in the tooltip and the amount range on the slot. "One roll": a single real roll in
 * the slots a real container would use.
 */
public class LootPreviewScreen extends AbstractContainerScreen<LootPreviewMenu> {
    private static final Identifier CONTAINER_BACKGROUND = Identifier.fromNamespaceAndPath("minecraft", "textures/gui/container/creative_inventory/tab_items.png");
    private static final Identifier CHEST_BACKGROUND = Identifier.fromNamespaceAndPath("minecraft", "textures/gui/container/generic_54.png");
    private static final Identifier SCROLLER = Identifier.fromNamespaceAndPath("minecraft", "container/creative_inventory/scroller");
    private static final int ROWS = 7;
    private static final int COLS = 9;
    // The creative tab texture has 5 item rows; the panel repeats its last row strip for the extra rows.
    private static final int PANEL_HEIGHT = 107 + 18 * (ROWS - 5) + 7;
    private static final int TRACK_HEIGHT = 18 * (ROWS - 5) + 90; // vanilla 112 for 5 rows + hotbar
    private float scrollOffs;
    private boolean scrolling;
    private final List<ItemStack> items = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private boolean canScroll = false;
    private final String table;
    private final int mode;
    private final int slots;
    private final int chestRows;
    private final String info;

    public LootPreviewScreen(LootPreviewMenu menu, Inventory inventory, Component title, List<ItemStack> itemList) {
        this(menu, inventory, title, itemList, List.of(), null, LootPreviewResponsePayload.SUMMARY, 0, "");
    }

    public LootPreviewScreen(LootPreviewMenu menu, Inventory inventory, Component title, List<ItemStack> itemList,
                             List<String> labels, String table, int mode, int slots, String info) {
        super(menu, inventory, title, mode == LootPreviewResponsePayload.ROLL ? 176 : 195,
                mode == LootPreviewResponsePayload.ROLL ? 17 + 18 * Math.max(1, Math.min(6, (slots + COLS - 1) / COLS)) + 7 : PANEL_HEIGHT);
        this.inventoryLabelY = this.imageHeight - 94;
        if (itemList != null) this.items.addAll(itemList);
        if (labels != null) this.labels.addAll(labels);
        this.table = table;
        this.mode = mode;
        this.slots = slots;
        this.chestRows = Math.max(1, Math.min(6, (slots + COLS - 1) / COLS));
        this.info = info == null ? "" : info;
    }

    private boolean rollView() {
        return mode == LootPreviewResponsePayload.ROLL;
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2 - 14;
        this.canScroll = !rollView() && this.items.size() > ROWS * COLS;
        if (table != null && NetworkHandler.serverCanPreview()) {
            int y = this.topPos + this.imageHeight + 16;
            int x = this.width / 2;
            this.addRenderableWidget(Button.builder(Component.literal("Possible loot"),
                    b -> NetworkHandler.requestLootPreview(table, LootPreviewResponsePayload.SUMMARY)).bounds(x - 92, y, 90, 20).build());
            this.addRenderableWidget(Button.builder(Component.literal(rollView() ? "Roll again" : "Roll once"),
                    b -> NetworkHandler.requestLootPreview(table, LootPreviewResponsePayload.ROLL)).bounds(x + 2, y, 90, 20).build());
        }
    }

    private int getScrollItemIndex() {
        if (!canScroll) return 0;
        int maxRows = Math.max(0, (int) Math.ceil((double) items.size() / COLS) - ROWS);
        return (int) (this.scrollOffs * maxRows + 0.5F) * COLS;
    }

    /** Top-left of the item drawn for list index {@code index}, or null when it is scrolled out of view. */
    private int[] slotPos(int index) {
        if (rollView()) {
            if (index >= chestRows * COLS) return null;
            return new int[]{this.leftPos + 8 + (index % COLS) * 18, this.topPos + 18 + (index / COLS) * 18};
        }
        int first = getScrollItemIndex();
        int shown = index - first;
        if (shown < 0 || shown >= ROWS * COLS) return null;
        return new int[]{this.leftPos + 9 + (shown % COLS) * 18, this.topPos + 18 + (shown / COLS) * 18};
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        int i = this.leftPos;
        int j = this.topPos;

        if (rollView()) {
            guiGraphics.blit(RenderPipelines.GUI_TEXTURED, CHEST_BACKGROUND, i, j, 0f, 0f, this.imageWidth, 17 + chestRows * 18, 256, 256);
            guiGraphics.blit(RenderPipelines.GUI_TEXTURED, CHEST_BACKGROUND, i, j + 17 + chestRows * 18, 0f, 215f, this.imageWidth, 7, 256, 256);
        } else {
            guiGraphics.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_BACKGROUND, i, j, 0f, 0f, this.imageWidth, 107, 256, 256);
            for (int extra = 0; extra < ROWS - 5; extra++)
                guiGraphics.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_BACKGROUND, i, j + 107 + extra * 18, 0f, 89f, this.imageWidth, 18, 256, 256);
            int bottom = j + 107 + 18 * (ROWS - 5);
            guiGraphics.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_BACKGROUND, i, bottom, 0f, 129f, this.imageWidth, 7, 256, 256);
            guiGraphics.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_BACKGROUND, i + 174, bottom - 1, 174f, 128f, 14, 1, 256, 256); // scroll track's bottom edge
            if (this.canScroll) {
                int scrollbarPos = (int)((TRACK_HEIGHT - 17) * this.scrollOffs);
                guiGraphics.blitSprite(RenderPipelines.GUI_TEXTURED, SCROLLER, i + 175, j + 18 + scrollbarPos, 12, 15);
            }
        }

        for (int index = 0; index < items.size(); index++) {
            int[] pos = slotPos(index);
            if (pos == null) continue;
            ItemStack stack = items.get(index);
            if (stack.isEmpty()) continue;
            guiGraphics.item(stack, pos[0], pos[1]);
            String label = index < labels.size() ? labels.get(index) : null;
            if (label == null || label.isEmpty()) guiGraphics.itemDecorations(this.font, stack, pos[0], pos[1]);
            else guiGraphics.itemDecorations(this.font, stack, pos[0], pos[1], label);
        }

        if (!info.isEmpty()) {
            guiGraphics.text(this.font, Component.literal(info), this.width / 2 - this.font.width(info) / 2, j + this.imageHeight + 4, 0xFFFFFFFF, true);
        }
        if (items.isEmpty()) {
            String empty = rollView() ? "This roll gave nothing" : "Nothing to show";
            guiGraphics.text(this.font, Component.literal(empty), i + this.imageWidth / 2 - this.font.width(empty) / 2, j + 40, 0xFF404040, false);
        }

        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        String text = this.font.plainSubstrByWidth(this.title.getString(), this.imageWidth - 16);
        guiGraphics.text(this.font, Component.literal(text), this.titleLabelX, this.titleLabelY, 0xFF404040, false); // 26.x text needs alpha
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        for (int index = 0; index < items.size(); index++) {
            int[] pos = slotPos(index);
            if (pos == null || items.get(index).isEmpty()) continue;
            if (mouseX >= pos[0] && mouseX < pos[0] + 16 && mouseY >= pos[1] && mouseY < pos[1] + 16) {
                guiGraphics.setTooltipForNextFrame(this.font, items.get(index), mouseX, mouseY);
                return;
            }
        }
        super.extractTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean consumed) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (this.canScroll && button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT
                && mouseX >= (double)(this.leftPos + 175) && mouseX < (double)(this.leftPos + 187)
                && mouseY >= (double)this.topPos && mouseY < (double)(this.topPos + this.imageHeight)) {
            this.scrolling = true;
            return true;
        }
        return super.mouseClicked(event, consumed);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseY = event.y();
        if (this.scrolling && this.canScroll) {
            int top = this.topPos + 18;
            int bottom = top + TRACK_HEIGHT;
            this.scrollOffs = ((float)mouseY - (float)top - 7.5F) / ((float)(bottom - top) - 15.0F);
            this.scrollOffs = Mth.clamp(this.scrollOffs, 0.0F, 1.0F);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double d, double e, double f, double g) {
        if (this.canScroll && !items.isEmpty()) {
            int maxRows = Math.max(1, (int) Math.ceil((double) items.size() / COLS) - ROWS);
            float delta = (float)g / (float)maxRows;
            this.scrollOffs = Mth.clamp(this.scrollOffs - delta, 0.0F, 1.0F);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            this.scrolling = false;
        }
        return super.mouseReleased(event);
    }
}
