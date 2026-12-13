package org.bytechen.rottenruins.platform.forge.combat.slash;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.CommonHooks;
import org.bytechen.rottenruins.gameplay.combat.slash.SlashRuntime.Hit;
import org.bytechen.rottenruins.api.combat.slash.*;

/**
 * 刀光的暴击判定（1.21.1 版）。
 *
 * <p>迁移点：1.20.1 的 {@code ForgeHooks#getCriticalHit}
 * 在 21.1 已改名迁包 → {@code net.neoforged.neoforge.common.CommonHooks#fireCriticalHit}
 * （源码核验 21.1.212：{@code public static CriticalHitEvent fireCriticalHit(Player, Entity, boolean, float)}，
 * 语义不变：抛事件 → 取 {@code getDamageModifier()}）。判定条件与数值一字未动。</p>
 */
public final class SlashCriticals {
    private SlashCriticals() {}
    /** Independent slash timing: allow sprint jump cuts and a small rising-side apex window. */
    public static Hit resolve(SlashContext context, ISlashWeapon weapon, LivingEntity target, boolean vanillaEligible) {
        float normal = weapon.slashDamage(context, target);
        if (!weapon.allowsSlashCriticals(context)) return new Hit(normal, false, 1);
        float defaultMultiplier = vanillaEligible ? weapon.slashCriticalMultiplier(context, target) : 1;
        var event = CommonHooks.fireCriticalHit(context.player(), target, vanillaEligible, defaultMultiplier);
        if (event == null) return new Hit(normal, false, 1);
        float multiplier = event.getDamageMultiplier();
        if (!Float.isFinite(multiplier) || multiplier < 0) return new Hit(normal, false, 1);
        return new Hit(weapon.slashCriticalDamage(context, target, normal, multiplier), true, multiplier);
    }
}
