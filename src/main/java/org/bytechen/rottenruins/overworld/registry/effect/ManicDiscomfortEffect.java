package org.bytechen.rottenruins.overworld.registry.effect;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.bytechen.rottenruins.overworld.registry.RegisterParticles;

import java.util.Map;
import java.util.WeakHashMap;

/** 狂躁不适：攻击伤害提高 25%，每三秒受到 4 点魔法伤害。 */
public final class ManicDiscomfortEffect extends MobEffect {
    private static final int DAMAGE_INTERVAL = 60;
    private final Map<LivingEntity, Integer> elapsedTicks = new WeakHashMap<>();

    public ManicDiscomfortEffect() {
        super(MobEffectCategory.HARMFUL, 0xA51C30);
        addAttributeModifier(Attributes.ATTACK_DAMAGE, ResourceLocation.parse("ad9e3d4f-4f2f-4c38-bf15-dbb612b53249"), 0.25D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }


    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return true; }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (!(entity.level() instanceof ServerLevel level)) return true;
        int elapsed = elapsedTicks.getOrDefault(entity, 0) + 1;
        var instance = entity.getEffect(org.bytechen.rottenruins.overworld.registry.RegisterEffect.MANIC_DISCOMFORT);
        if (elapsed % 8 == 0 && instance != null && instance.isVisible()) {
            level.sendParticles(RegisterParticles.MANIC_DISCOMFORT.get(), entity.getX(),
                    entity.getY() + entity.getBbHeight() * 0.55D, entity.getZ(), 2,
                    entity.getBbWidth() * 0.35D, entity.getBbHeight() * 0.3D,
                    entity.getBbWidth() * 0.35D, 0.015D);
        }
        if (elapsed >= DAMAGE_INTERVAL) {
            elapsed = 0;
            entity.hurt(entity.damageSources().magic(), 4.0F);
        }
        elapsedTicks.put(entity, elapsed);
        return true;
    }

    @Override
    public void addAttributeModifiers(AttributeMap attributes, int amplifier) {
        super.addAttributeModifiers(attributes, amplifier);
        // elapsedTicks is a WeakHashMap keyed by entity: no explicit per-entity cleanup needed here
    }

    @Override
    public void removeAttributeModifiers(AttributeMap attributes) {
        super.removeAttributeModifiers(attributes);
    }
}
