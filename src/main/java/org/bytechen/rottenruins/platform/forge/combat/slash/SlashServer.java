package org.bytechen.rottenruins.platform.forge.combat.slash;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.api.combat.slash.ISlashWeapon;
import org.bytechen.rottenruins.gameplay.combat.slash.SlashElementInfusion;
import org.bytechen.rottenruins.gameplay.combat.slash.SlashEngine;
import org.bytechen.rottenruins.gameplay.combat.slash.WitheredBladeVolley;

/** Forge event entry only; combat state and settlement belong to SlashEngine. */
@Mod.EventBusSubscriber(modid = "rotten_ruins", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SlashServer {
    private SlashServer() {}
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventVanillaDuplicate(AttackEntityEvent event) {
        if (!ForgeSlashServices.resolvingTarget() && event.getEntity().getMainHandItem().getItem() instanceof ISlashWeapon
                && !SlashEngine.vanillaAttackEnabled()) event.setCanceled(true);
    }
    /** 原版模式：AttackEntityEvent 不再取消，由这里把原版攻击接到连段账本上。 */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void vanillaAttack(AttackEntityEvent event) {
        if (ForgeSlashServices.resolvingTarget() || !(event.getEntity() instanceof ServerPlayer player)) return;
        var target = event.getTarget();
        if (target instanceof net.minecraftforge.entity.PartEntity<?> part) target = part.getParent();
        SlashEngine.beforeVanillaAttack(player, target);
    }
    /** 原版模式：在主目标真正进入伤害结算时应用连段倍率；伤害公式本身不变。 */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void vanillaHurt(LivingHurtEvent event) {
        if (event.isCanceled() || !SlashEngine.vanillaAttackEnabled()) return;
        if (!(event.getSource().getDirectEntity() instanceof ServerPlayer player)
                || event.getSource().getDirectEntity() != event.getSource().getEntity()) return;
        float multiplier = SlashEngine.onVanillaHurt(player, event.getEntity(), event.getAmount());
        if (multiplier != 1.0F) event.setAmount(event.getAmount() * multiplier);
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) SlashNetwork.sendMode(player);
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) SlashEngine.tick(player);
    }
    /** 要素附着按受击者逐 tick 衰减：这里只转发事件，判定与数值都在玩法层。 */
    @SubscribeEvent public static void livingTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity() != null && !event.getEntity().level().isClientSide) SlashElementInfusion.tick(event.getEntity());
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SlashEngine.logout(player);
            // 凋零之刃的挥砍计数同样按会话存活：登出即丢弃，避免 UUID 账本无限增长。
            WitheredBladeVolley.clear(player);
        }
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent event) {
        SlashEngine.clearAll();
        WitheredBladeVolley.clearAll();
    }
}
