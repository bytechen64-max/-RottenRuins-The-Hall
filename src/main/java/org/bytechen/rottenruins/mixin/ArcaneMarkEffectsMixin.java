package org.bytechen.rottenruins.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffects;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.RegisterCustomEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;

/**
 * 奥数印记（ARCANE_MARK）的「全量效果可见」钩子 —— 1.20.1 里由
 * {@code org.bytechen.rottenruins.mexin.MeXinS#onGetActiveEffects} 实现，
 * 1.20.1 的自研 MeXin 注入框架在 1.21.1 移植时整块删除，唯一仍在工作的钩子在这里补回。
 *
 * <p><b>行为</b>：注入 {@code LivingEntity#getActiveEffects()} 的 RETURN。若该实体身上有
 * {@code RegisterCustomEffect.ARCANE_MARK}，把返回值替换成 {@code activeEffects} 字段的
 * <b>全量 values</b>；否则原样返回（不改动原返回值）。</p>
 *
 * <p><b>为什么需要它</b>：子类或其它模组的 {@code getActiveEffects()} 覆盖会过滤/隐藏部分效果，
 * 而印记在场时必须拿到未经过滤的完整列表（HUD、伤害结算都依赖这个全量视图）。</p>
 *
 * <p><b>与 1.20.1 的一处实现差异</b>：1.20.1 的 MeXinS 用 {@code call.set(self.activeEffects.values())}
 * 直接读字段；1.21.1 的 {@code LivingEntity} 已经把同一份数据暴露成公开方法
 * {@code getActiveEffectsMap()}（源码核验：{@code public Map<Holder<MobEffect>, MobEffectInstance> getActiveEffectsMap() { return this.activeEffects; }}），
 * 它直接返回字段、自身不做过滤，也不调用 {@code getActiveEffects()}，因此无需 {@code @Accessor} 混入，
 * 语义等价且更抗混淆。若后续该方法被移除，再退回
 * {@code mixin.accessor.AccessorLivingEntity#rottenruins$activeEffects} 的写法。</p>
 *
 * <p><b>includextend 语义</b>：1.20.1 的 {@code includextend = true} 让子类覆盖也生效。
 * Mixin 的 {@code @Inject} 默认只作用于声明该方法的那一层（{@code LivingEntity}），
 * 子类若自行覆盖并不会共享本注入 —— 需要子类级覆盖时另加 mixin，见
 * {@code port-notes/progress-platform.md} 的「无法 1:1 对齐」条目。</p>
 */
@Mixin(LivingEntity.class)
public abstract class ArcaneMarkEffectsMixin {

    @Inject(method = "getActiveEffects", at = @At("RETURN"), cancellable = true)
    private void rottenruins$arcaneMarkFullEffects(CallbackInfoReturnable<Collection<MobEffectInstance>> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!CustomEffects.hasEffect(self, RegisterCustomEffect.ARCANE_MARK)) {
            return;
        }
        cir.setReturnValue(self.getActiveEffectsMap().values());
    }
}
