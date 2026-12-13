package org.bytechen.rottenruins.client.gun;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.InputEvent;
import org.bytechen.rottenruins.network.c2s.AnomalyLongGunFirePacket;
import org.bytechen.rottenruins.overworld.registry.items.AnomalyLongGunItem;

/**
 * 异常长铳的客户端左键入口。
 *
 * <p>挂 {@code InteractionKeyMappingTriggered}（左键已过原版判定），主手是长铳时
 * 取消这一刀近战、只发一个 C2S 发射申请；弹药消耗、冷却、是否空槽全部由服务端判定，
 * 客户端不参与权威结算。</p>
 *
 * <p>刻意不改 {@code event.setSwingHand} 之外的表现：手摆保留，看起来才像"开了一枪"。</p>
 */
@EventBusSubscriber(modid = "rotten_ruins", value = Dist.CLIENT)
public final class AnomalyLongGunClientHandler {

    private AnomalyLongGunClientHandler() {}

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) return;
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null) return;
        if (!(player.getMainHandItem().getItem() instanceof AnomalyLongGunItem)) return;

        // 持枪时左键不应该同时打出一拳：整条事件取消；手也不摆，镜头里只留枪自身的开火动画。
        event.setCanceled(true);
        event.setSwingHand(false);
        AnomalyLongGunFirePacket.send();
    }
}
