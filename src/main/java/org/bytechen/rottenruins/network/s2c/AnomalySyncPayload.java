package org.bytechen.rottenruins.network.s2c;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;

/**
 * S2C 异常数据同步包 —— 将实体的异常进度同步到客户端；客户端收到后直接覆盖本地 capability 数据。
 *
 * <p>wire（逐字节保持）：{@code writeInt(entityId)} → {@code writeNbt(anomalyData)}。</p>
 * <p>方向：原 5 参注册但 handler 只处理 PLAY_TO_CLIENT → 现 {@code playToClient}。</p>
 */
public record AnomalySyncPayload(int entityId, CompoundTag anomalyData) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<AnomalySyncPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "anomaly_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AnomalySyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, AnomalySyncPayload::entityId,
                    ByteBufCodecs.COMPOUND_TAG, AnomalySyncPayload::anomalyData,
                    AnomalySyncPayload::new);

    public static void handle(AnomalySyncPayload payload, IPayloadContext ctx) {
        // playToClient 注册 ⇒ 只会在客户端执行；方法体惰性解析，专用服务端不会加载客户端类。
        ctx.enqueueWork(() -> org.bytechen.rottenruins.client.network.CommonPacketHandlers
                .applyAnomaly(payload.entityId(), payload.anomalyData()));
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
