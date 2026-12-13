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
 * S2C 自定义效果同步包 —— 把服务端权威的效果快照整体覆盖到客户端副本上。
 *
 * <p>和 {@link AnomalySyncPayload} 同一套做法：服务端序列化整个 CustomEffectHolder，
 * 客户端反序列化覆盖本地副本（那份副本只用于显示与倒计时，不做任何判定）。</p>
 *
 * <p>wire（逐字节保持）：{@code writeVarInt(entityId)} → {@code writeNbt(data)}。</p>
 */
public record CustomEffectSyncPayload(int entityId, CompoundTag data) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<CustomEffectSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "custom_effect_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CustomEffectSyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, CustomEffectSyncPayload::entityId,
                    ByteBufCodecs.COMPOUND_TAG, CustomEffectSyncPayload::data,
                    CustomEffectSyncPayload::new);

    public static void handle(CustomEffectSyncPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> org.bytechen.rottenruins.client.network.CommonPacketHandlers
                .applyCustomEffect(payload.entityId(), payload.data()));
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
