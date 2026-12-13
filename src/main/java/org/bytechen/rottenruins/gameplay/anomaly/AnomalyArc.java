package org.bytechen.rottenruins.gameplay.anomaly;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.LivingEntity;

/**
 * 异常弧护盾：每层 = 最大生命 40%，只有异常(损伤)伤害能削减护盾；
 * 普通伤害不碰护盾，只按 20% 结算到血量。
 */
public final class AnomalyArc {
    private static final float LAYER_RATIO = 0.4F;
    private static final float NORMAL_DAMAGE_RATIO = 0.2F;
    private static final Map<UUID, Float> SHIELDS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAYERS = new ConcurrentHashMap<>();

    private AnomalyArc() {
    }

    public static void grant(LivingEntity entity, int layers) {
        if (entity == null || layers <= 0) {
            return;
        }
        LAYERS.merge(entity.getUUID(), layers, Integer::sum);
        SHIELDS.merge(entity.getUUID(), entity.getMaxHealth() * LAYER_RATIO * layers, Float::sum);
    }

    public static int layers(LivingEntity entity) {
        return entity == null ? 0 : LAYERS.getOrDefault(entity.getUUID(), 0);
    }

    public static float shield(LivingEntity entity) {
        return entity == null ? 0.0F : SHIELDS.getOrDefault(entity.getUUID(), 0.0F);
    }

    /**
     * 异常伤害打护盾，返回未能被护盾吸收的部分（要作用到血量上）。
     */
    public static float absorbAnomaly(LivingEntity entity, float damage) {
        if (entity == null || damage <= 0.0F) {
            return 0.0F;
        }
        UUID id = entity.getUUID();
        float current = SHIELDS.getOrDefault(id, 0.0F);
        if (current <= 0.0F) {
            return damage;
        }
        float left = current - damage;
        if (left <= 0.0F) {
            int layersLeft = Math.max(0, LAYERS.getOrDefault(id, 1) - 1);
            if (layersLeft <= 0) {
                SHIELDS.remove(id);
                LAYERS.remove(id);
            } else {
                LAYERS.put(id, layersLeft);
                SHIELDS.put(id, entity.getMaxHealth() * LAYER_RATIO * layersLeft);
            }
            return 0.0F;
        }
        SHIELDS.put(id, left);
        return 0.0F;
    }

    /**
     * 普通伤害不需要动护盾，只按 20% 结算。
     */
    public static float reduceNormal(LivingEntity entity, float damage) {
        if (entity == null || damage <= 0.0F) {
            return damage;
        }
        return shield(entity) > 0.0F ? damage * NORMAL_DAMAGE_RATIO : damage;
    }

    public static void clear(LivingEntity entity) {
        if (entity == null) {
            return;
        }
        SHIELDS.remove(entity.getUUID());
        LAYERS.remove(entity.getUUID());
    }
}
