package org.bytechen.rottenruins.event.impl;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.registry.blockentity.FleshbedBlockEntity;

/**
 * 血肉床的强制加载票据「回收站」。
 *
 * <p><b>1.20.1 → 1.21.1 映射</b>：
 * {@code ForgeChunkManager.setForcedChunkLoadingCallback(MODID, (level, tickets) -> ...)}
 * 在 NeoForge 21.1 已删除。替代物是<b>按 controller 分账</b>的票据体系：</p>
 * <ul>
 *   <li>{@link TicketController} = (id, {@code LoadingValidationCallback}) —— 每个 mod 可注册多个，
 *       票据归属按 controller 划分，不再有「全局回调 + 按 modid 过滤」；</li>
 *   <li>注册时机 = {@link RegisterTicketControllersEvent}（<b>mod 总线</b>事件，
 *       不是 {@code FMLCommonSetupEvent#enqueueWork} —— 后者登记不进去）；</li>
 *   <li>回调参数从 {@code (level, tickets)} 变成 {@code (level, TicketHelper)}，
 *       剔除语义不变：{@code removeAllTickets(pos)} 现在挂在 {@code TicketHelper} 上。</li>
 * </ul>
 *
 * <p>语义等价性：原回调只在 chunk 从存档重新加载/重算票据时跑，用来丢掉「血肉床已经不需要票据」的
 * 残留强制加载。新写法把同一个判定放进同一时机（{@code LoadingValidationCallback} 就是该时机），
 * 判定条件与判定顺序一字未改。</p>
 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class FleshbedRitualTickets {

    /** 票据归属 id（1.20.1 用的是 modid 字符串，这里必须是 ResourceLocation）。 */
    public static final ResourceLocation CONTROLLER_ID =
            ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "fleshbed");

    /** 血肉床专用票据控制器；其它子系统要强加载请各自登记，别复用这个。 */
    public static final TicketController FLESHBED_TICKETS = new TicketController(CONTROLLER_ID,
            (level, tickets) -> {
                for (var pos : tickets.getBlockTickets().keySet()) {
                    if (!(level.getBlockEntity(pos) instanceof FleshbedBlockEntity bed) || !bed.needsTicket()) {
                        tickets.removeAllTickets(pos);
                    }
                }
            });

    private FleshbedRitualTickets() {
    }

    @SubscribeEvent
    public static void registerTicketControllers(RegisterTicketControllersEvent event) {
        event.register(FLESHBED_TICKETS);
    }
}
