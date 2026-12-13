package org.bytechen.rottenruins.api.combat.slash;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Explicit opt-in for item animation, server AoE combat and client trails. No SwordItem fallback. */
public interface ISlashWeapon {
    SlashSpec slashSpec(Player player, ItemStack stack);
    default SlashPose selectSlashPose(Player player, ItemStack stack, SlashSpec spec, int comboIndex) {
        return spec.poses().get(Math.floorMod(comboIndex, spec.poses().size()));
    }
    /** May supply a different range/sound/trail/timing for each selected pose. */
    default SlashSpec slashSpecForPose(Player player, ItemStack stack, SlashPose pose, SlashSpec base) { return base; }
    default boolean canStartSlash(SlashContext context) { return true; }
    default boolean canHitWithSlash(SlashContext context, LivingEntity target) { return true; }
    /** Return false to skip this target after geometry/LOS/team checks. */
    default boolean beforeSlashHit(SlashContext context, LivingEntity target) { return true; }
    /** Apply the already resolved (including critical) damage once; special weapons may keep their own pipeline. */
    default boolean applySlashDamage(SlashContext context,LivingEntity target,float damage) {
        return target.hurt(context.player().damageSources().playerAttack(context.player()),damage);
    }
    default float slashDamage(SlashContext context, LivingEntity target) {
        return ((float) context.player().getAttributeValue(Attributes.ATTACK_DAMAGE)
                + enchantDamage(context, target)) * context.spec().damageMultiplier();
    }
    default boolean allowsSlashCriticals(SlashContext context) { return true; }
    default float slashCriticalMultiplier(SlashContext context, LivingEntity target) { return 1.5F; }
    /**
     * 连段阶段倍率：默认 1。返回的倍率乘在这一刀每一段的伤害上，
     * 用于“第三刀更重”“匕首连刺逐段加速”这类按连招序号推进的手感，而不必改 {@link SlashSpec}。
     */
    default float comboDamageMultiplier(SlashContext context, int comboIndex) { return 1.0F; }
    /** Vanilla multiplies the base damage, then adds the enchantment bonus. Override for custom damage models. */
    default float slashCriticalDamage(SlashContext context, LivingEntity target, float normalDamage, float multiplier) {
        if (normalDamage <= 0) return normalDamage;
        float bonus = Math.min(normalDamage, Math.max(0,
                enchantDamage(context, target) * context.spec().damageMultiplier()));
        return (normalDamage - bonus) * multiplier + bonus;
    }
    default net.minecraft.sounds.SoundEvent slashCriticalSound(SlashContext context) {
        return net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_CRIT;
    }
    default void onSlashCritical(SlashContext context, LivingEntity target, float multiplier) {}
    default void onSlashStart(SlashContext context) {}
    default void onSlashPose(SlashContext context) {}
    default void onSlashTick(SlashContext context, int elapsedTicks) {}
    /** Called once per intersecting eligible target, including rejected damage (dealt=false). */
    default void onSlashHit(SlashContext context, LivingEntity target, float requestedDamage, boolean dealt) {}
    default void onSlashMiss(SlashContext context) {}
    default void onSlashEnd(SlashContext context, int successfulHits) {}
    default void onSlashCancelled(SlashContext context) {}
    /**
     * 1.21.1：EnchantmentHelper#getDamageBonus(ItemStack, MobType) 与 MobType/getMobType() 均已删除。
     * 等价做法：modifyDamage(ServerLevel, tool, entity, damageSource, base) 以 base = 0 调用，
     * 返回值即"附魔贡献的额外伤害"（Sharpness 等 ADD_VALUE 型附魔与旧 getDamageBonus 逐值一致）。
     * <p>客户端无 ServerLevel → 返回 0，与旧实现在客户端的表现一致（HUD 预览不叠附魔）。
     */
    private static float enchantDamage(SlashContext context, LivingEntity target) {
        return context.player().level() instanceof net.minecraft.server.level.ServerLevel serverLevel
                ? EnchantmentHelper.modifyDamage(serverLevel, context.stack(), target,
                        context.player().damageSources().playerAttack(context.player()), 0.0F)
                : 0.0F;
    }
}
