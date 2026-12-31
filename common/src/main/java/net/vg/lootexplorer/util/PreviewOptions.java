package net.vg.lootexplorer.util;

import net.minecraft.network.chat.Component;

/**
 * The preview's context settings (Looting, Luck of the Sea, Luck, how the mob died), packed into the
 * high bits of the request/response mode so the packet layout stays the same on every version.
 * The low 4 bits are the view: {@code SUMMARY}, {@code ROLL}, {@code SOURCES} or {@code PLACED}.
 */
public final class PreviewOptions {
    private PreviewOptions() {}

    public static final int VIEW_MASK = 0xF;
    private static final int LOOTING = 4, SEA_LUCK = 6, LUCK = 8, NO_PLAYER = 10, ON_FIRE = 11, CHARGED = 12, FROG = 13;
    public static final int OPTION_MASK = ~VIEW_MASK & 0x7FFF;

    public static int view(int mode) { return mode & VIEW_MASK; }
    public static int options(int mode) { return mode & OPTION_MASK; }
    public static int with(int view, int options) { return (view & VIEW_MASK) | (options & OPTION_MASK); }

    public static int looting(int o) { return (o >> LOOTING) & 3; }
    public static int seaLuck(int o) { return (o >> SEA_LUCK) & 3; }
    public static int luck(int o) { return (o >> LUCK) & 3; }
    public static boolean playerKill(int o) { return (o & (1 << NO_PLAYER)) == 0; }
    public static boolean onFire(int o) { return (o & (1 << ON_FIRE)) != 0; }
    public static boolean charged(int o) { return (o & (1 << CHARGED)) != 0; }
    /** 0 none, 1 temperate, 2 warm, 3 cold. */
    public static int frog(int o) { return (o >> FROG) & 3; }

    /** The settings row a family offers, in the order the buttons are laid out. */
    public enum Setting {
        LOOTING_LEVEL(PreviewOptions.LOOTING, 2), PLAYER_KILL(NO_PLAYER, 1), BURNING(ON_FIRE, 1),
        CHARGED_CREEPER(CHARGED, 1), FROG_KILL(FROG, 2), SEA_LUCK_LEVEL(SEA_LUCK, 2), LUCK_LEVEL(LUCK, 2);

        private final int shift, bits;

        Setting(int shift, int bits) {
            this.shift = shift;
            this.bits = bits;
        }

        public int get(int options) { return (options >> shift) & ((1 << bits) - 1); }

        public int next(int options) {
            int max = (1 << bits) - 1;
            int value = (get(options) + 1) & max;
            return (options & ~(max << shift)) | (value << shift);
        }

        public Component label(int options) {
            int v = get(options);
            Component value = switch (this) {
                case PLAYER_KILL -> onOff(v == 0); // the bit means "not by a player"
                case BURNING, CHARGED_CREEPER -> onOff(v != 0);
                case FROG_KILL -> v == 0 ? Component.translatable("options.off")
                        : Component.translatable("lootexplorer.option.frog." + (v == 1 ? "temperate" : v == 2 ? "warm" : "cold"));
                default -> v == 0 ? Component.translatable("options.off") : Component.translatable("enchantment.level." + v);
            };
            Component name = switch (this) {
                case LOOTING_LEVEL -> Component.translatable("enchantment.minecraft.looting");
                case SEA_LUCK_LEVEL -> Component.translatable("enchantment.minecraft.luck_of_the_sea");
                case LUCK_LEVEL -> Component.translatable("effect.minecraft.luck");
                case PLAYER_KILL -> Component.translatable("lootexplorer.option.player_kill");
                case BURNING -> Component.translatable("lootexplorer.option.on_fire");
                case CHARGED_CREEPER -> Component.translatable("lootexplorer.option.charged_creeper");
                case FROG_KILL -> Component.translatable("lootexplorer.option.frog");
            };
            return Component.translatable("options.generic_value", name, value);
        }

        private static Component onOff(boolean on) {
            return Component.translatable(on ? "options.on" : "options.off");
        }
    }

    /** Which settings change anything for a table of this family. */
    public static java.util.List<Setting> settingsFor(String table, LootFamily family) {
        return switch (family) {
            case ENTITY -> {
                java.util.List<Setting> list = new java.util.ArrayList<>(java.util.List.of(Setting.LOOTING_LEVEL, Setting.PLAYER_KILL, Setting.BURNING));
                if (MobDeaths.headFor(table) != null) list.add(Setting.CHARGED_CREEPER);
                if (table.endsWith("entities/magma_cube")) list.add(Setting.FROG_KILL);
                yield list;
            }
            case FISHING -> java.util.List.of(Setting.SEA_LUCK_LEVEL, Setting.LUCK_LEVEL);
            default -> java.util.List.of();
        };
    }
}
