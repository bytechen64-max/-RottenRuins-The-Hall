package org.bytechen.rottenruins.event.impl;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.gameplay.story.StoryDirector;
import net.neoforged.fml.common.EventBusSubscriber;

/** A short opening scene, once per player/save, after the login packets have settled. */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class FirstJoinStoryHandler {
    private static final String DELAY = "rotten_ruins:opening_story_delay";

    private FirstJoinStoryHandler() {}

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        PersistentItemData.remove(player, DELAY);
        StoryDirector.cancel(player);
        StoryDirector.trigger(player, "login", StoryDirector.context(player));
    }

}
