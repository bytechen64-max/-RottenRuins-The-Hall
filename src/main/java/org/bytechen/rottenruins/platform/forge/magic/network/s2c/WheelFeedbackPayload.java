package org.bytechen.rottenruins.platform.forge.magic.network.s2c;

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
 * S2C：<b>轮盘手势的结果回执</b>（1.21.1 payload 形态）。
 *
 * <h3>wire 与 1.20.1 等价</h3>
 * <p>老包体是同一个 CompoundTag，key 原样：
 * {@code a}（动作）、{@code r}（{@code CastResult.name()}）、{@code pg}、{@code ix}、
 * {@code held}（蓄力 tick）、{@code charge}（0..1 float）。现只把 action 字符串换成 payload id。</p>
 *
 * <h3>客户端接线（需要 client owner 配合，1 行）</h3>
 * <p>1.20.1 的客户端入口是 {@code client/magic/WheelFeedbackHandler.registerClient()}
 * → {@code PacketActionRegistry.register(ACTION, ...)}。那个基础设施已随 UniversalPacket 一起退役，
 * 这里保留与 {@code PacketSyncCapability} 相同的注入点：
 * <b>{@code WheelFeedbackPayload.CLIENT_HANDLER = tag -> WheelFeedbackHandler.accept(tag);}</b>
 * （{@code WheelFeedbackHandler} 里把 {@code handleClient(CompoundTag)} 提升为 {@code public static} 即可）。
 * 在客户端初始化阶段赋值一次，与老的 {@code registerClient()} 等价。</p>
 */
public record WheelFeedbackPayload(CompoundTag data) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<WheelFeedbackPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "wheel_feedback"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WheelFeedbackPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.COMPOUND_TAG, WheelFeedbackPayload::data,
                    WheelFeedbackPayload::new);

    /**
     * 客户端处理器（客户端初始化阶段注入；专用服务端恒为 null）。
     * <p>回调参数刻意只给 {@link CompoundTag}，避免把 {@code client.*} 类型带到服务端类加载。</p>
     */
    @Nullable
    public static BiConsumer<CompoundTag, IPayloadContext> CLIENT_HANDLER = null;

    public static void handle(WheelFeedbackPayload payload, IPayloadContext ctx) {
        if (CLIENT_HANDLER != null) {
            CLIENT_HANDLER.accept(payload.data(), ctx);
        }
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
