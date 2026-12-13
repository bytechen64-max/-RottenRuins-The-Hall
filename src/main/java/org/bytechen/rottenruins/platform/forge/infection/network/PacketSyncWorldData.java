package org.bytechen.rottenruins.platform.forge.infection.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

/**
 * S2C 世界数据同步包 —— 1.21.1 payload 化（类名保留）。
 *
 * <p>wire 格式与 1.20.1 <b>逐字节一致</b>：</p>
 * <pre>
 * writeResourceLocation(dimension)  → ResourceLocation.STREAM_CODEC
 * writeResourceLocation(worldDataId) → ResourceLocation.STREAM_CODEC
 * writeNbt(data)                     → ByteBufCodecs.COMPOUND_TAG
 * </pre>
 *
 * <p>面向维度级数据（{@code AbstractWorldData#markSyncDirty → sendToAllClients}），
 * 与 {@link PacketSyncCapability} 对等但作用域不同。</p>
 */
public class PacketSyncWorldData implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PacketSyncWorldData> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "world_data_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PacketSyncWorldData> STREAM_CODEC =
            StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC, PacketSyncWorldData::getDimension,
                    ResourceLocation.STREAM_CODEC, PacketSyncWorldData::getWorldDataId,
                    ByteBufCodecs.COMPOUND_TAG, PacketSyncWorldData::getData,
                    PacketSyncWorldData::new);

    private final ResourceLocation dimension;
    private final ResourceLocation worldDataId;
    private final CompoundTag data;

    /** 客户端处理器（客户端 setup 注入）；专用服务端为 null。 */
    @Nullable
    public static BiConsumer<PacketSyncWorldData, IPayloadContext> CLIENT_HANDLER = null;

    public PacketSyncWorldData(ResourceLocation dimension, ResourceLocation worldDataId, CompoundTag data) {
        this.dimension = dimension;
        this.worldDataId = worldDataId;
        this.data = data;
    }

    public ResourceLocation getDimension() {
        return dimension;
    }

    public ResourceLocation getWorldDataId() {
        return worldDataId;
    }

    public CompoundTag getData() {
        return data;
    }

    public static void handle(PacketSyncWorldData payload, IPayloadContext ctx) {
        if (CLIENT_HANDLER != null) {
            CLIENT_HANDLER.accept(payload, ctx);
        }
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
