package net.vg.lootexplorer.util;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.vg.lootexplorer.Constants;

import java.util.*;

/**
 * What a loot table really gives: it is rolled many times through the game's own loot code, with
 * the context its family uses, so every function (counts, enchantments, potions, names, components,
 * modded functions and loot modifiers) is applied exactly as in play. Items the JSON names but the
 * rolls never gave are added at the end as rare.
 */
public final class LootSummary {
    public static final int SAMPLES = 1000;
    private static final Map<String, LootSummary> CACHE = new HashMap<>();
    private static final Map<String, List<ItemStack>> OVERRIDES = new HashMap<>();

    public final String table;
    public final LootFamily family;
    public final int rolls;
    public int emptyRolls;
    public final List<Entry> entries = new ArrayList<>();
    public final List<String> notes = new ArrayList<>();
    public boolean missing;
    public boolean failed;

    public static final class Entry {
        ItemStack example;
        public int seen;
        public int min = Integer.MAX_VALUE;
        public int max;
        public long total;
        final Map<String, int[]> enchantments = new TreeMap<>();
        int damageMin = 101, damageMax = -1;
        final Set<Integer> variants = new HashSet<>();
        public boolean rollsOnly = true;
        LootHandler.MapEntry map;

        public Item item() { return example.getItem(); }
        public double chance(int rolls) { return rolls == 0 ? 0 : (double) seen / rolls; }
    }

    private LootSummary(String table, LootFamily family, int rolls) {
        this.table = table;
        this.family = family;
        this.rolls = rolls;
    }

    public static void clearCache() {
        CACHE.clear();
    }

    /** Test fixture: a made-up table whose preview shows these items. */
    public static void putOverride(String table, List<ItemStack> items) {
        OVERRIDES.put(table, items);
        CACHE.remove(table);
    }

    public static LootSummary get(Player player, String table) {
        LootSummary cached = CACHE.get(table);
        if (cached != null) return cached;
        LootSummary summary = compute(player, table, SAMPLES);
        CACHE.put(table, summary);
        return summary;
    }

    public static LootSummary compute(Player player, String table, int samples) {
        Identifier id = ModIds.parse(table);
        LootFamily family = LootFamily.of(id);
        List<ItemStack> override = OVERRIDES.get(table);
        if (override != null) {
            LootSummary fake = new LootSummary(table, family, 1);
            for (ItemStack stack : override) {
                Entry entry = new Entry();
                entry.example = stack.copy();
                entry.seen = 1;
                entry.min = entry.max = stack.getCount();
                entry.total = stack.getCount();
                fake.entries.add(entry);
            }
            return fake;
        }

        LootHandler.StaticInfo info = LootHandler.staticInfo(table);
        boolean maps = !info.maps.isEmpty();
        LootSummary summary = new LootSummary(table, family, samples);
        LootTable lootTable = LootTables.get(player.level().getServer(), id);
        if (lootTable == null || lootTable == LootTable.EMPTY) {
            summary.missing = LootHandler.json(table) == null;
            if (summary.missing) summary.notes.add("No loot table with this name.");
        }

        Map<LootStacks.Key, Entry> byKey = new LinkedHashMap<>();
        if (lootTable != null) {
            LootParams params = LootContexts.params(player, id, family, maps, new LootContexts.Session());
            for (int i = 0; i < samples; i++) {
                List<ItemStack> drop;
                try {
                    drop = lootTable.getRandomItems(params);
                } catch (RuntimeException e) {
                    summary.failed = true;
                    summary.notes.add("Rolling failed: " + e);
                    Constants.LOGGER.warn("Loot Explorer could not roll {}", table, e);
                    break;
                }
                if (drop.isEmpty()) summary.emptyRolls++;
                Map<Entry, Integer> counts = new LinkedHashMap<>();
                for (ItemStack stack : drop) {
                    if (stack.isEmpty()) continue;
                    ItemStack shown = maps ? asMap(stack) : stack;
                    Entry entry = byKey.computeIfAbsent(LootStacks.key(shown), k -> {
                        Entry e = new Entry();
                        e.example = shown.copy();
                        return e;
                    });
                    counts.merge(entry, stack.getCount(), Integer::sum);
                    record(entry, stack);
                }
                counts.forEach((entry, count) -> {
                    entry.seen++;
                    entry.min = Math.min(entry.min, count);
                    entry.max = Math.max(entry.max, count);
                    entry.total += count;
                });
            }
        }
        summary.entries.addAll(byKey.values());
        summary.entries.sort(Comparator.comparingInt((Entry e) -> -e.seen));

        Set<Item> seenItems = new HashSet<>();
        summary.entries.forEach(e -> seenItems.add(e.item()));
        for (LootHandler.MapEntry map : info.maps) {
            if (seenItems.contains(map.item()) || seenItems.contains(Items.FILLED_MAP) && map.item() == Items.MAP) continue;
            Entry entry = new Entry();
            entry.example = new ItemStack(map.item() == Items.MAP ? Items.FILLED_MAP : map.item());
            entry.rollsOnly = false;
            entry.map = map;
            entry.min = entry.max = 1;
            entry.seen = map.chance() < 0 ? 0 : (int) Math.round(map.chance() * samples);
            summary.entries.add(entry);
            seenItems.add(map.item());
        }
        for (Item item : info.items) {
            if (seenItems.contains(item)) continue;
            Entry entry = new Entry();
            entry.example = new ItemStack(item);
            entry.rollsOnly = false;
            entry.min = entry.max = 0;
            summary.entries.add(entry);
        }
        for (Entry entry : summary.entries) {
            if (entry.map == null) {
                for (LootHandler.MapEntry map : info.maps) {
                    if (entry.item() == map.item() || entry.item() == Items.FILLED_MAP && map.item() == Items.MAP) entry.map = map;
                }
            }
        }
        summary.notes.addAll(info.notes);
        return summary;
    }

