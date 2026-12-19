package org.bytechen.rottenruins.gameplay.anomaly;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.bytechen.rottenruins.api.anomaly.AnomalyAttack;
import org.bytechen.rottenruins.api.anomaly.AnomalyDamageSource;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.core.anomaly.AnomalyState;

public final class AnomalyEngine {
    private AnomalyEngine() {}

    public static void onDamage(LivingEntity victim, DamageSource source, float amount) {
        if (victim.level().isClientSide() || !(amount > 0.0F) || !victim.isAlive()) return;
        if (victim instanceof Player player && (player.isCreative() || player.isSpectator())) return;
        AnomalyRuntime.Services services = AnomalyRuntime.services();
        AnomalyAttack attack = services.attack(source);
        if (attack == null) return;
        AnomalyState<AnomalyType> state = services.state(victim);
        if (state == null) throw new IllegalStateException("Living entity anomaly capability missing");
        Entity owner = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
        UUID attacker = source instanceof AnomalyDamageSource declared ? declared.attacker()
                : owner == null ? null : owner.getUUID();
        if (attacker == null) return;
        long now = victim.level().getGameTime();
        if (!state.canHit(attack.type(), attacker, now)) return;
        if (services.addProgress(victim, attack.type(), attack.amount())) {
            state.recordHit(attack.type(), attacker, now, attack.intervalTicks());
        }
    }

    public static void tick(LivingEntity entity) {
        if (entity.level().isClientSide() || !entity.isAlive()) return;
        AnomalyRuntime.Services services = AnomalyRuntime.services();
        AnomalyState<AnomalyType> state = services.state(entity);
        if (state == null) return;
        long now = entity.level().getGameTime();
        state.tick(now);
        if (entity instanceof Player player && (player.isCreative() || player.isSpectator())) return;
        applyArmorBreak(entity, services.timer(entity, AnomalyTimer.ARMOR_BREAK) > now);
        if (entity.tickCount % 20 != 0) return;
        applyPeriodic(entity, state, services, now);
    }

