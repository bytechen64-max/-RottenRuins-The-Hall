package org.bytechen.rottenruins.overworld.registry.effect.customEffect.effects;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffectBase;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffectCategory;
import org.jetbrains.annotations.NotNull;

/**
 * <b>腐蚀</b> —— 负面效果池之一：护甲 -{@code 2 × 层数}。
 *
 * <p>这三个（腐蚀 / 迟滞 / 衰竭）是奥数印记"随机塞负面效果"用的<b>演示用池子</b>，
 * 都做成纯属性削减，行为直观、不依赖别的系统。要换成自己的负面效果：
 * 在 {@code RegisterCustomEffect} 里注册新效果、把
 * {@link CustomEffectCategory#HARMFUL} 分类带上即可（印记那边是按分类随机抽的）。</p>
 *
 * <h3>1.21.1 迁移（修饰器身份从 UUID 改成 ResourceLocation）</h3>
 * <p>{@code AttributeModifier} 在 1.21.1 是 record {@code (ResourceLocation id, double amount, Operation)}：
 * 四参旧形态 {@code (UUID, String name, double, Operation)} 已删除，{@code name} 实参整块消失、
 * UUID 换成 {@code ResourceLocation}。<b>查询/移除点必须同步改</b>：{@code AttributeInstance#removeModifier(UUID)}
 * 也不存在了，只剩 {@code removeModifier(ResourceLocation)}（与 {@code getModifier(ResourceLocation)} /
 * {@code hasModifier(ResourceLocation)}）——只改构造点会留下"找不到 removeModifier(UUID)"。</p>
 * <p>新 id 沿用老修饰器的 name 字符串作 path（{@code rotten_ruins:corrosion.armor}），
 * 便于对照 1.20.1 的存档/日志。数值 {@code -2.0d × (1 + max(0, amplifier))} 与
 * {@code Operation.ADDITION → ADD_VALUE}（加算语义不变）<b>一个字符都没动</b>。</p>
 */
public class CorrosionEffect extends CustomEffectBase {

    private static final ResourceLocation ARMOR_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath("rotten_ruins", "corrosion.armor");

    public CorrosionEffect(@NotNull ResourceLocation id) {
        super(id, CustomEffectCategory.HARMFUL, 0x8A6B2D);
    }

    @Override
    public void applyAttributeModifiers(@NotNull LivingEntity entity, int amplifier) {
        addModifier(entity, Attributes.ARMOR, new AttributeModifier(
                ARMOR_MODIFIER_ID,
                -2.0d * (1 + Math.max(0, amplifier)),
                AttributeModifier.Operation.ADD_VALUE));
    }

    @Override
    public void removeAttributeModifiers(@NotNull LivingEntity entity, int amplifier) {
        var armor = entity.getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.removeModifier(ARMOR_MODIFIER_ID);
        }
    }
}
