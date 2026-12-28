package net.vg.lootexplorer.inventory;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.vg.lootexplorer.networking.LootPreviewResponsePayload;
import net.vg.lootexplorer.util.NetworkHandler;

import java.util.ArrayList;
import java.util.List;

// Legacy uses immediate rendering and positional input; layout and scroll behavior match the canonical screen.
public class LootPreviewScreen extends AbstractContainerScreen<LootPreviewMenu> {
    private static final ResourceLocation CONTAINER_BACKGROUND = net.vg.lootexplorer.util.ModIds.id("minecraft", "textures/gui/container/creative_inventory/tab_items.png");
    private static final ResourceLocation CHEST_BACKGROUND = net.vg.lootexplorer.util.ModIds.id("minecraft", "textures/gui/container/generic_54.png");
    //? if >=1.21 {
    private static final ResourceLocation SCROLLER = net.vg.lootexplorer.util.ModIds.id("minecraft", "container/creative_inventory/scroller");
    //? } else {
    /*private static final ResourceLocation SCROLLER_TABS = net.vg.lootexplorer.util.ModIds.id("minecraft", "textures/gui/container/creative_inventory/tabs.png");
    *///? }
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
    private final int chestRows;
    private final String info;

    public LootPreviewScreen(LootPreviewMenu menu, Inventory inventory, Component title, List<ItemStack> itemList) {
        this(menu, inventory, title, itemList, List.of(), null, LootPreviewResponsePayload.SUMMARY, 0, "");
    }

    public LootPreviewScreen(LootPreviewMenu menu, Inventory inventory, Component title, List<ItemStack> itemList,
                             List<String> labels, String table, int mode, int slots, String info) {
        super(menu, inventory, title);
        this.mode = mode;
        this.chestRows = Math.max(1, Math.min(6, (slots + COLS - 1) / COLS));
        this.imageWidth = rollView() ? 176 : 195;
        this.imageHeight = rollView() ? 17 + 18 * chestRows + 7 : PANEL_HEIGHT;
        this.inventoryLabelY = this.imageHeight - 94;
        if (itemList != null) this.items.addAll(itemList);
        if (labels != null) this.labels.addAll(labels);
        this.table = table;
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
        int shown = index - getScrollItemIndex();
        if (shown < 0 || shown >= ROWS * COLS) return null;
        return new int[]{this.leftPos + 9 + (shown % COLS) * 18, this.topPos + 18 + (shown / COLS) * 18};
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        //? if >=1.21 {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        //? } else {
        /*this.renderBackground(guiGraphics);
        *///? }
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int i = this.leftPos;
        int j = this.topPos;

        if (rollView()) {
            guiGraphics.blit(CHEST_BACKGROUND, i, j, 0f, 0f, this.imageWidth, 17 + chestRows * 18, 256, 256);
            guiGraphics.blit(CHEST_BACKGROUND, i, j + 17 + chestRows * 18, 0f, 215f, this.imageWidth, 7, 256, 256);
        } else {
            guiGraphics.blit(CONTAINER_BACKGROUND, i, j, 0f, 0f, this.imageWidth, 107, 256, 256);
            for (int extra = 0; extra < ROWS - 5; extra++)
                guiGraphics.blit(CONTAINER_BACKGROUND, i, j + 107 + extra * 18, 0f, 89f, this.imageWidth, 18, 256, 256);
            int bottom = j + 107 + 18 * (ROWS - 5);
            guiGraphics.blit(CONTAINER_BACKGROUND, i, bottom, 0f, 129f, this.imageWidth, 7, 256, 256);
            guiGraphics.blit(CONTAINER_BACKGROUND, i + 174, bottom - 1, 174f, 128f, 14, 1, 256, 256); // scroll track's bottom edge
            if (this.canScroll) {
                int scrollbarPos = (int)((TRACK_HEIGHT - 17) * this.scrollOffs);
                // the handle is a sprite from 1.20.2; before that it sits in the creative tabs texture
                //? if >=1.21 {
                guiGraphics.blitSprite(SCROLLER, i + 175, j + 18 + scrollbarPos, 12, 15);
                //? } else {
                /*guiGraphics.blit(SCROLLER_TABS, i + 175, j + 18 + scrollbarPos, 232, 0, 12, 15);
                *///? }
            }
        }

        for (int index = 0; index < items.size(); index++) {
            int[] pos = slotPos(index);
            if (pos == null) continue;
            ItemStack stack = items.get(index);
            if (stack.isEmpty()) continue;
            guiGraphics.renderItem(stack, pos[0], pos[1]);
            String label = index < labels.size() ? labels.get(index) : null;
            if (label == null || label.isEmpty()) guiGraphics.renderItemDecorations(this.font, stack, pos[0], pos[1]);
            else guiGraphics.renderItemDecorations(this.font, stack, pos[0], pos[1], label);
        }

        if (!info.isEmpty()) {
            guiGraphics.drawString(this.font, info, this.width / 2 - this.font.width(info) / 2, j + this.imageHeight + 4, 0xFFFFFF, true);
        }
        if (items.isEmpty()) {
            String empty = rollView() ? "This roll gave nothing" : "Nothing to show";
            guiGraphics.drawString(this.font, empty, i + this.imageWidth / 2 - this.font.width(empty) / 2, j + 40, 4210752, false);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.font.plainSubstrByWidth(this.title.getString(), this.imageWidth - 16),
                this.titleLabelX, this.titleLabelY, 4210752, false);
    }

    @Override
    protected void renderTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        for (int index = 0; index < items.size(); index++) {
            int[] pos = slotPos(index);
            if (pos == null || items.get(index).isEmpty()) continue;
            if (mouseX >= pos[0] && mouseX < pos[0] + 16 && mouseY >= pos[1] && mouseY < pos[1] + 16) {
                guiGraphics.renderTooltip(this.font, items.get(index), mouseX, mouseY);
                return;
            }
        }
        super.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.canScroll && button == 0
                && mouseX >= (double)(this.leftPos + 175) && mouseX < (double)(this.leftPos + 187)
                && mouseY >= (double)this.topPos && mouseY < (double)(this.topPos + this.imageHeight)) {
            this.scrolling = true;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.scrolling && this.canScroll) {
            int top = this.topPos + 18;
            int bottom = top + TRACK_HEIGHT;
            this.scrollOffs = ((float)mouseY - (float)top - 7.5F) / ((float)(bottom - top) - 15.0F);
            this.scrollOffs = Mth.clamp(this.scrollOffs, 0.0F, 1.0F);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    //? if >=1.21 {
    public boolean mouseScrolled(double d, double e, double f, double g) {
    //? } else {
    /*public boolean mouseScrolled(double d, double e, double g) {
    *///? }
        if (this.canScroll && !items.isEmpty()) {
            int maxRows = Math.max(1, (int) Math.ceil((double) items.size() / COLS) - ROWS);
            float delta = (float)g / (float)maxRows;
            this.scrollOffs = Mth.clamp(this.scrollOffs - delta, 0.0F, 1.0F);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            this.scrolling = false;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
