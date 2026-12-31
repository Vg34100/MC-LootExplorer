package net.vg.lootexplorer.util;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * "Where does this come from?": every shown loot table that gives an item, most likely first, with
 * the chance from the same rolled summaries the possible-loot view uses.
 */
public final class LootSources {
    private LootSources() {}

    public record Source(String table, LootFamily family, double chance, boolean rolled) {}

    public static List<Source> find(Player player, Item item) {
        List<Source> out = new ArrayList<>();
        for (String table : LootHandler.tables) {
            if (!LootHandler.staticInfo(table).items.contains(item)) continue;
            LootSummary summary = LootSummary.get(player, table);
            double best = 0;
            boolean rolled = false;
            for (LootSummary.Entry entry : summary.entries) {
                if (entry.item() != item) continue;
                if (entry.rollsOnly) rolled = true;
                best = Math.max(best, entry.chance(summary.rolls));
            }
            out.add(new Source(table, summary.family, best, rolled));
        }
        out.sort(Comparator.comparingDouble((Source s) -> -s.chance()).thenComparing(Source::table));
        return out;
    }

    /** One slot per source: the table's own preview item, with the chance in its tooltip. */
    public static List<ItemStack> stacks(Player player, Item item) {
        List<ItemStack> stacks = new ArrayList<>();
        for (Source source : find(player, item)) {
            ItemStack icon = new ItemStack(icon(source));
            ItemPreviewData.mark(icon);
            List<Component> lore = new ArrayList<>();
            lore.add(Component.literal(source.table()).setStyle(Style.EMPTY.withItalic(false)
                    .withColor(source.table().startsWith("minecraft:") ? ChatFormatting.GRAY : ChatFormatting.GREEN)));
            lore.add(Component.translatable(source.family().key()).setStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.DARK_GRAY)));
            Component chance = source.rolled()
                    ? Component.translatable("lootexplorer.lore.chance", LootSummary.percent(source.chance() * 100),
                            Component.translatable(perKey(source.family())))
                    : Component.translatable("lootexplorer.lore.rare");
            lore.add(chance.copy().setStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.GOLD)));
            lore.add(Component.translatable("lootexplorer.lore.click_to_open").setStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.DARK_GRAY)));
            ItemPreviewData.lore(icon, lore);
            ItemPreviewData.name(icon, LootNames.title(source.table()));
            stacks.add(icon);
        }
        return stacks;
    }

    private static String perKey(LootFamily family) {
        return "lootexplorer.per." + switch (family) {
            case CONTAINER, POT, DISPENSER -> "container";
            case VAULT -> "vault";
            case BRUSHABLE -> "brushed";
            case ENTITY, CHARGED_CREEPER -> "kill";
            case FISHING -> "catch";
            case BARTER -> "trade";
            case SHEARING -> "shearing";
            case SPAWNER -> "reward";
            default -> "roll";
        };
    }

    /** The table's stand-in item with its id and family in the tooltip (recipe viewer categories). */
    public static ItemStack iconStack(String table) {
        LootFamily family = LootFamily.of(ModIds.parse(table));
        ItemStack icon = new ItemStack(icon(new Source(table, family, 0, false)));
        ItemPreviewData.mark(icon);
        ItemPreviewData.lore(icon, List.of(
                Component.literal(table).setStyle(Style.EMPTY.withItalic(false)
                        .withColor(table.startsWith("minecraft:") ? ChatFormatting.GRAY : ChatFormatting.GREEN)),
                Component.translatable(family.key()).setStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.DARK_GRAY))));
        ItemPreviewData.name(icon, LootNames.title(table));
        return icon;
    }

    private static Item icon(Source source) {
        return switch (source.family()) {
            case CONTAINER -> Items.CHEST;
            case DISPENSER -> Items.DISPENSER;
            case BRUSHABLE -> source.table().contains("desert") ? Items.SUSPICIOUS_SAND : Items.SUSPICIOUS_GRAVEL;
            //? if >=1.21 {
            case POT -> Items.DECORATED_POT;
            case VAULT -> LootContexts.item("vault").orElse(Items.CHEST);
            //? }
            default -> LootHandler.icon(source.table(), source.family());
        };
    }

    public static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ModIds.parse(id)).filter(i -> i != Items.AIR).orElse(null);
    }
}
