package org.bytechen.rottenruins.platform.forge.infection.event;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.bytechen.rottenruins.HallMod;

/**
 * Forge 事件总线订阅器（1.21.1）—— 把游戏总线事件接到 {@link InfCoreEventHelpers}。
 *
 * <h3>本波改动</h3>
 * <ul>
 *   <li><b>删掉 {@code onAttachCapabilities}</b>：{@code AttachCapabilitiesEvent} 在 NeoForge 21.1
 *       已删除，附件改由 {@code Attachments.ATTACHMENT_TYPES} 静态注册 + {@code getData} 惰性创建。</li>
 *   <li>{@code bus = Bus.GAME}：1.21.1 的枚举是 {@code EventBusSubscriber.Bus.GAME}
 *       （老 {@code Bus.FORGE} 已改名），这里用全限定写法避免 import 歧义。</li>
 *   <li>{@code LivingEvent.LivingTickEvent} → {@link EntityTickEvent.Post}：
 *       1.21.1 把 tick 事件拆成 Pre/Post，老「tick 结束时」语义对应 <b>Post</b>。</li>
 * </ul>
 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class InfCoreEventHandler {

    private InfCoreEventHandler() {}

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        InfCoreEventHelpers.handleLivingDeath(event);
    }

    @SubscribeEvent
    public static void onLivingTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.LivingEntity living)) return;
        InfCoreEventHelpers.handleLivingTick(living);
    }
}
