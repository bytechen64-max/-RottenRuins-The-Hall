package org.bytechen.rottenruins.gameplay.combat.slash;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.bytechen.rottenruins.api.combat.slash.SlashElement;
import org.bytechen.rottenruins.core.combat.slash.ElementCharge;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 挥砍的要素附着：命中累积、满层爆发、离线衰减。
 *
 * <p>纯玩法层：状态按受击者 UUID 保存，只在中招与逐实体 tick 时读写，不缓存实体引用。
 * 爆发的数值与状态效果都在这里解释，{@link SlashElement} 只声明种类。</p>
 */
public final class SlashElementInfusion {
    /** 满层爆发的固定伤害；不吃武器倍率，避免高倍率武器把附着变成主要输出。 */
    public static final float BURST_DAMAGE = 8.0F;
    private static final Map<UUID, ElementCharge> STATES = new HashMap<>();

    private SlashElementInfusion() {}

    /** 命中附着：达到阈值时立即爆发并清除该目标的进度。 */
    public static void attach(ServerPlayer attacker, LivingEntity target, SlashElement element, int charge) {
        if (attacker == null || target == null || element == null || charge <= 0) return;
        if (element == SlashElement.NONE || target.level().isClientSide()) return;
        int kind = element.ordinal() - 1;
        ElementCharge state = STATES.computeIfAbsent(target.getUUID(), ignored -> new ElementCharge());
        if (!state.add(kind, charge)) return;
        STATES.remove(target.getUUID());
        burst(attacker, target, element);
    }

    /** 每个受击者 tick 一次：推进衰减，进度清空或目标死亡时释放账本。 */
    public static void tick(LivingEntity entity) {
        if (entity == null) return;
        ElementCharge state = STATES.get(entity.getUUID());
        if (state == null) return;
        if (!entity.isAlive()) {
            STATES.remove(entity.getUUID());
            return;
        }
        state.tick();
        if (state.isEmpty()) STATES.remove(entity.getUUID());
    }

    /** 当前附着进度，给 HUD／调试与测试用。 */
    public static int progress(LivingEntity entity, SlashElement element) {
        if (entity == null || element == null || element == SlashElement.NONE) return 0;
        ElementCharge state = STATES.get(entity.getUUID());
        return state == null ? 0 : state.progress(element.ordinal() - 1);
    }

    public static void clearAll() { STATES.clear(); }

    private static void burst(ServerPlayer attacker, LivingEntity target, SlashElement element) {
        // 爆发紧跟本刀命中：先清一次无敌帧，否则会被刚结算的那一刀吞掉。
        target.invulnerableTime = 0;
        target.setLastHurtByPlayer(attacker);
        target.hurt(attacker.damageSources().playerAttack(attacker), BURST_DAMAGE);
        if (!target.isAlive()) return;
        switch (element) {
            case HEAT -> target.igniteForSeconds(4.0F);
            case COLD -> {
                target.setTicksFrozen(target.getTicksRequiredToFreeze() + 80);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            }
            case ACID -> target.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
            default -> { }
        }
        if (target.level() instanceof ServerLevel level) {
            level.sendParticles(particles(element), target.getX(), target.getY() + target.getBbHeight() * 0.5,
                    target.getZ(), 18, 0.35, 0.45, 0.35, 0.06);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), sound(element),
                    SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    private static net.minecraft.core.particles.ParticleOptions particles(SlashElement element) {
        return switch (element) {
            case HEAT -> ParticleTypes.FLAME;
            case COLD -> ParticleTypes.SNOWFLAKE;
            default -> ParticleTypes.SPORE_BLOSSOM_AIR;
        };
    }

    private static net.minecraft.sounds.SoundEvent sound(SlashElement element) {
        return switch (element) {
            case HEAT -> SoundEvents.BLAZE_HURT;
            case COLD -> SoundEvents.GLASS_BREAK;
            default -> SoundEvents.SLIME_ATTACK;
        };
    }
}
