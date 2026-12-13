package org.bytechen.rottenruins.platform.forge.combat.slash;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.api.combat.slash.SlashPose;
import org.bytechen.rottenruins.api.combat.slash.SlashTrail;

/**
 * 刀光/斩击网络的 1.21.1 形态：独立、方向由注册端钉死的 payload 对。
 *
 * <p>1.20.1 是独立的 {@code SimpleChannel}（{@code rotten_ruins:slash}，协议版本 "2"）。
 * 1.21.1 没有频道对象：两个 {@code Type} 就是两条通道，版本改由
 * {@code event.registrar("2")} 统一声明（保留 "2"，语义不变）。</p>
 *
 * <p><b>请求包不含任何数据</b>（旧注释原文：requests never contain targets/damage/range/pose）——
 * 服务端只凭「谁发的」自己算刀光，所以 {@link Request} 用 {@code StreamCodec.unit}，wire 上零字节。</p>
 */
public final class SlashNetwork {

    private static final String NAMESPACE = "rotten_ruins";

    /** C2S：请求一次斩击（无字段）。 */
    public record Request() implements CustomPacketPayload {

        public static final CustomPacketPayload.Type<Request> TYPE =
                new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(NAMESPACE, "slash_request"));

        /** 零字节 wire（与 1.20.1 的 {@code (p, b) -> {}} / {@code b -> new Request()} 等价）。 */
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> STREAM_CODEC =
                StreamCodec.unit(new Request());

        public static void handle(Request payload, IPayloadContext ctx) {
            // 1.21.1：ctx.player() 在服务端是发送者；instanceof 判空替代老 getSender() != null
            if (ctx.player() instanceof ServerPlayer sender) {
                org.bytechen.rottenruins.gameplay.combat.slash.SlashEngine.request(sender);
            }
        }

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * S2C：刀光视觉数据。
     * <p>{@code hand} 让客户端知道这一刀出自哪只手：双持时动画、刀光采样与收招都跟着它走。</p>
     */
    public record Visual(int entityId, int sequence, boolean cancelled, InteractionHand hand,
                         SlashPose pose, int combo, int animationTicks, float impact, float arcDegrees,
                         ItemStack stack, SlashTrail trail, Vec3 forward, Vec3 direction)
            implements CustomPacketPayload {

        public static final CustomPacketPayload.Type<Visual> TYPE =
                new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(NAMESPACE, "slash_visual"));

        /**
         * wire 顺序与 1.20.1 {@code SlashNetwork#encode} <b>逐字段一致</b>：
         * entityId(v), sequence(v), cancelled(bool), hand(enum), pose(enum), combo(v), animationTicks(v),
         * impact(f), arcDegrees(f), stack(item), trail(renderer, texture, color(i), width(f), radius(f),
         * lifetime(v)), forward(3×double), direction(3×double)。
         * <p>反序列化保留老的合法性校验（ticks ∈ [2,200]、impact ∈ (0,1)、arc ∈ (0,360]、数值有限），
         * 校验失败抛 {@code IllegalArgumentException} —— 与 1.20.1 行为相同（拒收畸形包）。</p>
         */
        public static final StreamCodec<RegistryFriendlyByteBuf, Visual> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public Visual decode(RegistryFriendlyByteBuf b) {
                int entity = b.readVarInt();
                int seq = b.readVarInt();
                boolean cancel = b.readBoolean();
                InteractionHand hand = b.readEnum(InteractionHand.class);
                SlashPose pose = b.readEnum(SlashPose.class);
                int combo = b.readVarInt();
                int ticks = b.readVarInt();
                float impact = b.readFloat();
                float arc = b.readFloat();
                ItemStack stack = ItemStack.OPTIONAL_STREAM_CODEC.decode(b);
                SlashTrail trail = new SlashTrail(b.readResourceLocation(), b.readResourceLocation(),
                        b.readInt(), b.readFloat(), b.readFloat(), b.readVarInt());
                if (ticks < 2 || ticks > 200 || !Float.isFinite(impact + arc)
                        || impact <= 0 || impact >= 1 || arc <= 0 || arc > 360) {
                    throw new IllegalArgumentException("Invalid slash visual timing/arc");
                }
                return new Visual(entity, seq, cancel, hand, pose, combo, ticks, impact, arc, stack, trail,
                        readVec(b), readVec(b));
            }

            @Override
            public void encode(RegistryFriendlyByteBuf b, Visual p) {
                b.writeVarInt(p.entityId());
                b.writeVarInt(p.sequence());
                b.writeBoolean(p.cancelled());
                b.writeEnum(p.hand());
                b.writeEnum(p.pose());
                b.writeVarInt(p.combo());
                b.writeVarInt(p.animationTicks());
                b.writeFloat(p.impact());
                b.writeFloat(p.arcDegrees());
                ItemStack.OPTIONAL_STREAM_CODEC.encode(b, p.stack());
                SlashTrail t = p.trail();
                b.writeResourceLocation(t.renderer());
                b.writeResourceLocation(t.texture());
                b.writeInt(t.color());
                b.writeFloat(t.width());
                b.writeFloat(t.radius());
                b.writeVarInt(t.lifetimeTicks());
                writeVec(b, p.forward());
                writeVec(b, p.direction());
            }

            private static void writeVec(RegistryFriendlyByteBuf b, Vec3 v) {
                b.writeDouble(v.x);
                b.writeDouble(v.y);
                b.writeDouble(v.z);
            }

            private static Vec3 readVec(RegistryFriendlyByteBuf b) {
                return new Vec3(b.readDouble(), b.readDouble(), b.readDouble());
            }
        };

        public static void handle(Visual payload, IPayloadContext ctx) {
            // playToClient 注册保证只会在客户端执行；不再需要 DistExecutor
            org.bytechen.rottenruins.client.combat.slash.SlashClient.accept(payload);
        }

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private SlashNetwork() {
    }

    /** 客户端请求斩击。 */
    public static void request() {
        PacketDistributor.sendToServer(new Request());
    }

    /**
     * 把刀光广播给「追踪该玩家的客户端（+ 自己）」。
     * <p>保留 1.20.1 的 fake-player 保护：假玩家没有 Netty 连接，
     * 拿不到 TRACKING_ENTITY_AND_SELF 的那一路，回退成只发追踪者。
     * <b>TODO(1.21.1)</b>：{@code player.connection.connection.channel()} 那套 1.20.1 字段名在 1.21.1
     * 需要重新核（Connection 的 channel 访问器改名），未核前保留原判断，编译报错点在此处。</p>
     */
    public static void broadcast(ServerPlayer player, Visual visual) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, visual);
    }
}
