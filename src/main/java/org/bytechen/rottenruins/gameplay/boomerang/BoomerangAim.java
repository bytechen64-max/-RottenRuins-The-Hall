package org.bytechen.rottenruins.gameplay.boomerang;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class BoomerangAim {
    private static final float TURN_THRESHOLD = 4.0F;
    private static final Map<UUID, ViewSample> VIEWS = new HashMap<>();

    private BoomerangAim() {}

    public static void sample(Player player) {
        long tick = player.level().getGameTime();
        float yaw = player.getYRot();
        ViewSample last = VIEWS.get(player.getUUID());
        float previousYaw = last != null && last.tick() == tick - 1 ? last.yaw() : yaw;
        VIEWS.put(player.getUUID(), new ViewSample(tick, yaw, previousYaw));
    }

    public static int turnAtThrow(Player player) {
        ViewSample last = VIEWS.get(player.getUUID());
        if (last == null || last.tick() < player.level().getGameTime() - 1) return 0;

        // Include the prior tick so a rotation received just before a tick boundary still counts.
        float turn = Mth.wrapDegrees(last.yaw() - last.previousYaw())
                + Mth.wrapDegrees(player.getYRot() - last.yaw());
        if (Math.abs(turn) <= TURN_THRESHOLD) return 0;
        return turn > 0 ? 1 : -1;
    }

    public static void clear(UUID playerId) {
        VIEWS.remove(playerId);
    }

    public static void clearAll() {
        VIEWS.clear();
    }

    private record ViewSample(long tick, float yaw, float previousYaw) {}
}
