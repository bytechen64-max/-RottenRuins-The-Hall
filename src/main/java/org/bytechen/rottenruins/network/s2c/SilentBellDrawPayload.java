package org.bytechen.rottenruins.network.s2c;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;

/**
 * 缄默之钟"抽中某个词条"的播报包：让客户端播一次指针旋转 + 符号停靠的动画。
 *
 * <p>wire（逐字节保持）：{@code writeByte(entryIndex)} → {@code writeByte(maskAfter)} →
 * {@code writeVarInt(spinTicks)} → {@code writeBoolean(owner)}。
 * {@code ByteBufCodecs.BYTE} 读回来是 {@code Byte}，这里用 {@code byteValue()} 落回 int 字段
 * （语义等价：原实现是 int → writeByte 截断 → readByte 符号扩展，两边都按同一截断走）。</p>
 */
public record SilentBellDrawPayload(int entryIndex, int maskAfter, int spinTicks, boolean owner)
        implements CustomPacketPayload {

    /** 默认转多久（tick）：60 = 3 秒，够看清减速停靠。 */
    public static final int DEFAULT_SPIN_TICKS = 60;

    public static final CustomPacketPayload.Type<SilentBellDrawPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "silent_bell_draw"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SilentBellDrawPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, payload) -> {
                        buf.writeByte(payload.entryIndex());
                        buf.writeByte(payload.maskAfter());
                        buf.writeVarInt(payload.spinTicks());
                        buf.writeBoolean(payload.owner());
                    },
                    buf -> new SilentBellDrawPayload(
                            buf.readByte(), buf.readByte(), buf.readVarInt(), buf.readBoolean()));

    public static void handle(SilentBellDrawPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> org.bytechen.rottenruins.client.network.CommonPacketHandlers
                .beginSilentBellDraw(payload.entryIndex(), payload.maskAfter(),
                        payload.spinTicks(), payload.owner()));
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
