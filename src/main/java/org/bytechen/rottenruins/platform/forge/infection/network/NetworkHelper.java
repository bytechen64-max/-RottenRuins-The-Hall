package org.bytechen.rottenruins.platform.forge.infection.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * 网络发送壳 —— 替代 1.20.1 的 {@code SimpleChannel} 版 NetworkHelper。
 *
 * <h3>1.20.1 → 1.21.1 逐条对照（源码核验 21.1.212 {@code PacketDistributor}）</h3>
 * <table border="1">
 *   <tr><th>1.20.1</th><th>此处</th></tr>
 *   <tr><td>{@code NETWORK.send(PacketDistributor.PLAYER.with(() -> p), msg)}</td><td>{@link #sendToPlayer}</td></tr>
 *   <tr><td>{@code PacketDistributor.ALL.noArg()}</td><td>{@link #sendToAllClients}</td></tr>
 *   <tr><td>{@code PacketDistributor.TRACKING_ENTITY.with(() -> e)}</td><td>{@link #sendToClient}</td></tr>
 *   <tr><td>{@code PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> e)}</td><td>{@link #sendToTrackingAndSelf}</td></tr>
 *   <tr><td>{@code PacketDistributor.NEAR.with(() -> new TargetPoint(...))}</td><td>{@link #sendToNear}（多一个 {@code excluded}，传 null）</td></tr>
 *   <tr><td>{@code NETWORK.sendToServer(msg)}</td><td>{@link #sendToServer}</td></tr>
 * </table>
 *
 * <p><b>已删除</b>：{@code SimpleChannel NETWORK}、{@code packetId} 计数器、{@code register()}。
 * 1.21.1 没有「频道对象」——payload 注册即通道，见 {@code platform.forge.network.PlatformPayloads}。
 * 老 {@code newSimpleChannel(..., s -> true, s -> true)} 的「对端没装 mod 也能连」语义，
 * 1.21 由 {@code registrar.optional()} 承担。</p>
 */
public final class NetworkHelper {

    private NetworkHelper() {
    }

    /** == 老 {@code sendToPlayer(ServerPlayer, MSG)} */
    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    /** == 老 {@code sendToAllClients(MSG)} */
    public static void sendToAllClients(CustomPacketPayload payload) {
        PacketDistributor.sendToAllPlayers(payload);
    }

    /** == 老 {@code sendToClient(Entity, MSG)}（追踪该实体的客户端，<b>不含</b>实体自己） */
    public static void sendToClient(Entity entity, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersTrackingEntity(entity, payload);
    }

    /** == 老 {@code TRACKING_ENTITY_AND_SELF}（自定义效果 HUD、施法者自身反馈必须走这个） */
    public static void sendToTrackingAndSelf(Entity entity, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    /** == 老 {@code NEAR}（感染转化后实体已 discard 的场合）。 */
    public static void sendToNear(ServerLevel level, double x, double y, double z, double radius,
                                  @Nullable CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersNear(level, null, x, y, z, radius, payload);
    }

    /** == 老 {@code sendToServer(MSG)} */
    public static void sendToServer(CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
    }
}
