package org.bytechen.rottenruins.content.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.api.boomerang.BoomerangFlight;
import org.bytechen.rottenruins.api.render.GuiEffectTypes;
import org.bytechen.rottenruins.network.NetworkHelper;
import org.bytechen.rottenruins.overworld.registry.items.BoomerangItem;
import org.bytechen.rottenruins.utils.entity.DamageImmunity;
import org.bytechen.rottenruins.utils.entity.SetHealthDieUnti;

public final class CosmicBoomerangItem extends BoomerangItem {
    private static final int RANGE = 30;
    private static final int FLASH_HOLD_TICKS = 24;
    private static final int FLASH_FADE_TICKS = 6;

    public CosmicBoomerangItem() {
        super(new Properties().durability(384).rarity(Rarity.EPIC));
    }

    @Override public double outboundRange(ItemStack stack) { return RANGE; }
    @Override public double outboundSpeed(ItemStack stack) { return 2.25D; }
    @Override public double returnSpeed(ItemStack stack) { return 2.5D; }
    @Override public int outboundTicks(ItemStack stack) { return 24; }

    @Override
    protected Component damageTooltip(ItemStack stack) {
        return Component.translatable("tooltip.rotten_ruins.cosmic_boomerang.hit", RANGE)
                .withStyle(ChatFormatting.AQUA);
    }

    @Override
    public boolean applyHit(BoomerangFlight flight, ItemStack stack, EntityHitResult hit) {
        if (!(hit.getEntity() instanceof LivingEntity target) || !target.isAlive()
                || DamageImmunity.isImmune(target)) return false;

        var projectile = flight.projectile();
        var owner = projectile.getOwner();
        if (owner instanceof ServerPlayer player) {
            // ProjectileUtil's entity-only hit result points at the feet. Recover the swept contact.
            Vec3 start = projectile.position();
            Vec3 impact = target.getBoundingBox().inflate(0.3D)
                    .clip(start, start.add(projectile.getDeltaMovement())).orElse(start);
            NetworkHelper.sendGuiShaderToPlayer(player, GuiEffectTypes.TYPE_BLACK_FLASH,
                    projectile.getUUID(), FLASH_HOLD_TICKS + FLASH_FADE_TICKS, 0, FLASH_FADE_TICKS, impact);
        }
        return SetHealthDieUnti.applyDirect(target, owner instanceof LivingEntity living ? living : null,
                projectile.damageSources().thrown(projectile, owner), 0.0F).success();
    }
}
