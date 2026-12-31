package net.vg.lootexplorer.util;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Map;
import java.util.function.Supplier;

/**
 * The preview settings that change how a mob dies or what the player holds: a Looting sword in hand,
 * a frog doing the killing (froglights from magma cubes), a charged creeper's explosion (mob heads),
 * a Luck of the Sea rod. Each maps onto the same context the game builds in play.
 */
public final class MobDeaths {
    private MobDeaths() {}

    /** Heads a charged creeper explosion drops before 26.3, where it became the charged_creeper/ tables. */
    private static final Map<String, String> HEADS = Map.of(
            "zombie", "zombie_head", "skeleton", "skeleton_skull", "creeper", "creeper_head",
            "wither_skeleton", "wither_skeleton_skull", "piglin", "piglin_head");

    /** The charged-creeper table for a mob table ({@code ns:charged_creeper/<mob>}) if the game has one. */
    public static String chargedTable(String table) {
        Identifier id = ModIds.parse(table);
        if (!id.getPath().startsWith("entities/")) return null;
        String charged = id.getNamespace() + ":charged_creeper/" + id.getPath().substring("entities/".length());
        return LootHandler.json(charged) != null ? charged : null;
    }

    /** The head a charged creeper makes this mob drop, or null if it drops none. */
    public static Item headFor(String table) {
        Identifier id = ModIds.parse(table);
        if (!id.getPath().startsWith("entities/")) return null;
        if (chargedTable(table) != null) return Items.CREEPER_HEAD; // only needs to be non-null: the table says which head
        String head = HEADS.get(id.getPath().substring("entities/".length()));
        return head == null || !id.getNamespace().equals("minecraft") ? null : LootContexts.item(head).orElse(null);
    }

    /** Runs {@code work} with a Looting sword in the player's main hand, as an attack with it would. */
    public static <T> T withLooting(Player player, int level, Supplier<T> work) {
        if (level <= 0) return work.get();
        ItemStack held = player.getItemBySlot(EquipmentSlot.MAINHAND);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        enchant(player, sword, "looting", level);
        player.setItemSlot(EquipmentSlot.MAINHAND, sword);
        try {
            return work.get();
        } finally {
            player.setItemSlot(EquipmentSlot.MAINHAND, held);
        }
    }

    /** A fishing rod with Luck of the Sea at {@code level}. */
    public static ItemStack rod(Player player, int level) {
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        if (level > 0) enchant(player, rod, "luck_of_the_sea", level);
        return rod;
    }

    private static void enchant(Player player, ItemStack stack, String name, int level) {
        //? if >=26.1 {
        var registry = player.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        registry.get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT, ModIds.id("minecraft", name)))
                .ifPresent(holder -> stack.enchant(holder, level));
        //? }
        //? if >=1.21 && <26.1 {
        /*var registry = player.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        registry.getHolder(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT, ModIds.id("minecraft", name)))
                .ifPresent(holder -> stack.enchant(holder, level));
        *///? }
        //? if <1.21 {
        /*var enchantment = BuiltInRegistries.ENCHANTMENT.get(ModIds.id("minecraft", name));
        if (enchantment != null) stack.enchant(enchantment, level);
        *///? }
    }

    /** A frog of the given variant (1 temperate, 2 warm, 3 cold) to stand in as the killer. */
    public static Entity frog(ServerLevel level, int variant) {
        Entity entity;
        try {
            //? if >=26.2 {
            entity = net.minecraft.world.entity.EntityTypes.FROG.create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
            //? } else if >=26.1 {
            /*entity = EntityType.FROG.create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
            *///? } else {
            /*entity = EntityType.FROG.create(level);
            *///? }
        } catch (RuntimeException failed) {
            return null;
        }
        if (!(entity instanceof net.minecraft.world.entity.animal.frog.Frog frog)) return entity;
        //? if >=26.1 {
        var key = variant == 2 ? net.minecraft.world.entity.animal.frog.FrogVariants.WARM
                : variant == 3 ? net.minecraft.world.entity.animal.frog.FrogVariants.COLD : net.minecraft.world.entity.animal.frog.FrogVariants.TEMPERATE;
        level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.FROG_VARIANT).get(key)
                .ifPresent(holder -> frog.setComponent(net.minecraft.core.component.DataComponents.FROG_VARIANT, holder));
        //? }
        //? if >=1.21 && <26.1 {
        /*var key = variant == 2 ? net.minecraft.world.entity.animal.FrogVariant.WARM
                : variant == 3 ? net.minecraft.world.entity.animal.FrogVariant.COLD : net.minecraft.world.entity.animal.FrogVariant.TEMPERATE;
        frog.setVariant(BuiltInRegistries.FROG_VARIANT.getHolderOrThrow(key));
        *///? }
        //? if <1.21 {
        /*frog.setVariant(variant == 2 ? net.minecraft.world.entity.animal.FrogVariant.WARM
                : variant == 3 ? net.minecraft.world.entity.animal.FrogVariant.COLD : net.minecraft.world.entity.animal.FrogVariant.TEMPERATE);
        *///? }
        return frog;
    }
}
