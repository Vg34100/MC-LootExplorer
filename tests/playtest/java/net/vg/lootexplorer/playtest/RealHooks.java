package net.vg.lootexplorer.playtest;

import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.vg.lootexplorer.inventory.LootPreviewScreen;
import net.vg.lootexplorer.util.ItemPreviewData;
import net.vg.playtest.Playtest;

/**
 * Real-play finders and checks for Loot Explorer (test only, every version). They find where things are
 * drawn and read state; the scenario clicks, scrolls and presses keys with the harness's real input.
 */
public final class RealHooks {
    private RealHooks() {}

    private static Object field(Object target, Class<?> from, String name) throws Exception {
        for (Class<?> c = from; c != null; c = c.getSuperclass()) {
            try { var f = c.getDeclaredField(name); f.setAccessible(true); return f.get(target); } catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(name);
    }

    private static Object call(Object target, String name, Object... args) throws Exception {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass())
            for (Method m : c.getDeclaredMethods()) if (m.getName().equals(name) && m.getParameterCount() == args.length) { m.setAccessible(true); return m.invoke(target, args); }
        throw new NoSuchMethodException(name);
    }

    private static CreativeModeTab creativeTab(String path) {
        for (CreativeModeTab tab : BuiltInRegistries.CREATIVE_MODE_TAB)
            if (String.valueOf(BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab)).equals("lootexplorer:" + path + "_group")) return tab;
        throw new IllegalStateException("no creative tab lootexplorer:" + path + "_group");
    }

    private static Screen creative(Minecraft mc) {
        Screen screen = Playtest.screen(mc);
        if (screen == null || !screen.getClass().getSimpleName().contains("CreativeModeInventoryScreen") && !screen.getClass().getName().contains("CreativeModeInventoryScreen"))
            throw new IllegalStateException("the creative inventory is not open: " + screen);
        return screen;
    }

    /** Whether the loader shows this tab on the creative screen's current page (true when there are no pages). */
    private static boolean onCurrentPage(Screen screen, CreativeModeTab tab) {
        try { /* Fabric API */
            int page = (int) call(screen, "getPage", tab);
            return page == (int) call(screen, "getCurrentPage");
        } catch (Exception ignored) { }
        try { /* Fabric API on 1.20.1 */
            return (int) call(tab, "getPage") == (int) call(screen, "fabric_currentPage");
        } catch (Exception ignored) { }
        try { /* NeoForge */
            Object page = call(screen, "getCurrentPage");
            return ((java.util.List<?>) call(page, "getVisibleTabs")).contains(tab);
        } catch (Exception ignored) { }
        return true;
    }

    /**
     * click @...#tab container|brushable : that Loot Explorer creative tab, or the next-page arrow while the tab
     * is on another page (repeat the click until #tabIs passes).
     */
    public static int[] tab(Minecraft mc, String args) throws Exception {
        Screen screen = creative(mc);
        CreativeModeTab tab = creativeTab(args.trim());
        if (!onCurrentPage(screen, tab)) {
            net.minecraft.client.gui.components.AbstractWidget next = null;
            for (var child : screen.children())
                if (child instanceof net.minecraft.client.gui.components.AbstractWidget w && w.visible && w.isActive() && !(w instanceof net.minecraft.client.gui.components.EditBox)
                        && (next == null || w.getX() > next.getX())) next = w;
            if (next == null) throw new IllegalStateException("tab " + args + " is on another page and there is no page button");
            Playtest.note("tab " + args.trim() + " is on another page; next-page button at " + next.getX() + "," + next.getY());
            return new int[]{next.getX() + next.getWidth() / 2, next.getY() + next.getHeight() / 2};
        }
        // checkTabClicked takes the mouse relative to the screen's corner; top-row tabs sit above it (negative y)
        int left = (int) field(screen, net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class, "leftPos");
        int top = (int) field(screen, net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class, "topPos");
        for (int y = -40; y < 200; y++) for (int x = -40; x < 240; x++)
            if ((boolean) call(screen, "checkTabClicked", tab, (double) x + 0.5, (double) y + 0.5)) return new int[]{left + x + 13, top + y + 16};
        throw new IllegalStateException("tab " + args + " is not drawn on the creative screen");
    }

    /** expect ...#tabIs container|brushable : the creative screen shows that tab. */
    public static boolean tabIs(Minecraft mc, String args) throws Exception {
        Screen screen = creative(mc);
        Object selected = field(null, screen.getClass(), "selectedTab");
        Playtest.note("creative tab " + BuiltInRegistries.CREATIVE_MODE_TAB.getKey((CreativeModeTab) selected));
        return selected == creativeTab(args.trim());
    }

    /** click @...#slot N : the middle of menu slot N of the open container screen (creative item grid: 0-44, hotbar row: 45-53). */
    public static int[] slot(Minecraft mc, String args) throws Exception {
        Screen screen = Playtest.screen(mc);
        var menu = (net.minecraft.world.inventory.AbstractContainerMenu) call(screen, "getMenu");
        var slot = menu.slots.get(Integer.parseInt(args.trim()));
        int left = (int) field(screen, net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class, "leftPos");
        int top = (int) field(screen, net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class, "topPos");
        return new int[]{left + slot.x + 8, top + slot.y + 8};
    }

    /** click @...#biggest : the creative grid slot (0-44) whose loot table lists the most items, so the preview has something to scroll. */
    public static int[] biggest(Minecraft mc, String args) throws Exception {
        Screen screen = Playtest.screen(mc);
        var menu = (net.minecraft.world.inventory.AbstractContainerMenu) call(screen, "getMenu");
        int best = -1, bestSize = -1;
        for (int i = 0; i < 45 && i < menu.slots.size(); i++) {
            var lore = ItemPreviewData.lore(menu.slots.get(i).getItem());
            if (lore.isEmpty()) continue;
            var items = net.vg.lootexplorer.util.LootHandler.lootTableItemMap.get(net.minecraft.util.StringUtil.stripColor(lore.get(0).getString()));
            if (items != null && items.size() > bestSize) { best = i; bestSize = items.size(); }
        }
        if (best < 0) throw new IllegalStateException("no loot item in the creative grid");
        Playtest.note("biggest loot table on this page: slot " + best + " with " + bestSize + " items");
        return slot(mc, String.valueOf(best));
    }

    /**
     * server ...#bigTable : registers an 80-item test loot table and puts a preview chest for it in hotbar slot 1.
     * No vanilla table lists more than 63 items, so without this the preview's scroll bar never shows.
     */
    public static void bigTable(net.minecraft.server.level.ServerPlayer player, String args) { // playtest-allow: setup: no vanilla loot table is big enough to scroll; the preview key, wheel and drag stay real input
        var items = new java.util.ArrayList<net.minecraft.world.item.ItemStack>();
        for (var item : BuiltInRegistries.ITEM) {
            if (items.size() >= 80) break;
            if (item != net.minecraft.world.item.Items.AIR) items.add(new net.minecraft.world.item.ItemStack(item));
        }
        net.vg.lootexplorer.util.LootHandler.lootTableItemMap.put("playtest:big_table", items);
        net.vg.lootexplorer.util.LootSummary.putOverride("playtest:big_table", items);
        var chest = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHEST);
        ItemPreviewData.mark(chest);
        ItemPreviewData.lore(chest, java.util.List.of(net.minecraft.network.chat.Component.literal("playtest:big_table")));
        player.getInventory().setItem(0, chest);
        player.inventoryMenu.broadcastChanges();
    }

    /** expect ...#holdsLoot : the main hand holds a Loot Explorer item (a loot table preview item). */
    public static boolean holdsLoot(Minecraft mc, String args) {
        var lore = ItemPreviewData.lore(mc.player.getMainHandItem());
        Playtest.note("hand " + mc.player.getMainHandItem() + " lore " + (lore.isEmpty() ? "-" : lore.get(0).getString()));
        return !lore.isEmpty();
    }

    /** expect ...#previewOpen yes|no */
    public static boolean previewOpen(Minecraft mc, String args) {
        boolean open = Playtest.screen(mc) instanceof LootPreviewScreen;
        Playtest.note("loot preview open: " + open);
        return open == args.trim().equals("yes");
    }

    /** click/move @...#scrollbar FRACTION : a point on the preview's scroll bar (0 = top, 1 = bottom). */
    public static int[] scrollbar(Minecraft mc, String args) throws Exception {
        Screen screen = Playtest.screen(mc);
        if (!(screen instanceof LootPreviewScreen)) throw new IllegalStateException("the loot preview is not open");
        int left = (int) field(screen, net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class, "leftPos");
        int top = (int) field(screen, net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class, "topPos");
        float f = Float.parseFloat(args.trim());
        int track = (int) field(null, LootPreviewScreen.class, "TRACK_HEIGHT");
        return new int[]{left + 181, top + 18 + 7 + Math.round(f * (track - 15))};
    }

    /** expect ...#scrolled MIN MAX : the preview's scroll position (0..1) is within MIN..MAX. */
    public static boolean scrolled(Minecraft mc, String args) throws Exception {
        String[] a = args.trim().split("\\s+");
        float offs = (float) field(Playtest.screen(mc), LootPreviewScreen.class, "scrollOffs");
        Playtest.note("preview scroll " + offs);
        return offs >= Float.parseFloat(a[0]) && offs <= Float.parseFloat(a[1]);
    }

    /** expect ...#canScroll : the preview has more items than fit (so scrolling can be checked). */
    public static boolean canScroll(Minecraft mc, String args) throws Exception {
        boolean can = (boolean) field(Playtest.screen(mc), LootPreviewScreen.class, "canScroll");
        Playtest.note("preview can scroll: " + can);
        return can;
    }

    /** click/move @...#previewItem ITEM_ID... : the middle of the first preview slot showing one of these items. */
    public static int[] previewItem(Minecraft mc, String args) throws Exception {
        Screen screen = Playtest.screen(mc);
        if (!(screen instanceof LootPreviewScreen)) throw new IllegalStateException("the loot preview is not open");
        @SuppressWarnings("unchecked")
        var items = (java.util.List<net.minecraft.world.item.ItemStack>) field(screen, LootPreviewScreen.class, "items");
        var wanted = java.util.Arrays.asList(args.trim().split("\\s+")); // any of these ids (items differ per version)
        for (int i = 0; i < items.size(); i++) {
            if (!wanted.contains(BuiltInRegistries.ITEM.getKey(items.get(i).getItem()).toString())) continue;
            int[] pos = (int[]) call(screen, "slotPos", i);
            if (pos != null) return new int[]{pos[0] + 8, pos[1] + 8};
        }
        throw new IllegalStateException("the preview shows no " + args.trim());
    }

    /** expect ...#previewShows ITEM_ID... : the open preview lists every one of these items (logs what it shows). */
    public static boolean previewShows(Minecraft mc, String args) throws Exception {
        Screen screen = Playtest.screen(mc);
        if (!(screen instanceof LootPreviewScreen)) return false;
        @SuppressWarnings("unchecked")
        var items = (java.util.List<net.minecraft.world.item.ItemStack>) field(screen, LootPreviewScreen.class, "items");
        @SuppressWarnings("unchecked")
        var labels = (java.util.List<String>) field(screen, LootPreviewScreen.class, "labels");
        var shown = new java.util.LinkedHashSet<String>();
        StringBuilder log = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).isEmpty()) continue;
            String id = BuiltInRegistries.ITEM.getKey(items.get(i).getItem()).toString();
            shown.add(id);
            log.append(id.replace("minecraft:", "")).append(i < labels.size() && !labels.get(i).isEmpty() ? " x" + labels.get(i) : "").append(", ");
        }
        Playtest.note(screen.getTitle().getString() + ": " + log);
        for (String want : args.trim().split("\\s+")) if (!want.isEmpty() && !shown.contains(want)) return false;
        return true;
    }

    /**
     * server ...#giveLootChest TABLE : a plain chest that only carries the loot table (no Loot Explorer lore), the
     * same data a loot chest picked from the world has. Works on 1.20.1 (BlockEntityTag) and 1.21+ (container_loot).
     */
    public static void giveLootChest(net.minecraft.server.level.ServerPlayer player, String args) { // playtest-allow: setup: give syntax differs per version; the preview key stays real input
        var chest = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHEST);
        ItemPreviewData.containerLoot(chest, net.vg.lootexplorer.util.ModIds.parse(args.trim()));
        player.getInventory().add(chest);
        player.inventoryMenu.broadcastChanges();
    }

    /** server ...#givePreview TABLE : the creative tab's preview item for that table (first one found); nothing if the table doesn't exist on this version. */
    public static void givePreview(net.minecraft.server.level.ServerPlayer player, String args) { // playtest-allow: setup: same item the creative tab holds; the preview key stays real input
        net.vg.lootexplorer.util.LootHandler.buildChests();
        var all = new java.util.ArrayList<net.minecraft.world.item.ItemStack>();
        all.addAll(net.vg.lootexplorer.util.LootHandler.containerList);
        all.addAll(net.vg.lootexplorer.util.LootHandler.brushableList);
        all.addAll(net.vg.lootexplorer.util.LootHandler.otherList);
        for (var stack : all) {
            var lore = ItemPreviewData.lore(stack);
            if (!lore.isEmpty() && net.minecraft.util.StringUtil.stripColor(lore.get(0).getString()).equals(args.trim())) {
                player.getInventory().add(stack.copy());
                player.inventoryMenu.broadcastChanges();
                Playtest.note("gave preview item for " + args.trim() + ": " + stack.getHoverName().getString());
                return;
            }
        }
        Playtest.note("no preview item for " + args.trim() + " on this version");
    }

    /** expect ...#serverCanPreview : the client sees the server's preview channel (logs the answer). */
    public static boolean serverCanPreview(Minecraft mc, String args) {
        boolean can = net.vg.lootexplorer.util.NetworkHandler.serverCanPreview();
        Playtest.note("server can preview: " + can + ", held loot table: " + ItemPreviewData.lootTableOf(mc.player.getMainHandItem()));
        return can;
    }
}
