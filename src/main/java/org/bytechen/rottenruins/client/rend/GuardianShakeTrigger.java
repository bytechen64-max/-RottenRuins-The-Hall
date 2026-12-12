package org.bytechen.rottenruins.client.rend;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.ecological.HeavyCrystalGuardianEntity;

public final class GuardianShakeTrigger {
    private GuardianShakeTrigger() {
    }

    public static void onSkill3(HeavyCrystalGuardianEntity guardian) {
        Player player = Minecraft.getInstance().player;
        if (player == null || guardian.level() != player.level()) {
            return;
        }
        double distance = player.distanceTo(guardian);
        if (distance > 30.0d) {
            return;
        }
        ScreenShake.impact((float) (0.15d + 0.85d * (1.0d - distance / 30.0d)));
    }
}
