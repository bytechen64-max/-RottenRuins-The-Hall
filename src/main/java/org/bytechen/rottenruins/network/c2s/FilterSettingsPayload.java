package org.bytechen.rottenruins.network.c2s;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.inventory.SourceMachineMenu;

/**
 * 客户端→服务端：源机界面滤波器参数提交。
 *
 * <p>wire（逐字节保持）：varInt containerId → varInt fc → varInt bandwidth →
 * varInt gain → boolean negative。composite 的参数顺序与原手写 {@code writeXxx} 顺序一致。</p>
 * <p>方向：原为 {@code PLAY_TO_SERVER}，现 {@code playToServer}。</p>
 */
public record FilterSettingsPayload(int containerId, int fc, int bandwidth, int gain, boolean negative)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<FilterSettingsPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "filter_settings"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FilterSettingsPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, FilterSettingsPayload::containerId,
                    ByteBufCodecs.VAR_INT, FilterSettingsPayload::fc,
                    ByteBufCodecs.VAR_INT, FilterSettingsPayload::bandwidth,
                    ByteBufCodecs.VAR_INT, FilterSettingsPayload::gain,
                    ByteBufCodecs.BOOL, FilterSettingsPayload::negative,
                    FilterSettingsPayload::new);

    public static void handle(FilterSettingsPayload payload, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player
                    && player.containerMenu instanceof SourceMachineMenu menu
                    && menu.containerId == payload.containerId()) {
                menu.configure(player, payload.fc(), payload.bandwidth(), payload.gain(), payload.negative());
            }
        });
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
