package org.bytechen.rottenruins.platform.forge.magic.network.c2s;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;

/**
 * C2S：<b>轮盘施法</b>的全部操作（1.21.1 payload 形态）。
 *
 * <h3>wire 与 1.20.1 等价</h3>
 * <p>1.20.1 走 {@code UniversalPacket("rotten_ruins:wheel_action", ofNbt(tag))}；
 * 现在 action 字符串变成 payload {@code Type}，包体仍是同一个 CompoundTag，
 * key 原样：{@code a}（动作码 0..4）、{@code pg}（页）、{@code ix}（扇区）、{@code slots}（int[] 映射表）。</p>
 *
 * <p>协议变更：线上不再出现 action 字符串；包体 {@code writeNbt(tag)} 字节与老实现相同。</p>
 */
public record WheelActionPayload(CompoundTag data) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<WheelActionPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "wheel_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WheelActionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.COMPOUND_TAG, WheelActionPayload::data,
                    WheelActionPayload::new);

    /** 服务端 handler（{@code playToServer}）。 */
    public static void handle(WheelActionPayload payload, IPayloadContext ctx) {
        if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sender) {
            WheelActionPacket.handleRequest(sender, payload.data());
        }
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
