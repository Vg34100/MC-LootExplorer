package net.vg.lootexplorer.playtest;

import net.minecraft.client.Minecraft;
import net.vg.lootexplorer.client.LootExplorerConfigScreen;
import net.vg.playtest.Playtest;

/** Screens and language switching for UI and translation screenshots (test only). */
public final class UiHooks {
    private UiHooks() {}

    private static java.util.concurrent.CompletableFuture<?> reload;

    /** client ...#openConfig : the settings screen the mod list's Config button opens. */
    public static void openConfig(Minecraft mc, String args) { // playtest-allow: setup: the mod list differs per loader; the screen itself is what is checked
        Playtest.setScreen(mc, new LootExplorerConfigScreen(Playtest.screen(mc)));
    }

    /** expect ...#configOpen : the settings screen is showing. */
    public static boolean configOpen(Minecraft mc, String args) {
        return Playtest.screen(mc) instanceof LootExplorerConfigScreen;
    }

    /** client ...#lang CODE : select a game language and reload resources, like the language screen does. */
    public static void lang(Minecraft mc, String args) { // playtest-allow: setup: pick the game language for translation screenshots
        String code = args.trim();
        mc.options.languageCode = code;
        mc.getLanguageManager().setSelected(code);
        reload = mc.reloadResourcePacks();
        Playtest.note("language -> " + code);
    }

    /** waitfor ...#langReady CODE : true once CODE is selected and the resource reload finished. */
    public static boolean langReady(Minecraft mc, String args) {
        return reload != null && reload.isDone() && args.trim().equals(mc.getLanguageManager().getSelected());
    }
}
