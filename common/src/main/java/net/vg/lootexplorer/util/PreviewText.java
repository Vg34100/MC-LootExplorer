package net.vg.lootexplorer.util;

import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The preview's info line travels as a plain string so the packet stays the same: a translation key
 * and its arguments separated by U+0001; an argument starting with '#' is itself a key. The client
 * shows it in its own language. A string without the separator is shown as it is.
 */
public final class PreviewText {
    private static final char SEP = '\u0001';

    private PreviewText() {}

    public static String encode(String key, Object... args) {
        StringBuilder out = new StringBuilder().append(SEP).append(key);
        for (Object arg : args) out.append(SEP).append(arg);
        return out.toString();
    }

    public static Component decode(String text) {
        if (text == null || text.isEmpty()) return Component.empty();
        if (text.charAt(0) != SEP) return Component.literal(text);
        String[] parts = text.substring(1).split(String.valueOf(SEP), -1);
        List<Object> args = new ArrayList<>();
        for (int i = 1; i < parts.length; i++)
            args.add(parts[i].startsWith("#") ? Component.translatable(parts[i].substring(1)) : parts[i]);
        return Component.translatable(parts[0], args.toArray());
    }
}
