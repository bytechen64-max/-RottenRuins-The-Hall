package org.bytechen.rottenruins.gameplay.combat.slash;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.bytechen.rottenruins.api.IBlockingWeapon;

/**
 * 挥砍自己的命中管线需要补上的原版 {@code Player#attack} 命中前后处理。
 *
 * <h3>为什么不能靠附魔回调</h3>
 * <p>1.20.1 的 {@code FireAspectEnchantment} 只覆写 {@code getMinCost / getMaxCost / getMaxLevel}，
 * <b>没有</b> {@code Enchantment#doPostAttack}；火焰附加与击退都写在 {@code Player#attack} 里。
 * 挥砍武器把 {@code AttackEntityEvent} 取消后那条路径整段不执行，所以这两项只能在结算处复刻。</p>
 *
 * <h3>火焰附加的三段式</h3>
 * <p>顺序照抄原版：命中判定前先点 1 秒（此次伤害因此算作点燃命中）→ 命中成功后补
 * {@code level * 4} 秒 → 命中失败（目标处于受伤无敌帧、被免疫等）则撤销那 1 秒，
 * 否则会出现"没打中却着火"。</p>
 */
public final class SlashImpactEffects {
    private SlashImpactEffects() {}

    /** 一次挥砍命中携带的火焰附加状态，按原版三段式分阶段应用。 */
    public record FireAspect(int level, boolean litByUs) {
        /** 命中成功：补足 {@code level * 4} 秒，与原版 1 级 4 秒一致。 */
        public void afterDealt(Entity target) {
            if (level > 0) target.igniteForSeconds(level * 4.0F);
        }

        /** 命中失败：撤销命中前的 1 秒占位点燃。 */
        public void afterMissed(Entity target) {
            if (litByUs) target.clearFire();
        }
    }

    /** 命中判定之前的占位点燃，必须在实际 {@code hurt} 调用之前执行。 */
    public static FireAspect beforeHit(Player attacker, LivingEntity target) {
        int level = mainHandEnchantLevel(attacker, Enchantments.FIRE_ASPECT);
        if (level <= 0) return new FireAspect(0, false);
        if (target.isOnFire()) return new FireAspect(level, false);
        target.igniteForSeconds(1.0F);
        return new FireAspect(level, true);
    }

    /** 击退附魔折算到 {@code LivingEntity#knockback} 的强度：每级 0.5，与原版一致。 */
    public static float knockbackBonus(Player attacker) {
        return mainHandEnchantLevel(attacker, Enchantments.KNOCKBACK) * 0.5F;
    }

    /** 击退附魔命中时补上原版的挥击音效。 */
    /**
     * 1.21.1 等价物：{@code EnchantmentHelper.getFireAspect(LivingEntity)} / {@code getKnockbackBonus(LivingEntity)}
     * 在 1.21.1 已被删除（nf212 逐个核过现存 30 个静态方法）。它们在 1.20.1 的实现本来就是
     * 「主手物品上该附魔的等级」，这里按同一数据源重写，<b>只读等级、不改任何结算顺序</b>。
     * TODO(1.21.1): 与 1.20.1 逐 tick 行为对比确认（尤其击退：每级 0.5 的折算仍由调用方 {@code * 0.5F} 承担）。
     */
    private static int mainHandEnchantLevel(Player attacker, ResourceKey<Enchantment> key) {
        Holder<Enchantment> enchantment = attacker.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        return EnchantmentHelper.getItemEnchantmentLevel(enchantment, attacker.getMainHandItem());
    }

    public static void playKnockbackSound(Player attacker) {
        attacker.level().playSound(null, attacker.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK,
                SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /**
     * 多段挥砍：第二段及以后要清掉目标残余无敌帧。
     *
     * <p>目标每次受伤会拿到 20 tick 无敌窗口，多段窗口之间往往只隔几 tick，不清的话后续段会被原版
     * “重复伤害”分支整段吞掉。只在自定义的多段配置里调用，第一段仍按原版规则判定。</p>
     */
    public static void prepareRepeatImpact(LivingEntity target) {
        target.invulnerableTime = 0;
    }

    /**
     * 破盾：原版这段判定写在 {@code Player#attack} 里，挥砍取消那条路径后必须自己补。
     *
     * <p>判定直接用 {@link ItemStack#canDisableShield}（原版斧类返回 true、剑类 false），引擎不需要分辨武器种类。
     * 只对“确实在格挡”的目标生效——否则会误伤正在蓄力/进食的对手：{@code stopUsingItem()} 会触发
     * {@code releaseUsing}，长按类技能会被强行放出去。命中后强制放下盾／格挡武器并按原版给 100 tick 冷却：
     * 本模组的格挡武器（{@code IBlockingWeapon}）靠 {@code stopUsingItem} 结束格挡，原版盾牌同时广播破盾事件（byte 30）。</p>
     */
    public static void shieldBreak(ItemStack weapon, Player attacker, LivingEntity target) {
        if (weapon == null || weapon.isEmpty() || target == null) return;
        if (target.level().isClientSide() || !target.isUsingItem()) return;
        if (!target.isBlocking() && IBlockingWeapon.blockingWeapon(target) == null) return;
        ItemStack blocking = target.getUseItem();
        if (blocking.isEmpty() || !weapon.canDisableShield(blocking, target, attacker)) return;
        target.stopUsingItem();
        // 物品冷却只在玩家身上有账本；生物即使放下也拿不到“不能再举”的状态，但破盾本身已经成立。
        if (target instanceof Player blocker) blocker.getCooldowns().addCooldown(blocking.getItem(), 100);
        target.level().broadcastEntityEvent(target, (byte) 30);
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.SHIELD_BREAK, SoundSource.PLAYERS, 0.9F, 1.0F);
    }
}
