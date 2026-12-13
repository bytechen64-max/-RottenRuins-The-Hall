package org.bytechen.rottenruins.event.impl;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.content.magic.effect.StunEffect;
import net.neoforged.fml.common.EventBusSubscriber;

/** 晕眩期间禁止使用物品、攻击与丢弃物品；位移和视角由 {@link StunEffect} 每 tick 锁回。 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class StunHandlers {

    private StunHandlers() {
    }

    private static boolean stunned(LivingEntity entity) {
        return entity != null && !entity.level().isClientSide && StunEffect.isStunned(entity);
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        cancelInteraction(event);
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        cancelInteraction(event);
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        cancelInteraction(event);
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        cancelInteraction(event);
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        cancelInteraction(event);
    }

    private static <T extends PlayerInteractEvent & ICancellableEvent> void cancelInteraction(T event) {
        if (stunned(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseStart(LivingEntityUseItemEvent.Start event) {
        if (stunned(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseTick(LivingEntityUseItemEvent.Tick event) {
        if (stunned(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (stunned(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onToss(ItemTossEvent event) {
        if (stunned(event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLivingTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        // EntityTickEvent.Post 的 getEntity() 是 Entity（不是 LivingEntity），先收窄。
        if (!(event.getEntity() instanceof LivingEntity entity)) return;
        if (entity instanceof Player player && stunned(player)) player.setDeltaMovement(0.0D, 0.0D, 0.0D);
        // 眩晕期间存档 / 卸载后回来：标记还在但效果已经没了，把 AI 还回去，别让生物永久变傻
        if (entity instanceof net.minecraft.world.entity.Mob mob && !mob.level().isClientSide) {
            StunEffect.healIfStale(mob);
        }
    }
}
