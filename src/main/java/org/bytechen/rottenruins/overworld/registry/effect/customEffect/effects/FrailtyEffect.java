package org.bytechen.rottenruins.overworld.registry.effect.customEffect.effects;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffectBase;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffectCategory;
import org.jetbrains.annotations.NotNull;

/**
 * <b>衰竭</b> —— 负面效果池之一：攻击力 -{@code 2 × 层数}（加算修饰器）。
 *
 * <h3>1.21.1 迁移</h3>
 * <p>{@code AttributeModifier} 变 record {@code (ResourceLocation id, double amount, Operation)}：
 * 删 {@code name} 实参、UUID → {@code ResourceLocation}；
 * 移除点 {@code removeModifier(UUID)} → {@code removeModifier(ResourceLocation)}（1.21.1 只剩这个重载）。
 * 新 id path 沿用老 name（{@code rotten_ruins:frailty.attack}）；
 * 数值与 {@code ADDITION → ADD_VALUE}（加算）不变。</p>
 */
public class FrailtyEffect extends CustomEffectBase {

    private static final ResourceLocation ATTACK_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath("rotten_ruins", "frailty.attack");

    public FrailtyEffect(@NotNull ResourceLocation id) {
        super(id, CustomEffectCategory.HARMFUL, 0x7A3B3B);
    }

    @Override
    public void applyAttributeModifiers(@NotNull LivingEntity entity, int amplifier) {
        addModifier(entity, Attributes.ATTACK_DAMAGE, new AttributeModifier(
                ATTACK_MODIFIER_ID,
                -2.0d * (1 + Math.max(0, amplifier)),
                AttributeModifier.Operation.ADD_VALUE));
    }

    @Override
    public void removeAttributeModifiers(@NotNull LivingEntity entity, int amplifier) {
        var attack = entity.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            attack.removeModifier(ATTACK_MODIFIER_ID);
        }
    }
}
