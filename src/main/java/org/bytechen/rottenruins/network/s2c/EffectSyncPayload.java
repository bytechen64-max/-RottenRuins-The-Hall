package org.bytechen.rottenruins.network.s2c;

import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;

import java.util.UUID;

/**
 * 客户端特效同步包，由服务端发送，触发客户端渲染器创建或更新特效。
 *
 * <p>wire（逐字节保持）：{@code writeUtf(typeId)} → {@code writeUUID(instanceId)} → {@code writeNbt(data)}。
 * {@code UUIDUtil.STREAM_CODEC} 与 {@code FriendlyByteBuf#writeUUID} 同为
 * "long msb + long lsb"，序列化完全一致。</p>
 * <p>方向：原 5 参注册但 handler 只处理 PLAY_TO_CLIENT → 现 {@code playToClient}。</p>
 */
public record EffectSyncPayload(String typeId, UUID instanceId, CompoundTag data)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<EffectSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "effect_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EffectSyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, EffectSyncPayload::typeId,
                    UUIDUtil.STREAM_CODEC, EffectSyncPayload::instanceId,
                    ByteBufCodecs.COMPOUND_TAG, EffectSyncPayload::data,
                    EffectSyncPayload::new);

    public static void handle(EffectSyncPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> org.bytechen.rottenruins.client.network.CommonPacketHandlers
                .applyEffect(payload.typeId(), payload.instanceId(), payload.data()));
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
