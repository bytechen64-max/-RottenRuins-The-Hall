package org.bytechen.rottenruins.network.c2s;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.bytechen.rottenruins.network.NetworkHelper;
import org.bytechen.rottenruins.network.all.PacketActionRegistry;
import org.bytechen.rottenruins.network.all.UniversalPacket;
import org.bytechen.rottenruins.network.all.tools.UniversalPacketData;
import org.bytechen.rottenruins.overworld.registry.items.AnomalyLongGunItem;

/**
 * 客户端 → 服务端：请求发射一发异常弹丸。
 *
 * <p>与虚空剑同一条链路（{@code UniversalPacket} + {@code PacketActionRegistry}），
 * 因此不用动 {@code NetworkHelper.register()} 里的包序号。客户端只发"我按了左键"，
 * 服务端自己读主手、弹槽、冷却后再决定打不打。</p>
 */
public final class AnomalyLongGunFirePacket {

    /** action 名：modid + 功能名。 */
    public static final String ACTION = "rotten_ruins:anomaly_long_gun_fire";

    private AnomalyLongGunFirePacket() {}

    /** 发送端（客户端）。 */
    public static void send() {
        NetworkHelper.sendToServer(new UniversalPacket(ACTION, UniversalPacketData.ofNbt(new CompoundTag())));
    }

    /** 在 {@code NetworkHelper.register()}（两端都会执行）里调用。 */
    public static void register() {
        PacketActionRegistry.register(ACTION, (data, ctx) -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;
            AnomalyLongGunItem.tryFire(player);
        });
    }
}
