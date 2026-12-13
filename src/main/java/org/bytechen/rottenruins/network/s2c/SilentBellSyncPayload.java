package org.bytechen.rottenruins.network.s2c;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;

/**
 * 缄默之钟状态同步（服务端→客户端）：激活掩码、响数、保底计数、上次激活项。
 *
 * <p>客户端只用它决定 HUD 显示哪张 0.png~8.png，以及抽取界面里符号的明暗；任何判定都在服务端。</p>
 *
 * <p>wire（逐字节保持）：{@code writeByte(mask)} → {@code writeVarInt(rings)} →
 * {@code writeVarInt(pity)} → {@code writeByte(lastActivated)}。</p>
 */
public record SilentBellSyncPayload(int mask, int rings, int pity, int lastActivated)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SilentBellSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "silent_bell_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SilentBellSyncPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeByte(payload.mask());
                        buf.writeVarInt(payload.rings());
                        buf.writeVarInt(payload.pity());
                        buf.writeByte(payload.lastActivated());
                    },
                    buf -> new SilentBellSyncPayload(
                            buf.readByte(), buf.readVarInt(), buf.readVarInt(), buf.readByte()));

    public static void handle(SilentBellSyncPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> org.bytechen.rottenruins.client.network.CommonPacketHandlers
                .applySilentBell(payload.mask(), payload.rings(), payload.pity(), payload.lastActivated()));
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