    private static void record(Entry entry, ItemStack stack) {
        entry.variants.add(LootStacks.fullHash(stack.copyWithCount(1)));
        LootStacks.enchantments(stack).forEach((name, level) -> {
            int[] range = entry.enchantments.computeIfAbsent(name, n -> new int[]{level, level});
            range[0] = Math.min(range[0], level);
            range[1] = Math.max(range[1], level);
        });
        if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
            int left = Math.round(100f * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage());
            entry.damageMin = Math.min(entry.damageMin, left);
            entry.damageMax = Math.max(entry.damageMax, left);
        }
    }

    /** Before 26.3 an exploration map with no position stays a renamed empty map; show it as the filled map it becomes. */
    private static ItemStack asMap(ItemStack stack) {
        if (!stack.is(Items.MAP)) return stack;
        String plain = new ItemStack(Items.MAP).getHoverName().getString();
        if (stack.getHoverName().getString().equals(plain)) return stack;
        ItemStack filled = new ItemStack(Items.FILLED_MAP, stack.getCount());
        ItemPreviewData.name(filled, stack.getHoverName());
        return filled;
    }

    // ---------------------------------------------------------------- display

    public String per() {
        return switch (family) {
            case CONTAINER, POT, DISPENSER -> "per container";
            case VAULT -> "per vault opening";
            case BRUSHABLE -> "per brushed block";
            case ENTITY, CHARGED_CREEPER -> "per kill";
            case FISHING -> "per catch";
            case BARTER -> "per trade";
            case SHEARING -> "per shearing";
            case SPAWNER -> "per reward";
            default -> "per roll";
        };
    }

    /** The preview stacks: one per kind of item, with the stats in its tooltip. */
    public List<ItemStack> displayStacks() {
        List<ItemStack> out = new ArrayList<>();
        for (Entry entry : entries) out.add(display(entry));
        return out;
    }

    /** Count labels drawn over the preview stacks. */
    public List<String> labels() {
        List<String> out = new ArrayList<>();
        for (Entry entry : entries) {
            if (!entry.rollsOnly && entry.map == null) out.add("?");
            else if (entry.max <= 1) out.add("");
            else out.add(String.valueOf(entry.max)); // most seen in one roll; the full range is in the tooltip
        }
        return out;
    }

    private ItemStack display(Entry entry) {
        ItemStack stack = LootStacks.stable(entry.example);
        List<Component> lore = new ArrayList<>();
        if (entry.rollsOnly) {
            double chance = entry.chance(rolls) * 100;
            String percent = chance >= 99.95 ? "100%" : chance >= 10 ? String.format("%.0f%%", chance)
                    : chance >= 0.95 ? String.format("%.1f%%", chance) : String.format("%.2f%%", chance);
            lore.add(Component.literal("Chance: " + percent + " " + per()).withStyle(ChatFormatting.GOLD));
            if (entry.max > 1) {
                String amount = entry.min == entry.max ? String.valueOf(entry.max) : entry.min + "-" + entry.max;
                double avg = entry.seen == 0 ? 0 : (double) entry.total / entry.seen;
                lore.add(Component.literal("Amount: " + amount + String.format(" (avg %.1f)", avg)).withStyle(ChatFormatting.GRAY));
            }
        } else if (entry.map != null) {
            lore.add(Component.literal(entry.seen > 0
                    ? String.format("Chance: %.0f%% %s (from the table)", entry.chance(rolls) * 100, per())
                    : "Chance: depends on the table's conditions").withStyle(ChatFormatting.GOLD));
        } else {
            lore.add(Component.literal("Named in the table, not given in " + rolls + " rolls").withStyle(ChatFormatting.GOLD));
            lore.add(Component.literal("(very rare, or needs a condition this preview can't meet)").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (entry.map != null) {
            lore.add(Component.literal("Exploration map to the nearest " + entry.map.destination().replace('_', ' ')).withStyle(ChatFormatting.GRAY));
            lore.add(Component.literal("Made when a real chest opens; the preview skips the search").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (!entry.enchantments.isEmpty()) {
            ItemPreviewData.glint(stack);
            lore.add(Component.literal(entry.enchantments.size() == 1 ? "Enchantment:" : "Enchantments seen:").withStyle(ChatFormatting.GRAY));
            int shown = 0;
            for (Map.Entry<String, int[]> e : entry.enchantments.entrySet()) {
                if (shown++ == 8) {
                    lore.add(Component.literal("  +" + (entry.enchantments.size() - 8) + " more").withStyle(ChatFormatting.DARK_GRAY));
                    break;
                }
                int[] range = e.getValue();
                String levels = range[0] == range[1] ? LootStacks.roman(range[0]) : LootStacks.roman(range[0]) + "-" + LootStacks.roman(range[1]);
                lore.add(Component.literal("  " + e.getKey() + " " + levels).withStyle(ChatFormatting.BLUE));
            }
        }
        if (entry.damageMax >= 0 && entry.damageMin < 100) {
            lore.add(Component.literal("Durability: " + (entry.damageMin == entry.damageMax ? entry.damageMin + "%" : entry.damageMin + "-" + entry.damageMax + "%")).withStyle(ChatFormatting.GRAY));
        }
        if (entry.enchantments.isEmpty() && entry.damageMax < 0 && entry.variants.size() > 1) {
            lore.add(Component.literal("Details vary between rolls (" + entry.variants.size() + " kinds seen)").withStyle(ChatFormatting.GRAY));
        }
        LootStacks.addLore(stack, lore);
        return stack;
    }

    // ---------------------------------------------------------------- one real roll

    /**
     * One roll as the game would give it: containers are filled through {@code LootTable.fill}, so
     * items sit in the slots a real chest would put them in; other families give a plain list.
     */
    public static List<ItemStack> rollOnce(Player player, String table) {
        Identifier id = ModIds.parse(table);
        LootFamily family = LootFamily.of(id);
        List<ItemStack> override = OVERRIDES.get(table);
        if (override != null) return new ArrayList<>(override);
        LootTable lootTable = LootTables.get(player.level().getServer(), id);
        if (lootTable == null) return List.of();
        boolean maps = !LootHandler.staticInfo(table).maps.isEmpty();
        LootParams params = LootContexts.params(player, id, family, maps, new LootContexts.Session());
        List<ItemStack> out = new ArrayList<>();
        if (family.containerSize > 1) {
            SimpleContainer container = new SimpleContainer(family.containerSize);
            lootTable.fill(container, params, player.getRandom().nextLong() | 1L);
            for (int i = 0; i < container.getContainerSize(); i++) out.add(container.getItem(i));
        } else {
            for (ItemStack stack : lootTable.getRandomItems(params)) out.add(maps ? asMap(stack) : stack);
            if (family.containerSize == 1 && out.size() > 1) out = new ArrayList<>(out.subList(0, 1));
        }
        return out;
    }

    public static String itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
}
