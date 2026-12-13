package org.bytechen.rottenruins.event.impl;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.registry.RegisterAttributes;
import org.bytechen.rottenruins.utils.entity.DirectDamageHooks;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * 生命汲取：造成伤害后按 {@code 实际伤害 × life_steal} 回复自身。
 *
 * <p>两条入口都要走：{@link LivingDamageEvent} 负责正常 {@code hurt} 流程（护甲/抗性结算之后的数值），
 * {@link DirectDamageHooks} 负责 {@code SetHealthDieUnti} 这类直接改血、不发事件的路径。</p>
 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class LifeStealHandlers {

    private LifeStealHandlers() {}

    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent.Pre event) {
        // LivingDamageEvent.Pre 的取值方法是 getNewDamage()（1.21 把金额搬进 DamageContainer）；
        // 该事件仍是"减伤结算后、扣血前"的可取消阶段，与 1.20.1 LivingDamageEvent 同阶段。
        apply(event.getEntity(), event.getSource().getEntity(), event.getNewDamage());
    }

    /** {@code SetHealthDieUnti} 的改血汇报（由 {@link LifeStealSetup} 在初始化时挂上）。 */
    public static void onDirectDamage(LivingEntity target, LivingEntity source, float amount) {
        apply(target, source, amount);
    }

    private static void apply(LivingEntity target, Entity source, float amount) {
        if (!(source instanceof LivingEntity attacker) || attacker == target) {
            return;
        }
        if (amount <= 0.0F || attacker.level().isClientSide) {
            return;
        }
        // 1.21.1：getAttribute 收 Holder<Attribute> —— DeferredHolder 本身就是 Holder，不能再 .get()。
        AttributeInstance instance = attacker.getAttribute(RegisterAttributes.LIFE_STEAL);
        if (instance == null) {
            return;
        }
        double value = instance.getValue();
        if (value <= 0.0d) {
            return;
        }
        attacker.heal((float) (amount * value));
    }
}
