package org.bytechen.rottenruins.network.s2c;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;

/**
 * 服务端→客户端：通知客户端打开难度选择界面。由首个玩家加入世界时服务端发送。
 *
 * <p>空载荷（触发包）：原实现的 encode/decode 都不写任何字节，这里用
 * {@link StreamCodec#unit(Object)} 表达同一语义 —— 线上 0 字节，触发时机不变。</p>
 */
public record S2COpenDifficultySelectPayload() implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<S2COpenDifficultySelectPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "s2c_open_difficulty_select"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2COpenDifficultySelectPayload> STREAM_CODEC =
            StreamCodec.unit(new S2COpenDifficultySelectPayload());

    public static void handle(S2COpenDifficultySelectPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(org.bytechen.rottenruins.client.network.CommonPacketHandlers::openDifficulty);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
