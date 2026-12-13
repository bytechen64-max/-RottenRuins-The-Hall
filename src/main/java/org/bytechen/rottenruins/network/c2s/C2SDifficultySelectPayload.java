package org.bytechen.rottenruins.network.c2s;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.difficulty.DifficultySelectHandler;

/**
 * 客户端→服务端：玩家在难度选择界面点击选择后发送。携带玩家选择的难度 ResourceLocation。
 *
 * <p>wire：{@code writeResourceLocation(difficulty)}，字段顺序不变。</p>
 * <p>方向：1.20.1 是 5 参注册（不限方向）+ handler 内取发送者，实际只有 C2S；
 * 1.21.1 用 {@code playToServer} 把这条意图钉死在编译期。</p>
 */
public record C2SDifficultySelectPayload(ResourceLocation difficulty) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<C2SDifficultySelectPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "c2s_difficulty_select"));

    public static final StreamCodec<RegistryFriendlyByteBuf, C2SDifficultySelectPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC, C2SDifficultySelectPayload::difficulty,
                    C2SDifficultySelectPayload::new);

    public static void handle(C2SDifficultySelectPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                DifficultySelectHandler.handleDifficultySelection(player, payload.difficulty());
            }
        });
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
