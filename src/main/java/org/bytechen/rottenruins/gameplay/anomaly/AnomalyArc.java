package org.bytechen.rottenruins.gameplay.anomaly;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;

public final class AnomalyArc {
    private static final Map<UUID, Float> SHIELDS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAYERS = new ConcurrentHashMap<>();

    private AnomalyArc() {
    }

    public static void grant(LivingEntity entity, int layers) {
        if (entity == null || layers <= 0) {
            return;
        }
        LAYERS.merge(entity.getUUID(), layers, Integer::sum);
        SHIELDS.merge(entity.getUUID(), entity.getMaxHealth() * 0.4F * layers, Float::sum);
    }

    public static int layers(LivingEntity entity) {
        return entity == null ? 0 : LAYERS.getOrDefault(entity.getUUID(), 0);
    }

    public static float shield(LivingEntity entity) {
        return entity == null ? 0.0F : SHIELDS.getOrDefault(entity.getUUID(), 0.0F);
    }

    public static float absorbAnomaly(LivingEntity entity, float damage) {
        if (entity == null || damage <= 0.0F) {
            return 0.0F;
        }
        UUID id = entity.getUUID();
        float current = SHIELDS.getOrDefault(id, 0.0F);
        if (current <= 0.0F) {
            return damage;
        }
        float remaining = current - damage;
        if (remaining <= 0.0F) {
            SHIELDS.remove(id);
            LAYERS.remove(id);
            return -remaining;
        }
        SHIELDS.put(id, remaining);
        float layerSize = entity.getMaxHealth() * 0.4F;
        if (layerSize > 0.0F) {
            LAYERS.put(id, Math.max(1, (int) Math.ceil(remaining / layerSize)));
        }
        return 0.0F;
    }

    public static float reduceNormal(LivingEntity entity, float damage) {
        if (entity == null || damage <= 0.0F) {
            return damage;
        }
        return shield(entity) > 0.0F ? damage * 0.2F : damage;
    }

    public static void clear(LivingEntity entity) {
        if (entity == null) {
            return;
        }
        SHIELDS.remove(entity.getUUID());
        LAYERS.remove(entity.getUUID());
    }
}
