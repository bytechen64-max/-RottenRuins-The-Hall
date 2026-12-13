package org.bytechen.rottenruins.gameplay.combat.slash;

import org.jetbrains.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.api.combat.slash.*;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 挥砍的服务端状态机：起手校验、连段、多段结算、竖直发力、破盾、要素附着与弹反加成都在这里编排。
 *
 * <p>两把挥砍武器同时持有时左键交替使用左右手（共享同一段独立冷却）；只主手是挥砍武器时行为与之前一致。
 * 每段命中各自结算一遍扇形／棱柱体积，第一段沿用原版无敌帧规则，后续段先清无敌帧再结算。</p>
 */
public final class SlashEngine {
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final float MAX_MULTIPLIER = 16.0F;

    /** 单手（或某一方）的连段账本：连段序号只影响姿势选择与武器自己的连段倍率。 */
    private static final class Track {
        Item item; long lastStart = Long.MIN_VALUE; int combo;
    }

    private static final class State {
        long ready; int sequence; InteractionHand lastHand; Pending pending;
        final Track main = new Track(), off = new Track();
    }

    private static final class Pending {
        final SlashContext context; final ISlashWeapon weapon; final ServerLevel level; final long start; final int sequence;
        final float comboMultiplier; final float parryMultiplier;
        int nextImpact, hits, criticalHits; boolean criticalEligible, charged;
        Pending(SlashContext c, ISlashWeapon w, long start, int seq, float combo, float parry) {
            context = c; weapon = w; level = c.player().serverLevel(); this.start = start; sequence = seq;
            comboMultiplier = combo; parryMultiplier = parry;
            criticalEligible = SlashCriticalPolicy.eligible(c.player());
        }
    }

    private SlashEngine() {}

    /** Shared across weapon swaps and hands, separate from ItemCooldowns used by right-click skills. */
    public static int remainingCooldownTicks(ServerPlayer player) {
        State state=STATES.get(player.getUUID());
        return state==null?0:(int)Math.max(0,state.ready-player.server.getTickCount());
    }

