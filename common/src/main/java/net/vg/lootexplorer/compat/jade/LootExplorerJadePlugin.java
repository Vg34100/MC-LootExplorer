package net.vg.lootexplorer.compat.jade;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/** Optional Jade look-at tooltip: an unopened container's, vault's or spawner's loot, and a mob's drops. Never loaded without Jade. */
@WailaPlugin
public final class LootExplorerJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(LootTableProvider.INSTANCE, BlockEntity.class);
        registration.registerEntityDataProvider(MobLootProvider.INSTANCE, net.minecraft.world.entity.LivingEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(LootTableTooltip.INSTANCE, Block.class);
        registration.registerEntityComponent(MobLootTooltip.INSTANCE, net.minecraft.world.entity.LivingEntity.class);
    }
}
