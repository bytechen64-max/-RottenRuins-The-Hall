package org.bytechen.rottenruins.network.c2s;

import net.minecraft.server.level.ServerPlayer;
import org.bytechen.rottenruins.network.NetworkHelper;
import org.bytechen.rottenruins.network.all.PacketActionRegistry;
import org.bytechen.rottenruins.network.all.UniversalPayload;
import org.bytechen.rottenruins.network.all.tools.UniversalPacketData;
import org.bytechen.rottenruins.overworld.registry.items.AnomalyLongGunItem;

public final class AnomalyLongGunFirePacket {
    private static final String ACTION = "rotten_ruins:anomaly_long_gun_fire";

    private AnomalyLongGunFirePacket() {}

    public static void send() {
        NetworkHelper.sendToServer(new UniversalPayload(ACTION, UniversalPacketData.ofNbt(new net.minecraft.nbt.CompoundTag())));
    }

    public static void register() {
        PacketActionRegistry.register(ACTION, (data, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) AnomalyLongGunItem.tryFire(player);
        });
    }
}
