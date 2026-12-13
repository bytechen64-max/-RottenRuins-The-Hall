package org.bytechen.rottenruins.network;

import org.bytechen.rottenruins.network.c2s.AnomalyLongGunFirePacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bytechen.rottenruins.network.c2s.VoidSwordStrikePacket;
import org.bytechen.rottenruins.network.c2s.PotentialCraftFillPacket;
import org.bytechen.rottenruins.network.s2c.EffectSyncPayload;

import java.util.UUID;

/**
 * 发送侧外壳（替代 1.20.1 的 {@code NETWORK} 那层通道壳）。
 *
 * <p>1.21.1 没有 channel 对象：所有发送都是
 * {@link PacketDistributor} 的静态方法。方法名保持 1.20.1 的形态，
 * 便于外部调用点（{@code client/**}、{@code event/**}、{@code overworld/**}、{@code platform/**}）
 * 只改 import 与 payload 类型名就能编译。</p>
 *
 * <p>通道注册已经搬到 {@link ModNetwork}（{@code RegisterPayloadHandlersEvent}），
 * 这里只保留 {@link #register()} 作为"action 处理器登记"的公共入口
 * （1.20.1 时代它在 {@code HallMod} 的公共初始化里被调用）。</p>
 */
public final class NetworkHelper {

    private NetworkHelper() {}

    // ════════ 注册（只登记 action 分发器，payload 注册见 ModNetwork / PlatformPayloads） ════════

    /**
     * 登记走 {@code UniversalPayload} + {@code PacketActionRegistry} 的 action 处理器。
     * 必须在公共初始化阶段（两端都加载）调用一次。
     *
     * <p><b>platform 侧的两个动作已迁出本方法</b>（2026-12）：轮盘 {@code WheelActionPacket}
     * 与星图 {@code MagicPoolActionPacket} 现在是真正的 {@code CustomPacketPayload}
     * （{@code WheelActionPayload} / {@code MagicPoolActionPayload}），由
     * {@code platform.forge.network.PlatformPayloads} 的 {@code playToServer} 注册，
     * 服务端入口是对应的 {@code handleRequest(...)}。
     * 它们各自的 {@code register()} 已降级为 {@code @Deprecated} 的 no-op（只为兼容老调用点），
     * <b>在这里再调一次没有任何效果，也不会重新登记 action</b> —— 别被历史残留误导。</p>
     */
    public static void register() {
        // C2S：虚空剑强制斩杀（仍走 UniversalPayload + action 分发）
        VoidSwordStrikePacket.register();
        AnomalyLongGunFirePacket.register();
        // C2S：JEI 一键填充（同上）
        PotentialCraftFillPacket.register();
        // 轮盘 / 星图两个 C2S 动作：见 PlatformPayloads（payload 注册），此处不再登记。
    }

    // ════════ 发送 ════════

    /** 发给指定玩家（老 {@code PacketDistributor.PLAYER}）。 */
    public static <MSG extends CustomPacketPayload> void sendToPlayer(ServerPlayer player, MSG msg) {
        PacketDistributor.sendToPlayer(player, msg);
    }

    /** 发给所有人（老 {@code PacketDistributor.ALL.noArg()}）。 */
    public static <MSG extends CustomPacketPayload> void sendToAllClients(MSG msg) {
        PacketDistributor.sendToAllPlayers(msg);
    }

    /** 同 {@link #sendToAllClients}，保留 1.20.1 的大写别名。 */
    public static <MSG extends CustomPacketPayload> void sendToALLClient(MSG msg) {
        PacketDistributor.sendToAllPlayers(msg);
    }

    /** 发给追踪该实体的客户端（不含实体自己，老 {@code TRACKING_ENTITY}）。 */
    public static <MSG extends CustomPacketPayload> void sendToClient(Entity entity, MSG msg) {
        PacketDistributor.sendToPlayersTrackingEntity(entity, msg);
    }

    /**
     * 发给"追踪该实体的玩家 + 玩家本人"（老 {@code TRACKING_ENTITY_AND_SELF}）。
     *
     * <p>自定义效果的 HUD 要显示自己身上的效果，必须走这个：
     * {@code TRACKING_ENTITY} 不含实体自己。</p>
     */
    public static <MSG extends CustomPacketPayload> void sendToTrackingAndSelf(Entity entity, MSG msg) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, msg);
    }

    /** 发给服务端（老 {@code NETWORK.sendToServer}）。 */
    public static <MSG extends CustomPacketPayload> void sendToServer(MSG msg) {
        PacketDistributor.sendToServer(msg);
    }

    /**
     * 向指定坐标附近的玩家广播（半径 {@code radius} 格）。
     *
     * <p>用于"实体本身已经不在世界里 / 追踪关系已经没了"的场合：
     * 例如感染转化会把受害者 {@code discard()} 再生成新实体，此时
     * {@link #sendToClient(Entity, Object)} 的追踪关系已找不到接收者，只能按坐标投影。</p>
     *
     * <p>1.21.1 的 {@code sendToPlayersNear} 多了一个 {@code excluded} 参数，
     * 1.20.1 的 {@code TargetPoint} 没有"排除者"，这里传 {@code null} 保持一致。</p>
     */
    public static <MSG extends CustomPacketPayload> void sendToNear(ServerLevel level, double x, double y, double z,
                                                                   double radius, MSG msg) {
        PacketDistributor.sendToPlayersNear(level, (ServerPlayer) null, x, y, z, radius, msg);
    }

    // ════════ 静态特效渲染器的便捷入口 ════════

    public static void sendLightningToAll(UUID instanceId, CompoundTag data) {
        sendToALLClient(new EffectSyncPayload("lightning", instanceId, data));
    }

    public static void sendCubeToAll(UUID instanceId, CompoundTag data) {
        sendToALLClient(new EffectSyncPayload("hitbox_cube", instanceId, data));
    }

    public static void sendMeteoriteGroundEffectToAll(UUID instanceId, CompoundTag data) {
        sendToALLClient(new EffectSyncPayload("meteorite_ground", instanceId, data));
    }

    /**
     * 给指定玩家发一次全屏 GUI 着色器叠加特效。
     *
     * @param player          目标玩家
     * @param effectType      着色器类型键（例如 "horror_voronoi"）
     * @param instanceId      唯一实例 UUID
     * @param duration        总时长（tick）
     * @param fadeInDuration  淡入 tick 数
     * @param fadeOutDuration 淡出 tick 数
     */
    public static void sendGuiShaderToPlayer(ServerPlayer player, String effectType,
                                             UUID instanceId, int duration,
                                             int fadeInDuration, int fadeOutDuration) {
        CompoundTag data = new CompoundTag();
        data.putString("type", effectType);
        data.putInt("duration", duration);
        data.putInt("fadeInDuration", fadeInDuration);
        data.putInt("fadeOutDuration", fadeOutDuration);
        sendToPlayer(player, new EffectSyncPayload("gui_shader", instanceId, data));
    }
}
