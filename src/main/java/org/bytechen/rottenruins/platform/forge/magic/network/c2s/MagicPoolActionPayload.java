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
 * C2S：<b>魔法星图 GUI</b> 的槽位操作（1.21.1 payload 形态）。
 *
 * <h3>wire 与 1.20.1 等价</h3>
 * <p>1.20.1 走 {@code UniversalPacket(action="rotten_ruins:magic_pool_action", UniversalPacketData.ofNbt(tag))}；
 * 这里把「action 字符串」提升成 payload {@code Type}，包体仍是<b>同一个 CompoundTag</b>，
 * key 一个没改：{@code a}（动作码）、{@code p}（池槽）、{@code i}（背包槽）。
 * 老 {@code PacketActionRegistry} 的「按 action 分发」语义由 {@code playToServer} 的注册表承担。</p>
 *
 * <p>协议变更：线上不再有 action 字符串（改由 payload id 区分），包体字节 = {@code writeNbt(tag)}，与老一致。
 * 该变化已在 {@code port-notes/progress-platform.md} 的协议变更表里登记。</p>
 */
public record MagicPoolActionPayload(CompoundTag data) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<MagicPoolActionPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "magic_pool_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MagicPoolActionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.COMPOUND_TAG, MagicPoolActionPayload::data,
                    MagicPoolActionPayload::new);

    /** 服务端 handler：{@code playToServer} 保证只在服务端执行，{@code ctx.player()} 即发送者。 */
    public static void handle(MagicPoolActionPayload payload, IPayloadContext ctx) {
        if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sender) {
            MagicPoolActionPacket.handleRequest(sender, payload.data());
        }
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
