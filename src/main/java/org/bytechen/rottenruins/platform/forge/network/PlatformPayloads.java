package org.bytechen.rottenruins.platform.forge.network;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.platform.forge.combat.slash.SlashNetwork;
import org.bytechen.rottenruins.platform.forge.infection.network.PacketSyncCapability;
import org.bytechen.rottenruins.platform.forge.infection.network.PacketSyncDifficulty;
import org.bytechen.rottenruins.platform.forge.infection.network.PacketSyncWorldData;
import org.bytechen.rottenruins.platform.forge.magic.network.c2s.MagicPoolActionPayload;
import org.bytechen.rottenruins.platform.forge.magic.network.c2s.WheelActionPayload;
import org.bytechen.rottenruins.platform.forge.magic.network.s2c.MagicPoolSyncPacket;
import org.bytechen.rottenruins.platform.forge.magic.network.s2c.ManaSyncPacket;
import org.bytechen.rottenruins.platform.forge.magic.network.s2c.WheelFeedbackPayload;
import org.bytechen.rottenruins.platform.forge.story.StoryTextPayload;

/**
 * platform 层的 payload 注册入口 —— 替代 1.20.1 两份 {@code NetworkHelper.register()}。
 *
 * <h3>为什么合成一个 registrar</h3>
 * <p>1.20.1 有两条独立 {@code SimpleChannel}：感染侧 {@code rotten_ruins:main}（3 包）与
 * 刀光侧 {@code rotten_ruins:slash}（2 包，版本 "2"）。1.21.1 没有「频道对象」——
 * 每个 {@code CustomPacketPayload.Type} 的 {@code ResourceLocation} 就是唯一标识，
 * 因此两套合并成同一个 registrar；protocol 版本取 "2"（沿用刀光侧老版本号，
 * 感染侧老版本 "1.0" 的语义是「不匹配就拒连」，两者等价，取较大者不改变行为）。</p>
 *
 * <h3>方向与 1.20.1 一一对应</h3>
 * <table border="1">
 *   <tr><th>payload</th><th>1.20.1 方向</th><th>此处</th></tr>
 *   <tr><td>{@link ManaSyncPacket}</td><td>{@code Optional.of(PLAY_TO_CLIENT)}</td><td>{@code playToClient}</td></tr>
 *   <tr><td>{@link MagicPoolSyncPacket}</td><td>{@code PLAY_TO_CLIENT}</td><td>{@code playToClient}</td></tr>
 *   <tr><td>{@link WheelFeedbackPayload}</td><td>{@code PLAY_TO_CLIENT}</td><td>{@code playToClient}</td></tr>
 *   <tr><td>{@link PacketSyncCapability}</td><td>{@code PLAY_TO_CLIENT}</td><td>{@code playToClient}</td></tr>
 *   <tr><td>{@link PacketSyncWorldData}</td><td>{@code PLAY_TO_CLIENT}</td><td>{@code playToClient}</td></tr>
 *   <tr><td>{@link PacketSyncDifficulty}</td><td>{@code PLAY_TO_CLIENT}</td><td>{@code playToClient}</td></tr>
 *   <tr><td>{@link SlashNetwork.Visual}</td><td>{@code PLAY_TO_CLIENT}</td><td>{@code playToClient}</td></tr>
 *   <tr><td>{@link WheelActionPayload}</td><td>{@code PLAY_TO_SERVER}（UniversalPacket action）</td><td>{@code playToServer}</td></tr>
 *   <tr><td>{@link MagicPoolActionPayload}</td><td>{@code PLAY_TO_SERVER}（UniversalPacket action）</td><td>{@code playToServer}</td></tr>
 *   <tr><td>{@link SlashNetwork.Request}</td><td>{@code PLAY_TO_SERVER}</td><td>{@code playToServer}</td></tr>
 * </table>
 *
 * <h3>2026-12 修复：轮盘 / 星图「点了没反应」</h3>
 * <p>这两个 C2S 动作原先由 {@code UniversalPacket} + {@code PacketActionRegistry} 按 action 字符串分发。
 * netcore 删掉 {@code UniversalPacket} 后，{@code NetworkHelper.register()} 里两行处理器登记只能被注释掉，
 * 结果 <b>编译通过、进游戏点了毫无反应、日志也不报错</b>。现在补成 payload 并在本类注册，
 * 包体仍是同一个 {@code CompoundTag}、NBT key 原样（{@code a/pg/ix/slots}、{@code a/p/i}）。</p>
 *
 * <p>handler 里不再调 {@code ctx.setPacketHandled(true)}（1.21 默认已处理），也不再需要
 * {@code ctx.enqueueWork(...)}：registrar 默认把 handler 排到主线程。</p>
 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class PlatformPayloads {

    /** 协议版本：沿用刀光侧 1.20.1 的 "2"。改动任何 payload 的 wire 字段时必须 +1。 */
    public static final String PROTOCOL_VERSION = "2";

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);

        // ── S2C：服务端 → 客户端 ──
        registrar.playToClient(ManaSyncPacket.TYPE, ManaSyncPacket.STREAM_CODEC, ManaSyncPacket::handle);
        registrar.playToClient(MagicPoolSyncPacket.TYPE, MagicPoolSyncPacket.STREAM_CODEC, MagicPoolSyncPacket::handle);
        registrar.playToClient(WheelFeedbackPayload.TYPE, WheelFeedbackPayload.STREAM_CODEC, WheelFeedbackPayload::handle);
        registrar.playToClient(StoryTextPayload.TYPE, StoryTextPayload.STREAM_CODEC, StoryTextPayload::handle);
        registrar.playToClient(PacketSyncCapability.TYPE, PacketSyncCapability.STREAM_CODEC, PacketSyncCapability::handle);
        registrar.playToClient(PacketSyncWorldData.TYPE, PacketSyncWorldData.STREAM_CODEC, PacketSyncWorldData::handle);
        registrar.playToClient(PacketSyncDifficulty.TYPE, PacketSyncDifficulty.STREAM_CODEC, PacketSyncDifficulty::handle);
        registrar.playToClient(SlashNetwork.Visual.TYPE, SlashNetwork.Visual.STREAM_CODEC, SlashNetwork.Visual::handle);

        // ── C2S：客户端 → 服务端 ──
        registrar.playToServer(WheelActionPayload.TYPE, WheelActionPayload.STREAM_CODEC, WheelActionPayload::handle);
        registrar.playToServer(MagicPoolActionPayload.TYPE, MagicPoolActionPayload.STREAM_CODEC, MagicPoolActionPayload::handle);
        registrar.playToServer(SlashNetwork.Request.TYPE, SlashNetwork.Request.STREAM_CODEC, SlashNetwork.Request::handle);
    }

    private PlatformPayloads() {
    }
}