    public static void request(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isUsingItem()) return;
        InteractionHand hand = selectHand(player);
        if (hand == null) return;
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof ISlashWeapon weapon)) return;
        State state = STATES.computeIfAbsent(player.getUUID(), ignored -> new State());
        long now = player.server.getTickCount();
        if (now < state.ready) return;
        SlashSpec base = weapon.slashSpec(player, stack);
        Track track = hand == InteractionHand.MAIN_HAND ? state.main : state.off;
        boolean continuing = track.item == stack.getItem() && track.lastStart != Long.MIN_VALUE
                && now - track.lastStart <= base.comboResetTicks();
        int combo = continuing ? track.combo + 1 : 0;
        SlashPose pose = java.util.Objects.requireNonNull(weapon.selectSlashPose(player, stack, base, combo));
        SlashSpec spec = weapon.slashSpecForPose(player, stack, pose, base);
        Vec3 forward = player.getLookAngle().normalize();
        Vec3 right = forward.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < 1.0e-8) {
            double yaw = Math.toRadians(player.getYRot()); right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        }
        right = right.normalize();
        Vec3 up = right.cross(forward).normalize();
        Vec3 direction = right.scale(pose.right()).add(up.scale(pose.up())).normalize();
        var context = new SlashContext(player, hand, stack, pose, combo, spec, forward, direction);
        if (!weapon.canStartSlash(context)) return;
        if (state.pending != null) cancel(state);
        float comboMultiplier = clampMultiplier(weapon.comboDamageMultiplier(context, combo));
        float parryMultiplier = clampMultiplier(SlashParry.consume(player));
        state.ready = now + spec.cooldownTicks();
        track.item = stack.getItem(); track.lastStart = now; track.combo = combo;
        state.lastHand = hand;
        state.pending = new Pending(context, weapon, now, ++state.sequence, comboMultiplier, parryMultiplier);
        player.resetAttackStrengthTicker();
        weapon.onSlashPose(context); weapon.onSlashStart(context);
        SlashRuntime.services().broadcast(context, state.pending.sequence, false);
    }

    public static void tick(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null || state.pending == null) return;
        Pending pending = state.pending; var c = pending.context; var spec = c.spec();
        if (!player.isAlive() || player.isSpectator() || player.isUsingItem() || player.serverLevel() != pending.level
                || player.getItemInHand(c.hand()) != c.stack() || c.stack().isEmpty()) { cancel(state); return; }
        int elapsed = (int) (player.server.getTickCount() - pending.start);
        pending.weapon.onSlashTick(c, elapsed);
        // 暴击窗口只在第一段之前锁存，与原来的“起手到主命中之间进入窗口即成立”一致。
        if (pending.nextImpact == 0) pending.criticalEligible |= SlashCriticalPolicy.eligible(player);
        float progress = elapsed / (float) spec.animationTicks();
        while (pending.nextImpact < spec.impacts().size()
                && progress >= spec.impacts().get(pending.nextImpact).progress()) {
            int index = pending.nextImpact++;
            resolve(player, pending, spec.impacts().get(index), index);
        }
        if (elapsed >= spec.animationTicks()) {
            state.pending = null;
            pending.weapon.onSlashEnd(c, pending.hits);
        }
    }

    /** 一段结算窗口：候选查询、逐目标许可、暴击、伤害、击退／挑空、破盾、要素附着与回调。 */
    private static void resolve(ServerPlayer player, Pending pending, SlashImpact impact, int index) {
        var c = pending.context; var spec = c.spec();
        if (index == 0) sound(player, spec.swingSound(), spec);
        int attempts = 0, impactHits = 0, impactCriticals = 0;
        // Knockback is read once: vanilla adds it to the swing, not per target.
        float knockbackBonus = SlashImpactEffects.knockbackBonus(player);
        for (LivingEntity target : SlashHitResolver.collect(c)) {
            if (attempts >= spec.maxTargets()) break;
            if (!pending.weapon.canHitWithSlash(c, target) || !pending.weapon.beforeSlashHit(c, target)) continue;
            // Honor ordinary Forge target vetoes/protection hooks without allowing
            // the vanilla single-target damage path to run alongside this resolver.
            if (!SlashRuntime.services().allowAttack(c, target)) continue;
            attempts++;
            var hit = critical(pending, impact, target);
            float damage = hit.damage() * impact.damageMultiplier()
                    * pending.comboMultiplier * pending.parryMultiplier;
            if (!Float.isFinite(damage) || damage < 0) continue;
            // 多段窗口之间通常短于目标 20 tick 无敌帧，后续段必须先清掉才连得上。
            if (spec.clearsInvulnerability(index)) SlashImpactEffects.prepareRepeatImpact(target);
            // Vanilla ignites 1s before the hurt call and rolls it back if the hit is rejected.
            var fireAspect = SlashImpactEffects.beforeHit(player, target);
            boolean dealt = pending.weapon.applySlashDamage(c, target, damage);
            if (dealt) {
                pending.hits++; impactHits++;
                if (hit.critical()) {
                    pending.criticalHits++; impactCriticals++;
                    player.crit(target);
                    pending.weapon.onSlashCritical(c, target, hit.multiplier());
                }
                player.setLastHurtMob(target);
                float knockback = spec.knockback() + knockbackBonus;
                if (knockback > 0) target.knockback(knockback, player.getX() - target.getX(), player.getZ() - target.getZ());
                if (knockbackBonus > 0) SlashImpactEffects.playKnockbackSound(player);
                if (spec.launch() > 0) launch(target, spec.launch());
                // 1.21.1：doPostHurtEffects / doPostDamageEffects 已删除，二者<b>合并</b>成
                // EnchantmentHelper.doPostAttackEffects(ServerLevel, Entity, DamageSource)：
                // 它对「被打者」跑 VICTIM 目标的附魔（= 旧 doPostHurtEffects 的护甲/受击附魔），
                // 再对 damageSource.getEntity() 的武器跑 ATTACKER 目标（= 旧 doPostDamageEffects 的火焰附加/击退），
                // 一次调用覆盖两条旧路径，触发时机也仍是「伤害已造成之后」。
                // DamageSource 取 playerAttack，与默认 applySlashDamage 用的是同一个，附魔上下文不变。
                if (player.level() instanceof ServerLevel slashLevel) {
                    DamageSource slashSource = player.damageSources().playerAttack(player);
                    EnchantmentHelper.doPostAttackEffects(slashLevel, target, slashSource);
                }
                // Vanilla applies the full duration last, after the enchantment callbacks.
                fireAspect.afterDealt(target);
                SlashImpactEffects.shieldBreak(c.stack(), player, target);
                SlashElementInfusion.attach(player, target, spec.element(), spec.elementCharge());
            } else {
                fireAspect.afterMissed(target);
            }
            pending.weapon.onSlashHit(c, target, damage, dealt);
        }
        if (impactHits > 0) {
            sound(player, impactCriticals > 0 ? pending.weapon.slashCriticalSound(c) : spec.hitSound(), spec);
            // 耐久每刀只扣一次，按“第一次确实命中”计，不按段数或目标数累加。
            if (!pending.charged && spec.durabilityCost() > 0) {
                pending.charged = true;
                // 1.21.1：hurtAndBreak(int, LivingEntity, EquipmentSlot) —— 第三个参数从 InteractionHand 变
                // EquipmentSlot，按持握的手映射（主手/副手）。
                c.stack().hurtAndBreak(spec.durabilityCost(), player,
                        c.hand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }
        }
        // 整刀最后一次结算仍没有命中才回 miss，单段武器的时间点与之前完全一致。
        if (index == spec.impacts().size() - 1 && pending.hits == 0) pending.weapon.onSlashMiss(c);
    }

    private static SlashRuntime.Hit critical(Pending pending, SlashImpact impact, LivingEntity target) {
        var c = pending.context;
        if (!impact.critical()) {
            return new SlashRuntime.Hit(pending.weapon.slashDamage(c, target), false, 1);
        }
        return SlashRuntime.services().critical(c, pending.weapon, target, pending.criticalEligible);
    }

    /** 竖直发力：把目标的 y 速度抬到武器给定的下限，不做叠加，避免连段把人打到天上。 */
    private static void launch(LivingEntity target, float launch) {
        Vec3 movement = target.getDeltaMovement();
        if (movement.y >= launch) return;
        target.setDeltaMovement(movement.x, launch, movement.z);
        target.hasImpulse = true;
    }

    /**
     * 双持：两把挥砍武器同时持有时左右手交替出刀。只主手是挥砍武器（或副手不是）时永远用主手，
     * 这样副手拿着普通武器／物品不会改变原有出手手感。
     */
    private static InteractionHand selectHand(ServerPlayer player) {
        if (!(player.getMainHandItem().getItem() instanceof ISlashWeapon)) return null;
        if (!(player.getOffhandItem().getItem() instanceof ISlashWeapon)) return InteractionHand.MAIN_HAND;
        State state = STATES.get(player.getUUID());
        return state != null && state.lastHand == InteractionHand.MAIN_HAND
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    private static float clampMultiplier(float value) {
        if (!Float.isFinite(value)) return 1.0F;
        return Math.min(MAX_MULTIPLIER, Math.max(0.0F, value));
    }

    private static void cancel(State state) {
        Pending pending = state.pending; state.pending = null;
        pending.weapon.onSlashCancelled(pending.context);
        SlashRuntime.services().broadcast(pending.context, pending.sequence, true);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, SlashSpec spec) {
        if (sound != null) player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, spec.volume(), spec.pitch());
    }

    public static void logout(ServerPlayer player) {
        STATES.remove(player.getUUID());
        SlashParry.clear(player);
    }

    public static void clearAll() {
        STATES.clear();
        SlashParry.clearAll();
        SlashElementInfusion.clearAll();
    }
}
