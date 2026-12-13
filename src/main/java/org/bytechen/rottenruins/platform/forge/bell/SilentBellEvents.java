package org.bytechen.rottenruins.platform.forge.bell;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * 缄默之钟的生命周期钩子：登录时按难度补种子并同步快照，换维度后重新同步。
 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class SilentBellEvents {

    private SilentBellEvents() {
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SilentBellService.ensureSeeded(player);
            SilentBellService.sync(player);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SilentBellService.ensureSeeded(player);
            SilentBellService.sync(player);
        }
    }
}
