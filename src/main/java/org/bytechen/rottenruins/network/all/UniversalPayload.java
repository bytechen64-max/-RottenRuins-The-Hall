package org.bytechen.rottenruins.network.all;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.network.all.tools.UniversalPacketData;

/**
 * 通用载荷（替代 1.20.1 的 1.20.1 的通用包类）。
 *
 * <p>wire 格式**完全不变**：{@code writeUtf(action)} → {@code writeEnum(data.type)} → data 本体。
 * 这一个 payload 承载了本项目所有"按 action 字符串分发"的消息
 * （heart_lose / blood_burst / meat_burst / fleshbed_dust_burst / olympiad_impact /
 * void_sword_strike / potential_craft_fill / story_text / wheel_action / wheel_feedback …），
 * 由 {@link PacketActionRegistry} 按 action 派发。</p>
 *
 * <p>方向：{@code playBidirectional} —— 1.20.1 里它是 5 参注册（不限方向），
 * C2S（施法、JEI 填充、斩杀）与 S2C（粒子、剧情文本、轮盘反馈）都走这一条。</p>
 */
public record UniversalPayload(String action, UniversalPacketData<?> data) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<UniversalPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "universal"));

    public static final StreamCodec<RegistryFriendlyByteBuf, UniversalPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public UniversalPayload decode(RegistryFriendlyByteBuf buf) {
                    return new UniversalPayload(buf.readUtf(), UniversalPacketData.read(buf));
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, UniversalPayload payload) {
                    buf.writeUtf(payload.action());
                    payload.data().write(buf);
                }
            };

    /** 便捷构造：NBT 载荷（占绝大多数 action）。 */
    public static UniversalPayload nbt(String action, net.minecraft.nbt.CompoundTag tag) {
        return new UniversalPayload(action, UniversalPacketData.ofNbt(tag));
    }

    /** 便捷构造：int 载荷（meat_burst 之类）。 */
    public static UniversalPayload ofInt(String action, int value) {
        return new UniversalPayload(action, UniversalPacketData.ofInt(value));
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
