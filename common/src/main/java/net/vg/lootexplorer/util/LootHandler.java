package net.vg.lootexplorer.util;

import com.google.gson.*;
import dev.architectury.event.events.common.LifecycleEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.vg.lootexplorer.Constants;
import net.vg.lootexplorer.config.LootExplorerConfig;

import java.awt.*;
import java.io.InputStreamReader;
import java.util.List;
import java.util.*;

/**
 * Reads every loot table's JSON once per server start. The JSON gives the list of items a table
 * can name (tags expanded, nested tables followed) and which preview items to make; what a table
 * really gives, with counts and functions applied, comes from {@link LootSummary}, which rolls it.
 */
public class LootHandler {
    //? if >=1.21 {
    private static final String LOOT_DIRECTORY = "loot_table";
    //? } else {
    /*private static final String LOOT_DIRECTORY = "loot_tables";
    *///? }
    public record BrushableEntry(Item item, BlockEntityType<?> blockEntityType) {}

    /** An exploration map entry: rolled only when a real chest opens, since it searches for a structure. */
    public record MapEntry(Item item, String destination, double chance) {}

    /** What the JSON of one table says, nested tables included. */
    public static final class StaticInfo {
        public final Set<Item> items = new LinkedHashSet<>();
        public final Set<String> notes = new LinkedHashSet<>();
        public final Set<String> functions = new TreeSet<>();
        public final List<MapEntry> maps = new ArrayList<>();
    }

    /** Shown tables (namespace:path), in a stable order. */
    public static List<String> tables = new ArrayList<>();
    public static List<ItemStack> containerList = new ArrayList<>();
    public static List<ItemStack> brushableList = new ArrayList<>();
    public static List<ItemStack> otherList = new ArrayList<>();
    public static final List<Item> additionalContainerItems = new ArrayList<>();
    public static final List<BrushableEntry> additionalBrushableItems = new ArrayList<>();

    /** Table name to the items its JSON names (one stack per item). */
    public static Map<String, List<ItemStack>> lootTableItemMap = new HashMap<>();
    private static final Map<String, JsonObject> jsonByTable = new HashMap<>();
    private static final Map<String, StaticInfo> staticInfo = new HashMap<>();
    private static MinecraftServer server;

    public static void register() {
        Constants.LOGGER.debug("Registering LootHandler");
        LifecycleEvent.SERVER_STARTED.register(minecraftServer -> {
            server = minecraftServer;
            LootExplorerConfig.load();
            ModCompat.register();
            load(server.getResourceManager());
        });
    }

    public static MinecraftServer server() {
        return server;
    }

    public static void registerContainer(Item item) {
        if (!additionalContainerItems.contains(item)) additionalContainerItems.add(item);
    }

    public static void registerBrushable(Item item, BlockEntityType<?> blockEntityType) {
        BrushableEntry entry = new BrushableEntry(item, blockEntityType);
        if (!additionalBrushableItems.contains(entry)) additionalBrushableItems.add(entry);
    }

    public static boolean isGeneratedPreview(ItemStack stack) {
        return ItemPreviewData.isPreview(stack);
    }

    public static JsonObject json(String table) {
        return jsonByTable.get(table);
    }

    public static Set<String> jsonTables() {
        return Collections.unmodifiableSet(jsonByTable.keySet());
    }

