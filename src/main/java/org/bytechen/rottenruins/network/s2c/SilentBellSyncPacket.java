package org.bytechen.rottenruins.network.s2c;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 缄默之钟状态同步（服务端 → 客户端）：激活掩码、响数、保底计数。
 *
 * <p>客户端只用它来决定 HUD 显示哪张 {@code 0.png~8.png}，以及抽取界面里符号的明暗；
 * 任何判定都在服务端。</p>
 *
 * <p>这里刻意写全限定名 {@code net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn}：
 * 架构检查靠这个字面形式识别"客户端守卫"，换成 import 后的短名会被判定成未守卫的客户端引用。</p>
 */
public class SilentBellSyncPacket {

    private final int mask;
    private final int rings;
    private final int pity;
    private final int lastActivated;

    public SilentBellSyncPacket(int mask, int rings, int pity, int lastActivated) {
        this.mask = mask;
        this.rings = rings;
        this.pity = pity;
        this.lastActivated = lastActivated;
    }

    public static void encode(SilentBellSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.mask);
        buf.writeVarInt(msg.rings);
        buf.writeVarInt(msg.pity);
        buf.writeByte(msg.lastActivated);
    }

    public static SilentBellSyncPacket decode(FriendlyByteBuf buf) {
        return new SilentBellSyncPacket(buf.readByte(), buf.readVarInt(), buf.readVarInt(), buf.readByte());
    }

    public static void handle(SilentBellSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        if (context.getDirection() != NetworkDirection.PLAY_TO_CLIENT) {
            context.setPacketHandled(true);
            return;
        }
        context.enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> org.bytechen.rottenruins.client.network.CommonPacketHandlers.applySilentBell(
                        msg.mask, msg.rings, msg.pity, msg.lastActivated)));
        context.setPacketHandled(true);
    }
}
