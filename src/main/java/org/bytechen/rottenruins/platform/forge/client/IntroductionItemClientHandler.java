package org.bytechen.rottenruins.platform.forge.client;

import net.minecraft.world.InteractionResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.client.gui.markdown.MarkdownScreen;
import org.bytechen.rottenruins.overworld.registry.RegisterItem;

/** Opens the introduction document for the local player using the item. */
@Mod.EventBusSubscriber(modid = HallMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class IntroductionItemClientHandler {
    private IntroductionItemClientHandler() {}

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!event.getEntity().isLocalPlayer() || !event.getItemStack().is(RegisterItem.INTRODUCTION.get())) {
            return;
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        MarkdownScreen.open(RegisterItem.INTRODUCTION.getId());
    }
}