    public static void load(ResourceManager resourceManager) {
        tables.clear();
        lootTableItemMap.clear();
        jsonByTable.clear();
        staticInfo.clear();
        LootSummary.clearCache();

        Map<Identifier, Resource> resources = resourceManager.listResources(LOOT_DIRECTORY, id -> id.getPath().endsWith(".json"));
        resources.forEach((id, resource) -> {
            String path = id.getPath().substring(LOOT_DIRECTORY.length() + 1, id.getPath().length() - ".json".length());
            try (InputStreamReader reader = new InputStreamReader(resource.open())) {
                jsonByTable.put(id.getNamespace() + ":" + path, JsonParser.parseReader(reader).getAsJsonObject());
            } catch (Exception e) {
                Constants.LOGGER.error("Could not read loot table {}", id, e);
            }
        });

        List<String> names = new ArrayList<>(jsonByTable.keySet());
        Collections.sort(names);
        for (String table : names) {
            LootFamily family = LootFamily.of(ModIds.parse(table));
            if (!family.shown) continue;
            tables.add(table);
            lootTableItemMap.put(table, staticStacks(table));
        }
        Constants.LOGGER.info("Loot Explorer read {} loot tables, {} shown", jsonByTable.size(), tables.size());
    }

    // ---------------------------------------------------------------- static JSON reading

    public static StaticInfo staticInfo(String table) {
        StaticInfo cached = staticInfo.get(table);
        if (cached != null) return cached;
        StaticInfo info = new StaticInfo();
        staticInfo.put(table, info); // guards against tables that nest themselves
        JsonObject json = jsonByTable.get(table);
        if (json == null) {
            info.notes.add("no JSON file (made in code or by a mod)");
            return info;
        }
        walkTable(json, info, table);
        return info;
    }

    private static void walkTable(JsonObject json, StaticInfo info, String table) {
        JsonArray pools = json.getAsJsonArray("pools");
        if (pools == null) return;
        for (JsonElement poolElement : pools) {
            if (!poolElement.isJsonObject()) continue;
            JsonObject pool = poolElement.getAsJsonObject();
            JsonArray entries = pool.getAsJsonArray("entries");
            if (entries == null) continue;
            for (JsonElement entry : entries) {
                if (entry.isJsonObject()) walkEntry(entry.getAsJsonObject(), pool, info, table);
            }
        }
    }

