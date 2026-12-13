package org.bytechen.rottenruins.overworld.registry;

import org.bytechen.rottenruins.HallMod;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.function.Supplier;

public class RegisterEffect {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(BuiltInRegistries.MOB_EFFECT, HallMod.MODID);

    public static DeferredHolder<MobEffect, MobEffect> registerEffect(String name, Supplier<MobEffect> effectSupplier) {
        return EFFECTS.register(name, effectSupplier);
    }

    public static final DeferredHolder<MobEffect, MobEffect> MANIC_DISCOMFORT =
            registerEffect("manic_discomfort", org.bytechen.rottenruins.overworld.registry.effect.ManicDiscomfortEffect::new);

    public static final DeferredHolder<MobEffect, MobEffect> APOPTOSIS =
            registerEffect("apoptosis", org.bytechen.rottenruins.overworld.registry.effect.ApoptosisEffect::new);

    // —— 异常适应 Buff（叠满触发后自动获得 15s，阻止异常进度积累） ——
    public static final DeferredHolder<MobEffect, MobEffect> HEAT_ANOMALY_ADAPTATION =
            registerEffect("heat_anomaly_adaptation", () -> org.bytechen.rottenruins.overworld.registry.effect.HeatAnomalyAdaptationEffect.INSTANCE);
    public static final DeferredHolder<MobEffect, MobEffect> COLD_ANOMALY_ADAPTATION =
            registerEffect("cold_anomaly_adaptation", () -> org.bytechen.rottenruins.overworld.registry.effect.ColdAnomalyAdaptationEffect.INSTANCE);
    public static final DeferredHolder<MobEffect, MobEffect> ACID_ANOMALY_ADAPTATION =
            registerEffect("acid_anomaly_adaptation", () -> org.bytechen.rottenruins.overworld.registry.effect.AcidAnomalyAdaptationEffect.INSTANCE);

    // —— 裁决（天穹裁决的覆盖增益，见 VerdictEffect）——
    //  只加光柱半径与领域出剑速度，不加伤害：伤害已由 VerdictDamage 定死成 25 + 5。
    public static final DeferredHolder<MobEffect, MobEffect> VERDICT =
            registerEffect("verdict", () -> org.bytechen.rottenruins.overworld.registry.effect.VerdictEffect.INSTANCE);
}