    public static float modifyDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(amount > 0.0F)) return amount;
        AnomalyRuntime.Services services = AnomalyRuntime.services();
        if (services.isTrueAnomalyDamage(source)) return amount;
        AnomalyState<AnomalyType> state = services.state(entity);
        if (state == null) return amount;
        long now = entity.level().getGameTime();
        boolean coldExposed = services.timer(entity, AnomalyTimer.COLD_VULNERABLE) > now;
        if (coldExposed && entity.isInWaterRainOrBubble()) amount *= 1.5F;
        if (state.get(AnomalyType.HEAT) > 0 && source.is(DamageTypeTags.IS_FIRE)
                && !"on_fire".equals(source.getMsgId())) amount *= 1.3F;
        if (state.get(AnomalyType.COLLAPSE) > 0 && services.isHallDamage(source)) amount *= 2.0F;
        return amount;
    }

    public static void trigger(LivingEntity entity, AnomalyType type) {
        if (entity.level().isClientSide()) return;
        AnomalyRuntime.Services services = AnomalyRuntime.services();
        float max = entity.getMaxHealth();
        long now = entity.level().getGameTime();
        switch (type) {
            case COLD -> {
                services.trueDamage(entity, max * 0.20F, type);
                services.setTimer(entity, AnomalyTimer.COLD_VULNERABLE, now + 200);
                if (entity.isAlive()) {
                    entity.setTicksFrozen(Math.max(entity.getTicksFrozen(),
                            entity.getTicksRequiredToFreeze() + 60));
                    entity.setAirSupply(Math.min(entity.getAirSupply(), -10));
                    entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 2));
                    entity.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 200, 2));
                    entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
                }
            }
            case HEAT -> {
                services.trueDamage(entity, max * 0.20F, type);
                if (entity.isAlive()) {
                    entity.setSecondsOnFire(5);
                    entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                    services.setTimer(entity, AnomalyTimer.HEAT_BURN, now + 100);
                }
            }
            case ACID -> {
                services.trueDamage(entity, max * 0.175F, type);
                if (entity.isAlive()) {
                    entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 240, 2));
                    entity.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 240, 3));
                    services.setTimer(entity, AnomalyTimer.ARMOR_BREAK, now + 200);
                }
            }
            case COLLAPSE -> {
                services.trueDamage(entity, max * 0.10F, type);
                if (entity.isAlive()) {
                    entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0));
                    services.setTimer(entity, AnomalyTimer.COLLAPSE_NO_HEAL, now + 100);
                }
            }
        }
        if (entity.isAlive() && entity.level() instanceof ServerLevel server) {
            server.playSound(null, entity.blockPosition(), SoundEvents.GLASS_BREAK,
                    SoundSource.HOSTILE, 1.2F, 0.7F);
        }
    }

    private static void applyPeriodic(LivingEntity entity, AnomalyState<AnomalyType> state,
                                      AnomalyRuntime.Services services, long now) {
        if (!entity.isAlive()) return;
        float max = entity.getMaxHealth();

        if (state.get(AnomalyType.HEAT) > 0) {
            services.trueDamage(entity, Math.max(0.5F, max * 0.0025F), AnomalyType.HEAT);
            if (entity.isAlive() && entity.getRemainingFireTicks() <= 0) entity.setSecondsOnFire(2);
        }

        if (entity.isAlive() && state.get(AnomalyType.COLD) > 0) {
            services.trueDamage(entity, Math.max(1.0F, max * 0.002F), AnomalyType.COLD);
            if (entity.isAlive()) {
                entity.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 40, 0, false, false, false));
                if (entity.isInWaterRainOrBubble() || isOnSnow(entity)) {
                    entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                            40, 0, false, false, false));
                }
            }
        }

        int acid = state.get(AnomalyType.ACID);
        if (entity.isAlive() && acid > 0) {
            services.trueDamage(entity, Math.max(0.5F, max * 0.0015F), AnomalyType.ACID);
            if (entity.isAlive()) {
                entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, false, false, false));
                corrodeArmor(entity, acid);
            }
        }

        if (entity.isAlive() && state.get(AnomalyType.COLLAPSE) > 0) {
            long next = services.timer(entity, AnomalyTimer.COLLAPSE_NEXT);
            if (next <= 0L) {
                services.setTimer(entity, AnomalyTimer.COLLAPSE_NEXT, now + 600);
            } else if (now >= next) {
                services.trueDamage(entity, Math.max(1.5F, max * 0.025F), AnomalyType.COLLAPSE);
                services.setTimer(entity, AnomalyTimer.COLLAPSE_NEXT, now + 600);
            }
        }

        if (entity.isAlive() && services.timer(entity, AnomalyTimer.HEAT_BURN) > now) {
            services.trueDamage(entity, Math.max(0.5F, max * 0.0025F), AnomalyType.HEAT);
            if (entity.isAlive() && entity.getRemainingFireTicks() <= 0) entity.setSecondsOnFire(2);
        }
    }

    private static void applyArmorBreak(LivingEntity entity, boolean active) {
        applyModifier(entity, Attributes.ARMOR, active);
        applyModifier(entity, Attributes.ARMOR_TOUGHNESS, active);
    }

    private static void applyModifier(LivingEntity entity, Attribute attribute, boolean active) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) return;
        AttributeModifier existing = null;
        for (AttributeModifier modifier : instance.getModifiers()) {
            if ("anomaly_armor_break".equals(modifier.getName())) {
                existing = modifier;
                break;
            }
        }
        if (active) {
            if (existing == null) {
                instance.addTransientModifier(new AttributeModifier(UUID.randomUUID(), "anomaly_armor_break",
                        -1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
        } else if (existing != null) {
            instance.removeModifier(existing.getId());
        }
    }

    private static void corrodeArmor(LivingEntity entity, int acid) {
        int amount = Math.max(1, 8 * acid);
        if (entity instanceof Player) {
            damageRandomEquipment(entity, amount);
            return;
        }
        AttributeInstance armor = entity.getAttribute(Attributes.ARMOR);
        if (armor != null && armor.getBaseValue() > 0.0D) {
            armor.setBaseValue(Math.max(0.0D, armor.getBaseValue() - 1.0D));
        }
        List<EquipmentSlot> slots = Arrays.asList(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET);
        for (EquipmentSlot slot : slots) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!stack.isEmpty() && stack.isDamageableItem()) {
                stack.hurtAndBreak(amount, entity, e -> {});
            }
        }
    }

    private static void damageRandomEquipment(LivingEntity entity, int amount) {
        List<EquipmentSlot> slots = Arrays.asList(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND);
        Collections.shuffle(slots);
        for (EquipmentSlot slot : slots) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!stack.isEmpty() && stack.isDamageableItem()) {
                stack.hurtAndBreak(amount, entity, e -> {});
                break;
            }
        }
    }

    private static boolean isOnSnow(LivingEntity entity) {
        BlockPos pos = entity.blockPosition();
        return isSnow(entity.level().getBlockState(pos)) || isSnow(entity.level().getBlockState(pos.below()));
    }

    private static boolean isSnow(BlockState state) {
        return state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW);
    }
}
