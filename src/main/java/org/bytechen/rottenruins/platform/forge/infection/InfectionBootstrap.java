package org.bytechen.rottenruins.platform.forge.infection;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.bytechen.rottenruins.command.infection.DifficultyCommand;
import org.bytechen.rottenruins.core.infection.InfectionIds;
import org.bytechen.rottenruins.network.NetworkHelper;
import org.bytechen.rottenruins.utils.logging.InfectionLog;
import org.bytechen.rottenruins.utils.logging.ThrottledLogger;

/**
 * Infection systems owned and initialized by Rotten Ruins（1.21.1 版）。
 *
 * <p>迁移点：事件订阅已切换到 NeoForge。
 * {@code MinecraftForge.EVENT_BUS} → {@code NeoForge.EVENT_BUS}；
 * {@code NetworkHelper} 指向<b>顶层</b> {@code org.bytechen.rottenruins.network.NetworkHelper}
 * —— 它才有 {@code register()}（platform 侧那份已改成纯 {@code PacketDistributor} 发送壳，
 * 里面的 action 处理器登记已迁到 {@code PlatformPayloads}）。</p>
 */
public final class InfectionBootstrap {

    private InfectionBootstrap() {}

    public static void init(IEventBus modEventBus) {
        if (ModList.get().isLoaded(InfectionIds.NAMESPACE)) {
            throw new IllegalStateException("Rotten Ruins includes the infection core. "
                    + "Remove the standalone infcore jar from the mods directory.");
        }
        org.bytechen.rottenruins.gameplay.infection.InfectionRuntime.install(new ForgeInfectionServices());
        InfectionBootstrap core = new InfectionBootstrap();

        modEventBus.addListener(core::commonSetup);

        NeoForge.EVENT_BUS.register(core);

        NetworkHelper.register();
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        InfectionLog.LOGGER.info("Rotten Ruins infection core common setup complete.");
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        InfectionLog.LOGGER.info("Rotten Ruins infection core server starting.");
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        // 把节流器窗口内还没汇总的事件数补一条日志，避免关服时丢掉统计
        ThrottledLogger.flushAll();
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        DifficultyCommand.register(event.getDispatcher());
    }
}
