package org.bytechen.rottenruins.platform.forge.combat.slash;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import org.bytechen.rottenruins.api.combat.slash.ISlashWeapon;
import org.bytechen.rottenruins.gameplay.combat.slash.SlashElementInfusion;
import org.bytechen.rottenruins.gameplay.combat.slash.SlashEngine;
import org.bytechen.rottenruins.gameplay.combat.slash.WitheredBladeVolley;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * Forge event entry only; combat state and settlement belong to SlashEngine.
 *
 * <h3>{@code setCanceled} 分流结论：保留不动</h3>
 * <p>形参 {@code AttackEntityEvent} 在 21.1.212 是
 * {@code public class AttackEntityEvent extends PlayerEvent implements ICancellableEvent}
 * —— 具体可取消事件，{@code setCanceled(boolean)} 直接可用（静态扫描报"缺方法"是缺 bus jar 的假报）。
 * 判定条件（{@code !resolvingTarget() && 主手是 ISlashWeapon}）一字未改。</p>
 *
 * <h3>顺手修掉的编译阻塞（事件 API 迁移，不改任何玩法判定）</h3>
 * <ul>
 *   <li>{@code Bus.GAME} 未限定 → {@code EventBusSubscriber.Bus.GAME}（{@code Bus} 是嵌套枚举，本文件没 import）。</li>
 *   <li>{@code TickEvent.PlayerTickEvent} 在 21.1 已删除（{@code net/neoforged/neoforge/event/TickEvent.java} 不存在），
 *       改为 {@link PlayerTickEvent.Post}；老 {@code event.phase == Phase.END} 的 END 语义由 {@code Post} 承载。</li>
 *   <li>{@code LivingEvent.LivingTickEvent} 也已删除，改为 {@link EntityTickEvent.Post} + {@code instanceof LivingEntity}
 *       收窄（{@code SlashElementInfusion.tick} 需要 LivingEntity）；不影响衰减节奏。</li>
 * </ul>
 */
@EventBusSubscriber(modid = "rotten_ruins", bus = EventBusSubscriber.Bus.GAME)
public final class SlashServer {
    private SlashServer() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void preventVanillaDuplicate(AttackEntityEvent event) {
        if (!ForgeSlashServices.resolvingTarget() && event.getEntity().getMainHandItem().getItem() instanceof ISlashWeapon) event.setCanceled(true);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) SlashEngine.tick(player);
    }

    /** 要素附着按受击者逐 tick 衰减：这里只转发事件，判定与数值都在玩法层。 */
    @SubscribeEvent public static void livingTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity living && !living.level().isClientSide) SlashElementInfusion.tick(living);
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
