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
 * S2C 附件数据同步包 —— <b>1.21.1 payload 化</b>（类名保留，便于调用点迁移）。
 *
 * <h3>wire 格式：与 1.20.1 逐字节一致</h3>
 * <pre>
 * writeInt(entityId)              → ByteBufCodecs.INT          （不是 VAR_INT，老实现用的 writeInt）
 * writeResourceLocation(capId)    → ResourceLocation.STREAM_CODEC
 * writeNbt(syncData)              → ByteBufCodecs.COMPOUND_TAG
 * </pre>
 *
 * <h3>变化的地方（协议外壳，非字段）</h3>
 * <ul>
 *   <li>删 {@code encode/decode/handle(Supplier<NetworkEvent.Context>)}：手写编解码已并入 {@link #STREAM_CODEC}；</li>
 *   <li>{@code CLIENT_HANDLER} 的回调参数从 {@code NetworkEvent.Context} 换成 {@code IPayloadContext}
 *       （{@code setPacketHandled(true)} 已无对应物，1.21 默认已处理）；</li>
 *   <li>payload 的 {@code Type} 取代了老 {@code packetId++} 序号 —— <b>线路上多了一段 payload id</b>，
 *       这是 1.21.1 框架层固有变化，已单列进 port-notes 协议变更表。</li>
 * </ul>
 */
public class PacketSyncCapability implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PacketSyncCapability> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "capability_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PacketSyncCapability> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, PacketSyncCapability::getEntityId,
                    ResourceLocation.STREAM_CODEC, PacketSyncCapability::getCapabilityId,
                    ByteBufCodecs.COMPOUND_TAG, PacketSyncCapability::getSyncData,
                    PacketSyncCapability::new);

    private final int entityId;
    private final ResourceLocation capabilityId;
    private final CompoundTag syncData;

    /** 客户端处理器（客户端 setup 阶段注入）。专用服务端上为 null，{@link #handle} 安全跳过。 */
    @Nullable
    public static BiConsumer<PacketSyncCapability, IPayloadContext> CLIENT_HANDLER = null;

    public PacketSyncCapability(int entityId, ResourceLocation capabilityId, CompoundTag syncData) {
        this.entityId = entityId;
        this.capabilityId = capabilityId;
        this.syncData = syncData;
    }

    public int getEntityId() {
        return entityId;
    }

    public ResourceLocation getCapabilityId() {
        return capabilityId;
    }

    public CompoundTag getSyncData() {
        return syncData;
    }

    /** 1.21.1 payload handler：{@code playToClient} 注册保证只在客户端执行。 */
    public static void handle(PacketSyncCapability payload, IPayloadContext ctx) {
        if (CLIENT_HANDLER != null) {
            CLIENT_HANDLER.accept(payload, ctx);
        }
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
