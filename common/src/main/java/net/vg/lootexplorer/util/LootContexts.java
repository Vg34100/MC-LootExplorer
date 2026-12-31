package net.vg.lootexplorer.util;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Builds the loot context the game itself would use for a table of each family: a chest opened
 * by the player, a mob killed by the player, a bobber in open water, a brushed block, and so on.
 * One permissive parameter set accepts every parameter, so a table never fails to roll because
 * Loot Explorer guessed its family wrong; conditions that need a missing parameter simply fail.
 */
public final class LootContexts {
    private LootContexts() {}

    //? if >=26.1 {
    static final net.minecraft.util.context.ContextKeySet ANY = new net.minecraft.util.context.ContextKeySet.Builder()
    //? } else {
    /*static final net.minecraft.world.level.storage.loot.parameters.LootContextParamSet ANY = new net.minecraft.world.level.storage.loot.parameters.LootContextParamSet.Builder()
    *///? }
            .optional(LootContextParams.ORIGIN)
            .optional(LootContextParams.THIS_ENTITY)
            .optional(LootContextParams.TOOL)
            .optional(LootContextParams.DAMAGE_SOURCE)
            .optional(LootContextParams.LAST_DAMAGE_PLAYER)
            .optional(LootContextParams.BLOCK_STATE)
            //? if >=1.21 {
            .optional(LootContextParams.ATTACKING_ENTITY)
            .optional(LootContextParams.DIRECT_ATTACKING_ENTITY)
            //? } else {
            /*.optional(LootContextParams.KILLER_ENTITY)
            .optional(LootContextParams.DIRECT_KILLER_ENTITY)
            *///? }
            //? if >=26.1 {
            .optional(LootContextParams.INTERACTING_ENTITY)
            //? }
            .build();

    /** Per-call cache of the stand-in mobs, so many rolls of one table reuse one entity. */
    public static final class Session {
        private final Map<EntityType<?>, Entity> mobs = new HashMap<>();
        private FishingHook hook;
        private Entity frog;
    }

    private static Entity frog(ServerLevel level, Session session, int variant) {
        if (session.frog == null) session.frog = MobDeaths.frog(level, variant);
        return session.frog;
    }

    /**
     * @param noOrigin leave out the position; exploration maps then skip their structure search
     *                 (which would otherwise run, and make a new map, on every sample roll)
     */
    public static LootParams params(Player player, Identifier table, LootFamily family, boolean noOrigin, Session session) {
        return params(player, table, family, noOrigin, session, 0);
    }

