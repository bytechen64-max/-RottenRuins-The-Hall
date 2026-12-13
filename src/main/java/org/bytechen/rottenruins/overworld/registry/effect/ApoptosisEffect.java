package org.bytechen.rottenruins.overworld.registry.effect;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import org.bytechen.rottenruins.overworld.registry.ModDamageTypes;

import java.util.Map;
import java.util.WeakHashMap;

public final class ApoptosisEffect extends MobEffect {
    // MobEffect is shared: keep a separate clock for each affected entity.
    private final Map<LivingEntity, Integer> elapsedTicks = new WeakHashMap<>();

    public ApoptosisEffect() {
        super(MobEffectCategory.HARMFUL, 0x486877);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide) return true;
        int elapsed = elapsedTicks.getOrDefault(entity, 0) + 1;
        if (elapsed >= 40) {
            elapsed = 0;
            var type = entity.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(ModDamageTypes.APOPTOSIS);
            entity.hurt(new DamageSource(type), amplifier + 1.0F);
        }
        elapsedTicks.put(entity, elapsed);
        return true;
    }

    @Override
    public void addAttributeModifiers(AttributeMap attributes, int amplifier) {
        super.addAttributeModifiers(attributes, amplifier);
        // 1.21.1：本方法不再接收 entity，无法在此清理；elapsedTicks 是 WeakHashMap（键为实体），
        // 实体 GC 后条目自动消失，不需要逐实体显式 remove（与 ManicDiscomfortEffect 同一处理）。
    }

    @Override
    public void removeAttributeModifiers(AttributeMap attributes) {
        super.removeAttributeModifiers(attributes);
    }
}
