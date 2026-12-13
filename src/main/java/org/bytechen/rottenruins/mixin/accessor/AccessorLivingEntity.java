package org.bytechen.rottenruins.mixin.accessor;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/**
 * 读 {@code LivingEntity.activeEffects}（1.21.1 源码：{@code private final Map<Holder<MobEffect>, MobEffectInstance> activeEffects}）。
 *
 * <p>当前 {@link org.bytechen.rottenruins.mixin.ArcaneMarkEffectsMixin} 走的是公开方法
 * {@code getActiveEffectsMap()}，本 accessor 是备用通道（方法被改名/移除时的回退口），
 * 已注册进 {@code rotten_ruins.mixins.json} 的 {@code mixins} 段。</p>
 *
 * <p>写法对齐现有 {@code accessor.AccessorAbstractContainerScreen}：接口 + {@code @Accessor}，
 * 字段解析落在声明它的那一层（{@code LivingEntity}）上。</p>
 */
@Mixin(LivingEntity.class)
public interface AccessorLivingEntity {

    @Accessor("activeEffects")
    Map<Holder<MobEffect>, MobEffectInstance> rottenruins$activeEffects();
}