    private static void walkEntry(JsonObject entry, JsonObject pool, StaticInfo info, String table) {
        String type = string(entry, "type", "");
        collectFunctions(entry.get("functions"), info);
        collectFunctions(entry.get("modifier"), info);
        switch (type) {
            case "minecraft:item", "item" -> {
                Item item = item(string(entry, "name", ""));
                if (item == null) {
                    info.notes.add("unknown item " + string(entry, "name", "?"));
                    return;
                }
                // enchanting a plain book turns it into an enchanted book
                if (item == Items.BOOK && functionObjects(entry).stream().anyMatch(f -> string(f, f.has("function") ? "function" : "type", "").contains("enchant")))
                    item = Items.ENCHANTED_BOOK;
                info.items.add(item);
                String destination = explorationDestination(entry);
                if (destination != null) info.maps.add(new MapEntry(item, destination, simpleChance(entry, pool)));
            }
            case "minecraft:tag", "tag" -> {
                String name = string(entry, "name", "");
                if (name.startsWith("#")) name = name.substring(1);
                TagKey<Item> tag = TagKey.create(Registries.ITEM, ModIds.parse(name));
                for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) info.items.add(holder.value());
            }
            case "minecraft:loot_table", "loot_table" -> {
                JsonElement value = entry.has("value") ? entry.get("value") : entry.get("name");
                if (value == null) return;
                if (value.isJsonObject()) {
                    walkTable(value.getAsJsonObject(), info, table);
                } else {
                    String nested = value.getAsString();
                    if (!nested.contains(":")) nested = "minecraft:" + nested;
                    StaticInfo inner = staticInfo(nested);
                    info.items.addAll(inner.items);
                    info.functions.addAll(inner.functions);
                    info.maps.addAll(inner.maps);
                    for (String note : inner.notes) info.notes.add(nested + ": " + note);
                    if (!jsonByTable.containsKey(nested)) info.notes.add("nested table " + nested + " has no JSON file");
                }
            }
            case "minecraft:group", "minecraft:sequence", "minecraft:alternatives", "group", "sequence", "alternatives" -> {
                JsonArray children = entry.getAsJsonArray("children");
                if (children == null) return;
                for (JsonElement child : children) {
                    if (child.isJsonObject()) walkEntry(child.getAsJsonObject(), pool, info, table);
                }
            }
            case "minecraft:dynamic", "dynamic" -> info.notes.add("dynamic entry: drops the block's own contents");
            case "minecraft:empty", "empty" -> { }
            default -> info.notes.add("entry type " + type + " is not read from JSON (rolls still show it)");
        }
    }

    private static void collectFunctions(JsonElement functions, StaticInfo info) {
        if (functions == null) return;
        if (functions.isJsonArray()) {
            for (JsonElement f : functions.getAsJsonArray()) collectFunctions(f, info);
        } else if (functions.isJsonObject()) {
            JsonObject f = functions.getAsJsonObject();
            String type = f.has("function") ? string(f, "function", "") : string(f, "type", "");
            if (!type.isEmpty()) info.functions.add(type.startsWith("minecraft:") ? type.substring(10) : type);
            if (f.has("modifier")) collectFunctions(f.get("modifier"), info);
            if (f.has("functions")) collectFunctions(f.get("functions"), info);
        }
    }

    private static String explorationDestination(JsonObject entry) {
        for (JsonObject f : functionObjects(entry)) {
            String type = f.has("function") ? string(f, "function", "") : string(f, "type", "");
            if (type.endsWith("exploration_map")) return destinationName(string(f, "destination", "on_treasure_maps"));
        }
        return null;
    }

    /** A map's destination is a structure tag like #minecraft:on_treasure_maps; name the structure it finds. */
    static String destinationName(String destination) {
        String d = destination.replace("#", "");
        d = d.substring(d.indexOf(':') + 1);
        switch (d) {
            case "on_treasure_maps": return "buried_treasure";
            case "on_ocean_explorer_maps": return "ocean_monument";
            case "on_woodland_explorer_maps": return "woodland_mansion";
            case "on_jungle_explorer_maps": return "jungle_temple";
            case "on_swamp_explorer_maps": return "swamp_hut";
            case "on_trial_chambers_maps": return "trial_chambers";
            default:
                if (d.startsWith("on_") && d.endsWith("_maps")) d = d.substring(3, d.length() - 5).replace("_explorer", "");
                return d;
        }
    }

    private static List<JsonObject> functionObjects(JsonObject entry) {
        List<JsonObject> out = new ArrayList<>();
        for (String key : List.of("functions", "modifier")) {
            JsonElement e = entry.get(key);
            if (e == null) continue;
            if (e.isJsonObject()) out.add(e.getAsJsonObject());
            else if (e.isJsonArray()) e.getAsJsonArray().forEach(x -> { if (x.isJsonObject()) out.add(x.getAsJsonObject()); });
        }
        return out;
    }

    /** Chance per roll of the table for an entry in a plain pool (fixed rolls, no conditions); -1 otherwise. */
    private static double simpleChance(JsonObject entry, JsonObject pool) {
        if (pool.has("conditions") || pool.has("condition") || entry.has("conditions") || entry.has("condition")) return -1;
        JsonElement rolls = pool.get("rolls");
        if (rolls == null || !rolls.isJsonPrimitive()) return -1;
        double total = 0;
        for (JsonElement e : pool.getAsJsonArray("entries")) {
            if (!e.isJsonObject()) return -1;
            JsonObject other = e.getAsJsonObject();
            if (other.has("conditions") || other.has("condition")) return -1;
            total += other.has("weight") ? other.get("weight").getAsDouble() : 1;
        }
        if (total <= 0) return -1;
        double weight = entry.has("weight") ? entry.get("weight").getAsDouble() : 1;
        return 1 - Math.pow(1 - weight / total, rolls.getAsDouble());
    }

    /** One stack per item the JSON names, with plain notes; the fallback list when nothing can be rolled. */
    private static List<ItemStack> staticStacks(String table) {
        StaticInfo info = staticInfo(table);
        List<ItemStack> stacks = new ArrayList<>();
        boolean enchants = info.functions.contains("enchant_randomly") || info.functions.contains("enchant_with_levels")
                || info.functions.contains("set_enchantments");
        for (Item item : info.items) {
            ItemStack stack = new ItemStack(item);
            if (enchants && (item == Items.BOOK || item == Items.ENCHANTED_BOOK || stack.isDamageableItem())) {
                ItemPreviewData.glint(stack);
                ItemPreviewData.lore(stack, List.of(Component.literal("Can be enchanted").withStyle(ChatFormatting.GRAY)));
            }
            stacks.add(stack);
        }
        return stacks;
    }

    private static Item item(String name) {
        if (name.isEmpty()) return null;
        Identifier id = ModIds.parse(name.contains(":") ? name : "minecraft:" + name);
        return BuiltInRegistries.ITEM.getOptional(id).filter(i -> i != Items.AIR).orElse(null);
    }

    private static String string(JsonObject object, String key, String fallback) {
        JsonElement e = object.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : fallback;
    }

    // ---------------------------------------------------------------- preview items

    public static void buildChests() {
        containerList.clear();
        brushableList.clear();
        otherList.clear();
        int counter = 1;
        for (final String table : tables) {
            LootFamily family = LootFamily.of(ModIds.parse(table));
            switch (family) {
                case CONTAINER -> {
                    for (Item chest : List.of(Items.CHEST, Items.BARREL, Items.TRAPPED_CHEST)) createChestItem(table, new ItemStack(chest), counter, containerList);
                    for (Item container : additionalContainerItems) createChestItem(table, new ItemStack(container), counter, containerList);
                }
                case DISPENSER -> {
                    for (Item dispenser : List.of(Items.DISPENSER, Items.DROPPER)) createChestItem(table, new ItemStack(dispenser), counter, containerList);
                }
                case POT -> {
                    //? if >=1.21 {
                    createChestItem(table, new ItemStack(Items.DECORATED_POT), counter, containerList);
                    //? }
                }
                case VAULT -> {
                    Item vault = LootContexts.item("vault").orElse(null);
                    if (vault != null) createPlainItem(table, new ItemStack(vault), counter, containerList, family);
                }
                case BRUSHABLE -> {
                    for (Item archaeology : List.of(Items.SUSPICIOUS_GRAVEL, Items.SUSPICIOUS_SAND)) {
                        //? if >=26.2 {
                        /*createArchaeologyItem(table, archaeology, net.minecraft.world.level.block.entity.BlockEntityTypes.BRUSHABLE_BLOCK, counter);
                        *///? } else {
                        createArchaeologyItem(table, archaeology, BlockEntityType.BRUSHABLE_BLOCK, counter);
                        //? }
                    }
                    for (BrushableEntry archaeology : additionalBrushableItems) {
                        createArchaeologyItem(table, archaeology.item(), archaeology.blockEntityType(), counter);
                    }
                }
                default -> createPlainItem(table, new ItemStack(icon(table, family)), counter, otherList, family);
            }
            counter++;
        }
    }

    /** The item that stands for a non-container table: the mob's spawn egg, a fishing rod, shears... */
    static Item icon(String table, LootFamily family) {
        Identifier id = ModIds.parse(table);
        Optional<EntityType<?>> mob = LootContexts.mobType(id);
        if (family == LootFamily.CHARGED_CREEPER) {
            String name = id.getPath().substring(id.getPath().lastIndexOf('/') + 1);
            Optional<Item> head = LootContexts.item(name + "_skull").or(() -> LootContexts.item(name + "_head"));
            if (head.isPresent()) return head.get();
            return Items.CREEPER_HEAD;
        }
        if (mob.isPresent() && family != LootFamily.FISHING && family != LootFamily.EQUIPMENT) {
            Identifier mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.get());
            Optional<Item> egg = BuiltInRegistries.ITEM.getOptional(ModIds.id(mobId.getNamespace(), mobId.getPath() + "_spawn_egg")).filter(i -> i != Items.AIR);
            if (egg.isPresent()) return egg.get();
        }
        String last = id.getPath().substring(id.getPath().lastIndexOf('/') + 1);
        return switch (family) {
            case FISHING -> last.equals("fish") ? Items.COD : last.equals("junk") ? Items.LEATHER_BOOTS : last.equals("treasure") ? Items.NAME_TAG : Items.FISHING_ROD;
            case BARTER -> Items.GOLD_INGOT;
            case SHEARING -> Items.SHEARS;
            case EQUIPMENT -> last.contains("ranged") ? Items.BOW : last.contains("melee") ? Items.IRON_SWORD : Items.IRON_CHESTPLATE;
            case SPAWNER -> LootContexts.item("trial_spawner").orElse(Items.SPAWNER);
            case INTERACT -> LootContexts.item(last).or(() -> LootContexts.item(id.getPath().startsWith("brush/") ? "brush" : "shears")).orElse(Items.STICK);
            case GIFT -> Items.EMERALD;
            default -> Items.BONE;
        };
    }

    private static void createChestItem(String table, ItemStack chestItem, int counter, List<ItemStack> into) {
        try {
            ItemPreviewData.containerLoot(chestItem, ModIds.parse(table));
            finishItem(table, chestItem, counter, into, null);
        } catch (Exception e) {
            Constants.LOGGER.error("Error building chest for loot table {}", table, e);
        }
    }

    private static void createPlainItem(String table, ItemStack stack, int counter, List<ItemStack> into, LootFamily family) {
        try {
            finishItem(table, stack, counter, into, family);
        } catch (Exception e) {
            Constants.LOGGER.error("Error building preview item for loot table {}", table, e);
        }
    }

    private static void finishItem(String table, ItemStack stack, int counter, List<ItemStack> into, LootFamily family) {
        ItemPreviewData.mark(stack);
        Component loreText = table.startsWith("minecraft:") ? Component.literal(table)
                : Component.literal(table).setStyle(Style.EMPTY.withColor(0x55FF55));
        List<Component> lore = new ArrayList<>();
        lore.add(loreText);
        if (family != null) lore.add(Component.literal(family.label).withStyle(ChatFormatting.DARK_GRAY));
        ItemPreviewData.lore(stack, lore);
        String typeName = family == null ? stack.getHoverName().getString() : family.label;
        ItemPreviewData.name(stack, Component.literal(typeName + " (#" + String.format("%04d", counter) + ")"));
        into.add(stack);
    }

    private static void createArchaeologyItem(String table, Item itemType, BlockEntityType<?> blockEntityType, int counter) {
        try {
            ItemStack archaeologyItem = new ItemStack(itemType);
            ItemPreviewData.brushableLoot(archaeologyItem, blockEntityType, ModIds.parse(table));
            ItemPreviewData.mark(archaeologyItem);
            Component loreText;
            if (table.contains("archaeology") && table.startsWith("minecraft:")) {
                loreText = Component.literal(table).setStyle(Style.EMPTY.withColor(Color.CYAN.getRGB()));
            } else if (table.startsWith("minecraft:")) {
                loreText = Component.literal(table);
            } else {
                loreText = Component.literal(table).setStyle(Style.EMPTY.withColor(0x55FF55));
            }
            ItemPreviewData.lore(archaeologyItem, List.of(loreText));
            ItemPreviewData.name(archaeologyItem, Component.literal(archaeologyItem.getHoverName().getString() + " (#" + String.format("%04d", counter) + ")"));
            brushableList.add(archaeologyItem);
        } catch (Exception e) {
            Constants.LOGGER.error("Error building archaeology item for loot table {}", table, e);
        }
    }
}