    /** @param options {@link PreviewOptions} bits: Looting is applied by the caller (held sword), the rest here */
    public static LootParams params(Player player, Identifier table, LootFamily family, boolean noOrigin, Session session, int options) {
        ServerLevel level = (ServerLevel) player.level();
        float luck = player.getLuck() + PreviewOptions.luck(options) + (family == LootFamily.FISHING ? PreviewOptions.seaLuck(options) : 0);
        LootParams.Builder b = new LootParams.Builder(level).withLuck(luck);
        Vec3 pos = player.position();
        if (!noOrigin) b.withParameter(LootContextParams.ORIGIN, pos);
        switch (family) {
            case ENTITY, CHARGED_CREEPER -> {
                Entity victim = mobFor(level, table, session);
                if (victim != null) victim.setRemainingFireTicks(PreviewOptions.onFire(options) ? 100 : 0);
                b.withParameter(LootContextParams.THIS_ENTITY, victim != null ? victim : player);
                Entity killer = PreviewOptions.frog(options) > 0 ? frog(level, session, PreviewOptions.frog(options))
                        : PreviewOptions.playerKill(options) ? player : null;
                if (killer == player) {
                    b.withParameter(LootContextParams.DAMAGE_SOURCE, player.damageSources().playerAttack(player));
                    b.withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player);
                } else if (killer instanceof net.minecraft.world.entity.LivingEntity mob) {
                    b.withParameter(LootContextParams.DAMAGE_SOURCE, player.damageSources().mobAttack(mob));
                } else {
                    b.withParameter(LootContextParams.DAMAGE_SOURCE, player.damageSources().generic());
                }
                if (killer != null) {
                    //? if >=1.21 {
                    b.withParameter(LootContextParams.ATTACKING_ENTITY, killer);
                    b.withParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, killer);
                    //? } else {
                    /*b.withParameter(LootContextParams.KILLER_ENTITY, killer);
                    b.withParameter(LootContextParams.DIRECT_KILLER_ENTITY, killer);
                    *///? }
                }
            }
            case FISHING -> {
                b.withParameter(LootContextParams.TOOL, MobDeaths.rod(player, PreviewOptions.seaLuck(options)));
                b.withParameter(LootContextParams.THIS_ENTITY, hook(player, level, session));
            }
            case BRUSHABLE -> {
                b.withParameter(LootContextParams.THIS_ENTITY, player);
                b.withParameter(LootContextParams.TOOL, new ItemStack(Items.BRUSH));
            }
            case SHEARING -> {
                Entity sheared = mobFor(level, table, session);
                b.withParameter(LootContextParams.THIS_ENTITY, sheared != null ? sheared : player);
                b.withParameter(LootContextParams.TOOL, new ItemStack(Items.SHEARS));
            }
            case VAULT -> {
                b.withParameter(LootContextParams.THIS_ENTITY, player);
                item(table.getPath().contains("ominous") ? "ominous_trial_key" : "trial_key")
                        .ifPresent(key -> b.withParameter(LootContextParams.TOOL, new ItemStack(key)));
            }
            case GIFT, BARTER, EQUIPMENT, INTERACT -> {
                Entity giver = mobFor(level, table, session);
                b.withParameter(LootContextParams.THIS_ENTITY, giver != null ? giver : player);
                //? if >=26.1 {
                if (family == LootFamily.INTERACT) b.withParameter(LootContextParams.INTERACTING_ENTITY, player);
                //? }
                if (family == LootFamily.INTERACT) b.withParameter(LootContextParams.TOOL, player.getMainHandItem());
            }
            case BLOCK -> {
                b.withParameter(LootContextParams.THIS_ENTITY, player);
                b.withParameter(LootContextParams.TOOL, ItemStack.EMPTY);
                String name = table.getPath().substring(table.getPath().indexOf('/') + 1);
                BuiltInRegistries.BLOCK.getOptional(ModIds.id(table.getNamespace(), name))
                        .ifPresent(block -> b.withParameter(LootContextParams.BLOCK_STATE, block.defaultBlockState()));
            }
            default -> b.withParameter(LootContextParams.THIS_ENTITY, player);
        }
        return b.create(ANY);
    }

    /** The mob a table belongs to, from its path: entities/zombie, shearing/sheep/white, gameplay/cat_morning_gift... */
    public static Optional<EntityType<?>> mobType(Identifier table) {
        String[] parts = table.getPath().split("/");
        for (int i = 1; i < parts.length; i++) {
            String part = parts[i];
            while (!part.isEmpty()) {
                Optional<EntityType<?>> type = entityType(table.getNamespace(), part);
                if (type.isEmpty() && !table.getNamespace().equals("minecraft")) type = entityType("minecraft", part);
                if (type.isPresent()) return type;
                int cut = part.lastIndexOf('_');
                part = cut < 0 ? "" : part.substring(0, cut);
            }
        }
        if (table.getPath().startsWith("gameplay/hero_of_the_village")) return entityType("minecraft", "villager");
        if (table.getPath().startsWith("gameplay/piglin_bartering")) return entityType("minecraft", "piglin");
        return Optional.empty();
    }

    private static Optional<EntityType<?>> entityType(String namespace, String path) {
        Identifier id = ModIds.id(namespace, path);
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(id)) return Optional.empty();
        return BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(t -> (EntityType<?>) t);
    }

    private static Entity mobFor(ServerLevel level, Identifier table, Session session) {
        EntityType<?> type = mobType(table).orElse(null);
        if (type == null || BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath().equals("player")) return null;
        return session.mobs.computeIfAbsent(type, t -> {
            try {
                //? if >=26.1 {
                return t.create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
                //? } else {
                /*return t.create(level);
                *///? }
            } catch (RuntimeException failed) {
                return null;
            }
        });
    }

    private static FishingHook hook(Player player, ServerLevel level, Session session) {
        if (session.hook == null) {
            FishingHook fishing = player.fishing;
            // the constructor hooks itself to the player; a fresh hook counts as being in open water
            session.hook = new FishingHook(player, level, 0, 0);
            player.fishing = fishing;
        }
        return session.hook;
    }

    static Optional<Item> item(String path) {
        return BuiltInRegistries.ITEM.getOptional(ModIds.id("minecraft", path)).filter(i -> i != Items.AIR);
    }

    static Optional<Block> block(String path) {
        return BuiltInRegistries.BLOCK.getOptional(ModIds.id("minecraft", path));
    }
}
