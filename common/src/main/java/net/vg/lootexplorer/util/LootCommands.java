package net.vg.lootexplorer.util;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.architectury.event.events.common.CommandRegistrationEvent;
import dev.architectury.platform.Platform;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.vg.lootexplorer.Constants;
import net.vg.lootexplorer.networking.LootPreviewResponsePayload;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/**
 * /lootexplorer coverage [namespace] : every loot table the server knows, whether Loot Explorer can
 * show it, and what a preview of it would miss. /lootexplorer preview|roll TABLE opens any table.
 */
public final class LootCommands {
    private static final int COVERAGE_SAMPLES = 200;

    private LootCommands() {}

    public static void register() {
        CommandRegistrationEvent.EVENT.register((dispatcher, registry, selection) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("lootexplorer")
                //? if >=26.1 {
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                //? } else {
                /*.requires(source -> source.hasPermission(2))
                *///? }
                .then(Commands.literal("coverage")
                        .executes(ctx -> coverage(ctx, null))
                        .then(Commands.argument("namespace", StringArgumentType.word())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(namespaces(ctx.getSource().getServer()), b))
                                .executes(ctx -> coverage(ctx, StringArgumentType.getString(ctx, "namespace")))))
                .then(Commands.literal("preview")
                        .then(Commands.argument("table", StringArgumentType.greedyString())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(allTables(ctx.getSource().getServer()), b))
                                .executes(ctx -> open(ctx, LootPreviewResponsePayload.SUMMARY))))
                .then(Commands.literal("roll")
                        .then(Commands.argument("table", StringArgumentType.greedyString())
                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(allTables(ctx.getSource().getServer()), b))
                                .executes(ctx -> open(ctx, LootPreviewResponsePayload.ROLL)))));
    }

    private static int open(CommandContext<CommandSourceStack> ctx, int mode) {
        ServerPlayer player = ctx.getSource().getPlayer();
        String table = StringArgumentType.getString(ctx, "table").trim();
        if (!table.contains(":")) table = "minecraft:" + table;
        if (player == null || Identifier.tryParse(table) == null) {
            ctx.getSource().sendFailure(Component.literal("Run this as a player with a loot table name, e.g. minecraft:chests/simple_dungeon"));
            return 0;
        }
        NetworkHandler.sendPreview(player, table, mode);
        return 1;
    }

    /** Every loot table id in the server's registry (data packs, mods and code-made tables included). */
    public static List<String> allTables(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        //? if >=26.1 {
        server.reloadableRegistries().lookup().lookupOrThrow(net.minecraft.core.registries.Registries.LOOT_TABLE)
                .listElementIds().forEach(key -> out.add(key.identifier().toString()));
        //? } else if >=1.21 {
        /*server.reloadableRegistries().getKeys(net.minecraft.core.registries.Registries.LOOT_TABLE).forEach(id -> out.add(id.toString()));
        *///? } else {
        /*server.getLootData().getKeys(net.minecraft.world.level.storage.loot.LootDataType.TABLE).forEach(id -> out.add(id.toString()));
        *///? }
        Collections.sort(out);
        return out;
    }

    private static Set<String> namespaces(MinecraftServer server) {
        return allTables(server).stream().map(t -> t.substring(0, t.indexOf(':'))).collect(Collectors.toCollection(TreeSet::new));
    }

    private static int coverage(CommandContext<CommandSourceStack> ctx, String namespace) {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayer();
        List<String> tables = allTables(source.getServer());
        if (namespace != null) tables.removeIf(t -> !t.startsWith(namespace + ":"));
        Set<String> registered = new HashSet<>(tables);

        Map<LootFamily, Integer> perFamily = new EnumMap<>(LootFamily.class);
        List<String> problems = new ArrayList<>();
        List<String> report = new ArrayList<>();
        int shown = 0, blocks = 0, hidden = 0, clean = 0;
        for (String table : tables) {
            LootFamily family = LootFamily.of(ModIds.parse(table));
            perFamily.merge(family, 1, Integer::sum);
            List<String> issues = new ArrayList<>();
            if (family == LootFamily.BLOCK) {
                blocks++;
                report.add(table + " | block drops | not in the tabs (use /lootexplorer preview)");
                continue;
            }
            if (!family.shown) {
                hidden++;
                String folder = table.substring(table.indexOf(':') + 1);
                folder = folder.contains("/") ? folder.substring(0, folder.indexOf('/') + 1) : folder;
                issues.add("not shown: unknown folder '" + folder + "', add it to the container or brushable paths in the config");
            } else {
                shown++;
            }
            LootHandler.StaticInfo info = LootHandler.staticInfo(table);
            if (player != null) {
                LootSummary summary = LootSummary.compute(player, table, COVERAGE_SAMPLES);
                if (summary.failed) issues.add("rolling failed, see the log");
                else if (summary.emptyRolls == summary.rolls) issues.add("gave nothing in " + COVERAGE_SAMPLES + " rolls (needs a context the preview can't build?)");
                List<String> never = new ArrayList<>();
                for (LootSummary.Entry entry : summary.entries) {
                    if (!entry.rollsOnly && entry.chance(summary.rolls) == 0) never.add(LootSummary.itemId(new net.minecraft.world.item.ItemStack(entry.item())).replace("minecraft:", ""));
                }
                if (!never.isEmpty()) issues.add(never.size() + " named item(s) never rolled: " + String.join(", ", never.subList(0, Math.min(5, never.size()))) + (never.size() > 5 ? ", ..." : ""));
            }
            issues.addAll(info.notes);
            for (String function : info.functions) {
                if (!function.contains(":") || function.startsWith("minecraft:")) continue;
                issues.add("modded function " + function + " (applied in rolls, not described)");
            }
            if (issues.isEmpty()) clean++;
            else problems.add(table + ": " + String.join("; ", issues));
            report.add(table + " | " + family.label + " | " + (issues.isEmpty() ? "ok" : String.join("; ", issues)));
        }
        for (String json : LootHandler.jsonTables()) {
            if ((namespace == null || json.startsWith(namespace + ":")) && !registered.contains(json)) {
                problems.add(json + ": JSON file exists but the game didn't load it (broken JSON?)");
                report.add(json + " | not loaded | JSON file exists but the game didn't load it");
            }
        }

        source.sendSuccess(() -> Component.literal("Loot Explorer coverage" + (namespace == null ? "" : " for " + namespace) + ": "
                + tables.size() + " loot tables").withStyle(ChatFormatting.GOLD), false);
        int shownFinal = shown, blocksFinal = blocks, hiddenFinal = hidden, cleanFinal = clean;
        source.sendSuccess(() -> Component.literal("Shown: " + shownFinal + "   block drops (preview command only): " + blocksFinal
                + "   not shown: " + hiddenFinal + "   no problems: " + cleanFinal), false);
        String families = perFamily.entrySet().stream().map(e -> e.getKey().label + " " + e.getValue()).collect(Collectors.joining(", "));
        source.sendSuccess(() -> Component.literal(families).withStyle(ChatFormatting.GRAY), false);
        if (player == null) source.sendSuccess(() -> Component.literal("Run as a player to also roll each table.").withStyle(ChatFormatting.GRAY), false);
        int listed = 0;
        for (String problem : problems) {
            if (listed++ == 12) {
                int more = problems.size() - 12;
                source.sendSuccess(() -> Component.literal("... and " + more + " more in the report").withStyle(ChatFormatting.GRAY), false);
                break;
            }
            source.sendSuccess(() -> Component.literal(problem).withStyle(ChatFormatting.YELLOW), false);
        }
        Path file = Platform.getGameFolder().resolve("lootexplorer-coverage.txt");
        try {
            Files.write(file, report, StandardCharsets.UTF_8);
            source.sendSuccess(() -> Component.literal("Full report: " + file.toAbsolutePath()).withStyle(ChatFormatting.GRAY), false);
        } catch (IOException e) {
            Constants.LOGGER.error("Could not write the coverage report", e);
        }
        return tables.size();
    }
}
