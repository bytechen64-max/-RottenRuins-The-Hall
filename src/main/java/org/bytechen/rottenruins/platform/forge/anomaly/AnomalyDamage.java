package org.bytechen.rottenruins.platform.forge.anomaly;

import org.bytechen.rottenruins.utils.entity.HealthAccess;

import net.minecraft.nbt.CompoundTag;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyArc;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;

/** 异常损伤：酸 / 热 / 冷 / 塌缩。值域 0~10，满 10 爆发。 */
public final class AnomalyDamage {

    public static final int MAX = 10;
    public static final int TICK_INTERVAL = 20;
    public static final int ADD_COOLDOWN = 60;
    public static final String TAG_ROOT = "rotten_ruins.anomaly";

    private AnomalyDamage() {
    }

    private static CompoundTag root(LivingEntity entity) {
        CompoundTag data = entity.getPersistentData();
        if (!data.contains(TAG_ROOT)) {
            data.put(TAG_ROOT, new CompoundTag());
        }
        return data.getCompound(TAG_ROOT);
    }

    public static int get(LivingEntity entity, AnomalyType type) {
        return root(entity).getInt(type.getId());
    }

    public static boolean hasAny(LivingEntity entity) {
        CompoundTag tag = root(entity);
        for (AnomalyType type : AnomalyType.values()) {
            if (tag.getInt(type.getId()) > 0) {
                return true;
            }
        }
        return false;
    }

    /** 体型上限：小 1 / 中 2 / 大 4 种损伤同时存在。 */
    public static int slotCap(LivingEntity entity) {
        float size = Math.max(entity.getBbWidth(), entity.getBbHeight());
        if (size >= 2.5F) {
            return 4;
        }
        if (size >= 1.2F) {
            return 2;
        }
        return 1;
    }

    public static boolean add(LivingEntity entity, AnomalyType type, int amount) {
        if (entity.level().isClientSide() || amount <= 0) {
            return false;
        }
        CompoundTag tag = root(entity);
        long now = entity.level().getGameTime();
        if (tag.getLong(type.getId() + "_next") > now) {
            return false;
        }
        int active = 0;
        for (AnomalyType other : AnomalyType.values()) {
            if (tag.getInt(other.getId()) > 0) {
                active++;
            }
        }
        int current = tag.getInt(type.getId());
        if (current <= 0 && active >= slotCap(entity)) {
            return false;
        }
        int value = Math.min(MAX, current + amount);
        tag.putInt(type.getId(), value);
        tag.putLong(type.getId() + "_next", now + ADD_COOLDOWN);
        if (value >= MAX) {
            burst(entity, type);
            tag.putInt(type.getId(), 0);
            tag.putLong(type.getId() + "_burst", now + 200);
        }
        return true;
    }

    private static void burst(LivingEntity entity, AnomalyType type) {
        float max = entity.getMaxHealth();
        switch (type) {
            case COLD -> {
                trueDamage(entity, max * 0.20F);
                entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 2));
                entity.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 200, 2));
                entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
            }
            case HEAT -> {
                trueDamage(entity, max * 0.20F);
                entity.setSecondsOnFire(5);
                entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            }
            case ACID -> {
                trueDamage(entity, max * 0.175F);
                entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 240, 2));
                entity.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 240, 3));
            }
            case COLLAPSE -> {
                trueDamage(entity, max * 0.10F);
                entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0));
                root(entity).putLong("collapse_noheal", entity.level().getGameTime() + 100);
            }
        }
        if (entity.level() instanceof ServerLevel server) {
            server.playSound(null, entity.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.2F, 0.7F);
        }
    }

    /** 真伤统一走特殊伤害类型（有击杀归属、正常掉落）。 */
    public static void trueDamage(LivingEntity entity, float amount) {
        if (!HealthAccess.onServerThread(entity) || !Float.isFinite(amount) || amount <= 0.0F
                || entity.isRemoved() || entity.dead) {
            return;
        }
        if (org.bytechen.rottenruins.gameplay.anomaly.AnomalyArc.shield(entity) > 0.0F) {
            if (org.bytechen.rottenruins.gameplay.anomaly.AnomalyArc.absorbAnomaly(entity, amount) <= 0.0F) {
                return;
            }
        }
        entity.invulnerableTime = 0;
        float before = HealthAccess.read(entity);
        if (!Float.isFinite(before)) return;
        HealthAccess.writeUsingSetter(entity, Math.max(0.0F, before - amount));
        HealthAccess.kill(entity, entity.damageSources().magic());
    }

    /** 每 20 tick 的常态效果。 */
    public static void tick(LivingEntity entity) {
        if (entity.level().isClientSide()) {
            return;
        }
        CompoundTag tag = root(entity);
        float max = entity.getMaxHealth();
        if (tag.getInt(AnomalyType.HEAT.getId()) > 0) {
            trueDamage(entity, Math.max(0.5F, max * 0.0025F));
            if (entity.getRemainingFireTicks() <= 0) {
                entity.setSecondsOnFire(2);
            }
        }
        if (tag.getInt(AnomalyType.COLD.getId()) > 0) {
            trueDamage(entity, Math.max(1.0F, max * 0.002F));
            entity.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 40, 0, false, false));
            if (entity.isInWaterRainOrBubble()) {
                entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, false, false));
            }
        }
        if (tag.getInt(AnomalyType.ACID.getId()) > 0) {
            trueDamage(entity, Math.max(0.5F, max * 0.0015F));
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, false, false));
            corrodeArmor(entity);
        }
        if (tag.getInt(AnomalyType.COLLAPSE.getId()) > 0) {
            long next = tag.getLong("collapse_next");
            long now = entity.level().getGameTime();
            if (now >= next) {
                trueDamage(entity, Math.max(1.5F, max * 0.025F));
                tag.putLong("collapse_next", now + 600);
            }
        }
        // 冷损伤在雨中/水中加倍（额外一点）
        if (entity.isInWaterRainOrBubble() && tag.getInt(AnomalyType.COLD.getId()) > 0) {
            trueDamage(entity, 0.5F);
        }
    }

    /** 生物受到骸物伤害时，塌缩损伤放大两倍。 */
    public static float amplifyHallDamage(LivingEntity entity, float amount) {
        return get(entity, AnomalyType.COLLAPSE) > 0 ? amount * 2.0F : amount;
    }

    @Nullable
    public static AnomalyType randomType(net.minecraft.util.RandomSource random) {
        AnomalyType[] values = AnomalyType.values();
        return values[random.nextInt(values.length)];
    }

    public static ResourceLocation id(AnomalyType type) {
        return new ResourceLocation("rotten_ruins", "anomaly_" + type.name().toLowerCase(java.util.Locale.ROOT));
    }

    public static boolean isBossLike(LivingEntity entity) {
        return entity instanceof Mob && entity.getMaxHealth() >= 150.0F && !(entity instanceof Player);
    }

    private static void corrodeArmor(LivingEntity entity) {
        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            if (slot.getType() != net.minecraft.world.entity.EquipmentSlot.Type.ARMOR) {
                continue;
            }
            net.minecraft.world.item.ItemStack stack = entity.getItemBySlot(slot);
            if (stack.isEmpty() || !stack.isDamageableItem()) {
                continue;
            }
            if (entity.getRandom().nextInt(4) == 0) {
                stack.setDamageValue(Math.min(stack.getMaxDamage() - 1, stack.getDamageValue() + 1));
            }
        }
    }
}
