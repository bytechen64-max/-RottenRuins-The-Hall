package org.bytechen.rottenruins.platform.forge.infection.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

/**
 * S2C 全局难度同步包 —— 1.21.1 payload 化（类名保留）。
 *
 * <p>wire 与 1.20.1 一致：单个 {@code ResourceLocation}。只有一个全局值，
 * 不需要维度/实体限定，因此比 {@link PacketSyncWorldData} 更简单；每次难度变更发一次。</p>
 */
public class PacketSyncDifficulty implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PacketSyncDifficulty> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "difficulty_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PacketSyncDifficulty> STREAM_CODEC =
            StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC, PacketSyncDifficulty::getDifficulty,
                    PacketSyncDifficulty::new);

    private final ResourceLocation difficulty;

    /** 客户端处理器（客户端 setup 注入）；专用服务端为 null。 */
    @Nullable
    public static BiConsumer<PacketSyncDifficulty, IPayloadContext> CLIENT_HANDLER = null;

    public PacketSyncDifficulty(ResourceLocation difficulty) {
        this.difficulty = difficulty;
    }

    public ResourceLocation getDifficulty() {
        return difficulty;
    }

    public static void handle(PacketSyncDifficulty payload, IPayloadContext ctx) {
        if (CLIENT_HANDLER != null) {
            CLIENT_HANDLER.accept(payload, ctx);
        }
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
