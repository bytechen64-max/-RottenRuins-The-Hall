package org.bytechen.rottenruins.platform.forge.anomaly;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.overworld.registry.effect.AcidAnomalyAdaptationEffect;
import org.bytechen.rottenruins.overworld.registry.effect.ColdAnomalyAdaptationEffect;
import org.bytechen.rottenruins.overworld.registry.effect.HeatAnomalyAdaptationEffect;

/**
 * 异常「适应」效果查表。
 *
 * <h3>2026-12：返回类型从裸 {@code MobEffect} 改为 {@code Holder<MobEffect>}</h3>
 * <p>这一处类型改动同时消掉两条级联断点：
 * <ul>
 *   <li>{@code command/AnomalyCommand} 里 eventer 写的兜底 helper（原本要自己
 *       {@code wrapAsHolder(...)} 再传下去）；</li>
 *   <li>{@code overworld/.../AnomalyCapability#hasAdaptation/applyAdaptation}——
 *       它们本来就把它喂给收 {@code Holder} 的 API（{@code LivingEntity#hasEffect(Holder)}、
 *       {@code MobEffectInstance(Holder, ...)}）。</li>
 * </ul>
 *
 * <p><b>为什么是 {@code wrapAsHolder} 而不是直接返回 {@code RegisterEffect.*_ANOMALY_ADAPTATION} 的
 * DeferredHolder</b>：三个效果各自有 {@code INSTANCE} 单例，并在 {@code RegisterEffect} 里以
 * {@code DeferredHolder<MobEffect, MobEffect>} 形式注册。两种写法都返回真实 holder，但
 * {@code wrapAsHolder} 走的是注册表查询（{@code Registry#wrapAsHolder}）：
 * <b>注册完成前也不会因 DeferredHolder 未 bound 抛错</b>，命令行/@ 补全这类"可能早于注册表就绪"的
 * 调用点更安全；而 {@code RegisterEffect} 里的 DeferredHolder 是同一份注册实例，语义等价。</p>
 *
 * <p><b>收裸值的 API 要补 {@code .value()}</b>：{@code isPositiveEffect}/{@code isNegativeEffect}/
 * {@code getCategory()} 收的仍是 {@code MobEffect}；本方法目前的调用点全是收 {@code Holder} 的
 * （{@code hasEffect} / {@code MobEffectInstance}），没有需要降级的地方。</p>
 */
public final class AnomalyEffects {

    private AnomalyEffects() {}

    /** 某异常类型对应的「适应」效果 holder；三个效果都在 {@code RegisterEffect} 里注册过。 */
    public static Holder<MobEffect> adaptation(AnomalyType type) {
        MobEffect effect = switch (type) {
            case HEAT -> HeatAnomalyAdaptationEffect.INSTANCE;
            case COLD -> ColdAnomalyAdaptationEffect.INSTANCE;
            case ACID -> AcidAnomalyAdaptationEffect.INSTANCE;
            case COLLAPSE -> null;
        };
        return effect == null ? null : BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect);
    }
}
