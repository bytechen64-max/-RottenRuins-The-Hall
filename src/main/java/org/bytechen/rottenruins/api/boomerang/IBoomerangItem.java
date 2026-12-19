package org.bytechen.rottenruins.api.boomerang;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/** Server-side behavior hooks. Stack arguments are projectile snapshots, not inventory stacks. */
public interface IBoomerangItem {
    default BoomerangConsumption consumptionMode(ItemStack stack) { return BoomerangConsumption.DURABILITY; }
    default int consumptionCost(ItemStack stack) { return 1; }
    default int cooldownTicks(ItemStack stack) { return 30; }
    default float throwDamage(ItemStack stack) { return 6.0F; }
    default double outboundSpeed(ItemStack stack) { return 0.9D; }
    default double returnSpeed(ItemStack stack) { return 1.2D; }
    /** Maximum outbound path length in blocks, in addition to the time limit. */
    default double outboundRange(ItemStack stack) { return Double.POSITIVE_INFINITY; }
    default int outboundTicks(ItemStack stack) { return 16; }
    default int maxLifetimeTicks(ItemStack stack) { return 160; }
    /** Null disables the trail. */
    default ParticleOptions trailParticle(ItemStack stack) { return null; }
    default void onThrown(BoomerangFlight projectile, Player player, ItemStack stack) {}
    /** Resolve one hit before notifying onEntityHit. */
    default boolean applyHit(BoomerangFlight flight, ItemStack stack, EntityHitResult hit) {
        var projectile = flight.projectile();
        return hit.getEntity().hurt(projectile.damageSources().thrown(projectile, projectile.getOwner()), throwDamage(stack));
    }
    /** Called once per target per flight leg, including rejected damage (damaged=false). */
    default void onEntityHit(BoomerangFlight projectile, ItemStack stack, EntityHitResult hit, boolean damaged) {}
    default void onBlockHit(BoomerangFlight projectile, ItemStack stack, BlockHitResult hit) {}
    /** Notification only: no inventory item is created on return. */
    default void onReturned(BoomerangFlight projectile, Player player, ItemStack stack) {}
}
