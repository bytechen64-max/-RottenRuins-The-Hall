package org.bytechen.rottenruins.network.c2s;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;

/**
 * 客户端→服务端：动画关键帧触发（"某个骨骼时间轴走到 key"）。
 *
 * <p>wire（逐字节保持）：{@code writeInt(entityId)} → {@code writeUtf(key)}。</p>
 * <p>方向：1.20.1 是 5 参注册，但 handler 取发送者 → 实际只有 C2S；
 * 1.21.1 钉成 {@code playToServer}。</p>
 */
public record PacketSyncKeyframePayload(int entityId, String key) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PacketSyncKeyframePayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "sync_keyframe"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PacketSyncKeyframePayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, PacketSyncKeyframePayload::entityId,
                    ByteBufCodecs.STRING_UTF8, PacketSyncKeyframePayload::key,
                    PacketSyncKeyframePayload::new);

    public static void handle(PacketSyncKeyframePayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            Entity entity = player.level().getEntity(payload.entityId());
            // 核心适配逻辑：只要实现了接口就调用
            if (entity instanceof IKeyframeHandler handler) {
                handler.onKeyframeTrigger(payload.key());
            }
        });
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
