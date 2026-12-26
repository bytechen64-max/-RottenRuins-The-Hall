package org.bytechen.rottenruins.platform.forge;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.content.armor.CourtCrystalRingItem;
import org.bytechen.rottenruins.network.NetworkHelper;
import org.bytechen.rottenruins.network.all.UniversalPacket;
import org.bytechen.rottenruins.network.all.tools.UniversalPacketData;

/** Creative visual test for creatures without Curios slots. Never replaces their equipment. */
@Mod.EventBusSubscriber(modid = HallMod.MODID)
public final class CrystalRingTestHandler {
    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (!player.isCreative() || !player.isShiftKeyDown()
                || !(event.getItemStack().getItem() instanceof CourtCrystalRingItem)) return;
        if (!(event.getTarget() instanceof LivingEntity mob) || mob instanceof Player || !mob.isAlive()) return;
        if (!player.level().isClientSide) {
            var data = mob.getPersistentData();
            String key = CourtCrystalRingItem.MOB_MARKER;
            boolean equipped = !data.getBoolean(key);
            if (equipped) data.putBoolean(key, true);
            else data.remove(key);
            NetworkHelper.NETWORK.send(PacketDistributor.TRACKING_ENTITY.with(() -> mob), packet(mob, equipped));
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void startTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof LivingEntity mob
                && mob.getPersistentData().getBoolean(CourtCrystalRingItem.MOB_MARKER)) {
            NetworkHelper.sendToPlayer(viewer, packet(mob, true));
        }
    }

    private static UniversalPacket packet(LivingEntity mob, boolean equipped) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("id", mob.getId());
        tag.putUUID("uuid", mob.getUUID());
        tag.putBoolean("equipped", equipped);
        return new UniversalPacket(CourtCrystalRingItem.MOB_MARKER, UniversalPacketData.ofNbt(tag));
    }
}
