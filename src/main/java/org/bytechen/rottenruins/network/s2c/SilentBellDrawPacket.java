package org.bytechen.rottenruins.network.s2c;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 缄默之钟"抽中某个词条"的播报包：让客户端播一次指针旋转 + 符号停靠的动画。
 *
 * <p>掩码也一起带上，动画结束时客户端才能把那张符号切成激活贴图（否则要等下一次
 * {@link SilentBellSyncPacket} 才更新，视觉上会晚一拍）。</p>
 */
public class SilentBellDrawPacket {

    /** 默认转多久（tick）：60 = 3 秒，够看清减速停靠。 */
    public static final int DEFAULT_SPIN_TICKS = 60;

    private final int entryIndex;
    private final int maskAfter;
    private final int spinTicks;
    /** true = ???"??????"??????????false = ?????????? */
    private final boolean owner;

    public SilentBellDrawPacket(int entryIndex, int maskAfter, int spinTicks, boolean owner) {
        this.entryIndex = entryIndex;
        this.maskAfter = maskAfter;
        this.spinTicks = spinTicks;
        this.owner = owner;
    }

    public static void encode(SilentBellDrawPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.entryIndex);
        buf.writeByte(msg.maskAfter);
        buf.writeVarInt(msg.spinTicks);
        buf.writeBoolean(msg.owner);
    }

    public static SilentBellDrawPacket decode(FriendlyByteBuf buf) {
        return new SilentBellDrawPacket(buf.readByte(), buf.readByte(), buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(SilentBellDrawPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        if (context.getDirection() != NetworkDirection.PLAY_TO_CLIENT) {
            context.setPacketHandled(true);
            return;
        }
        context.enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> org.bytechen.rottenruins.client.network.CommonPacketHandlers.beginSilentBellDraw(
                        msg.entryIndex, msg.maskAfter, msg.spinTicks, msg.owner)));
        context.setPacketHandled(true);
    }
}
