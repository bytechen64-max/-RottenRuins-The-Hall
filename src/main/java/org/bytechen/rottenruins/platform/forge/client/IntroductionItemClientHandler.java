package org.bytechen.rottenruins.platform.forge.client;

import net.minecraft.world.InteractionResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.bus.api.SubscribeEvent;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.client.gui.markdown.MarkdownScreen;
import org.bytechen.rottenruins.overworld.registry.RegisterItem;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * Opens the introduction document for the local player using the item.
 *
 * <h3>{@code setCanceled} 分流结论：保留不动</h3>
 * <p>形参已是<b>具体可取消事件</b> {@code PlayerInteractEvent.RightClickItem}
 * （源码核验 21.1.212：{@code public static class RightClickItem extends PlayerInteractEvent
 * implements ICancellableEvent}），{@code setCanceled(boolean)} 由 {@code ICancellableEvent} 提供、
 * 在缺 bus jar 的静态扫描里被误报。按 eventer 的分流口径：<b>不动</b>，
 * 不需要 {@code instanceof} 收窄、更不需要 try-catch。</p>
 *
 * <h3>顺手修掉的编译阻塞</h3>
 * <p>{@code bus = Bus.GAME} 里的 {@code Bus} 是 {@code EventBusSubscriber} 的嵌套枚举，
 * 本文件没 import 它 → 编译不过；已写成全限定 {@code EventBusSubscriber.Bus.GAME}
 * （{@code Bus.FORGE} 在 21.1 已改名 GAME，语义不变）。</p>
 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class IntroductionItemClientHandler {
    private IntroductionItemClientHandler() {}

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!event.getEntity().isLocalPlayer() || !event.getItemStack().is(RegisterItem.INTRODUCTION.get())) {
            return;
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        MarkdownScreen.open(RegisterItem.INTRODUCTION.getId());
    }
}
