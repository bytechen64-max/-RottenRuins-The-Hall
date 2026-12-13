package org.bytechen.rottenruins.overworld.registry.effect.customEffect.effects;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffectBase;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffectCategory;
import org.jetbrains.annotations.NotNull;

/**
 * <b>迟滞</b> —— 负面效果池之一：移动速度 -{@code 20% × 层数}（乘算修饰器）。
 *
 * <h3>1.21.1 迁移</h3>
 * <p>{@code AttributeModifier} 变 record {@code (ResourceLocation id, double amount, Operation)}：
 * 删 {@code name} 实参、UUID → {@code ResourceLocation}；移除点同步换成
 * {@code removeModifier(ResourceLocation)}（1.21.1 没有 {@code removeModifier(UUID)} 了）。</p>
 * <p><b>常量映射</b>：{@code Operation.MULTIPLY_TOTAL} → {@code Operation.ADD_MULTIPLIED_TOTAL}
 * （21.1 的枚举只有 {@code ADD_VALUE / ADD_MULTIPLIED_BASE / ADD_MULTIPLIED_TOTAL}；
 * 老 {@code MULTIPLY_TOTAL} 的「在累加总值上乘算」语义正对应 {@code ADD_MULTIPLIED_TOTAL}）。
 * 数值 {@code -0.2d × (1 + max(0, amplifier))} 不变。</p>
 */
public class LethargyEffect extends CustomEffectBase {

    private static final ResourceLocation SPEED_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath("rotten_ruins", "lethargy.speed");

    public LethargyEffect(@NotNull ResourceLocation id) {
        super(id, CustomEffectCategory.HARMFUL, 0x3E6BA8);
    }

    @Override
    public void applyAttributeModifiers(@NotNull LivingEntity entity, int amplifier) {
        addModifier(entity, Attributes.MOVEMENT_SPEED, new AttributeModifier(
                SPEED_MODIFIER_ID,
                -0.2d * (1 + Math.max(0, amplifier)),
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    @Override
    public void removeAttributeModifiers(@NotNull LivingEntity entity, int amplifier) {
        var speed = entity.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(SPEED_MODIFIER_ID);
        }
    }
}
