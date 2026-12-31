package net.vg.lootexplorer.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** The action-bar message, whose method name changed in 26.1. */
public final class ClientMessages {
    private ClientMessages() {}

    public static void overlay(Minecraft minecraft, Component message) {
        if (minecraft.player == null) return;
        //? if >=26.1 {
        minecraft.player.sendOverlayMessage(message);
        //? } else {
        /*minecraft.player.displayClientMessage(message, true);
        *///? }
    }
}
