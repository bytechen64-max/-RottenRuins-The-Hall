package org.bytechen.rottenruins.network;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.network.all.PacketActionRegistry;
import org.bytechen.rottenruins.network.all.UniversalPayload;
import org.bytechen.rottenruins.network.c2s.C2SDifficultySelectPayload;
import org.bytechen.rottenruins.network.c2s.FilterSettingsPayload;
import org.bytechen.rottenruins.network.c2s.PacketSyncKeyframePayload;
import org.bytechen.rottenruins.network.s2c.AnomalySyncPayload;
import org.bytechen.rottenruins.network.s2c.CustomEffectSyncPayload;
import org.bytechen.rottenruins.network.s2c.EffectSyncPayload;
import org.bytechen.rottenruins.network.s2c.S2COpenDifficultySelectPayload;
import org.bytechen.rottenruins.network.s2c.SilentBellDrawPayload;
import org.bytechen.rottenruins.network.s2c.SilentBellSyncPayload;

/**
 * 1.21.1 的通道注册入口（替代 1.20.1 的 {@code NetworkHelper.register()} 里的
 * 旧版通道对象 + 一串 registerMessage）。
 *
 * <p>1.21 没有"channel 对象"：每个 {@code CustomPacketPayload.Type} 就是一条通道，
 * 方向由 {@code playToServer/playToClient/playBidirectional} 在编译期钉死。</p>
 *
 * <p>版本字符串沿用 1.20.1 的 {@code PROTOCOL_VERSION = "4"}，语义连续（两端版本不一致会拒连）。</p>
 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModNetwork {

    /** 与 1.20.1 的 {@code PROTOCOL_VERSION} 对齐；wire 格式再变时 +1。 */
    public static final String PROTOCOL_VERSION = "4";

    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);

        // ── 通用载荷：action 字符串分发（双向，1.20.1 里是 5 参注册）──
        registrar.playBidirectional(
                UniversalPayload.TYPE,
                UniversalPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() ->
                        PacketActionRegistry.dispatch(payload.action(), payload.data(), ctx)));

        // ── C2S ──
        registrar.playToServer(
                PacketSyncKeyframePayload.TYPE,
                PacketSyncKeyframePayload.STREAM_CODEC,
                PacketSyncKeyframePayload::handle);
        registrar.playToServer(
                C2SDifficultySelectPayload.TYPE,
                C2SDifficultySelectPayload.STREAM_CODEC,
                C2SDifficultySelectPayload::handle);
        registrar.playToServer(
                FilterSettingsPayload.TYPE,
                FilterSettingsPayload.STREAM_CODEC,
                FilterSettingsPayload::handle);

        // ── S2C ──
        registrar.playToClient(
                EffectSyncPayload.TYPE,
                EffectSyncPayload.STREAM_CODEC,
                EffectSyncPayload::handle);
        registrar.playToClient(
                AnomalySyncPayload.TYPE,
                AnomalySyncPayload.STREAM_CODEC,
                AnomalySyncPayload::handle);
        registrar.playToClient(
                S2COpenDifficultySelectPayload.TYPE,
                S2COpenDifficultySelectPayload.STREAM_CODEC,
                S2COpenDifficultySelectPayload::handle);
        registrar.playToClient(
                CustomEffectSyncPayload.TYPE,
                CustomEffectSyncPayload.STREAM_CODEC,
                CustomEffectSyncPayload::handle);
        registrar.playToClient(
                SilentBellSyncPayload.TYPE,
                SilentBellSyncPayload.STREAM_CODEC,
                SilentBellSyncPayload::handle);
        registrar.playToClient(
                SilentBellDrawPayload.TYPE,
                SilentBellDrawPayload.STREAM_CODEC,
                SilentBellDrawPayload::handle);
    }

    private ModNetwork() {}
}
