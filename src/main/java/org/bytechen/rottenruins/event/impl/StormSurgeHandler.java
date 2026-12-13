package org.bytechen.rottenruins.event.impl;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.StormMantaEntity;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.StormWhirlpoolEntity;
import org.bytechen.rottenruins.utils.SpellDamageUtil;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * <b>风暴潮</b>的判定集中在这里，两个实体只做数据载体：
 *
 * <ul>
 *   <li>{@link StormMantaEntity} 飞行途中：沿飞行方向击退 + 减速 + 每 {@value #DAMAGE_INTERVAL} tick 16 点伤害；</li>
 *   <li>{@link StormWhirlpoolEntity} 落地后：切向甩动 + 向心拉近 + 减速 + 同样的伤害节奏；</li>
 *   <li>施法者的<b>攻击距离 / 攻击速度翻倍</b>：由魔鬼鱼在施法瞬间挂上，漩涡消失时收掉。</li>
 * </ul>
 */
public final class StormSurgeHandler {

    /** 单次伤害（点）。 */
    public static final float DAMAGE = 16.0F;

    /** 两次伤害之间的 tick 数（每秒 2 次）。 */
    public static final int DAMAGE_INTERVAL = 10;

    /** 减速持续 tick。 */
    public static final int SLOW_TICKS = 60;

    /** 减速等级（0 = 缓慢 I）。 */
    private static final int SLOW_AMPLIFIER = 1;

    /** 飞行阶段的击退强度（每 tick 叠加到速度上）。 */
    /** ????????????????"?????"?? */

    /** 飞行阶段的额外抬升，让目标沿着鱼头方向被"顶出去"。 */
    /** ?????????????? */

    /** 漩涡的向心拉力。 */
    private static final double POOL_PULL = 0.09D;

    /** 漩涡的切向甩动。 */
    private static final double POOL_SWIRL = 0.10D;

    /** 漩涡每 tick 允许的最大速度增量。 */
    private static final double POOL_MAX_DV = 0.14D;

    /**
     * 修饰符 id：1.21.1 的 {@link AttributeModifier} 是 record，标识改为
     * {@code ResourceLocation}（UUID 版本已被删除），所以这里用命名空间 id。
     */
    private static final ResourceLocation REACH_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "storm_surge_reach");
    private static final ResourceLocation ATTACK_SPEED_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "storm_surge_attack_speed");

    private StormSurgeHandler() {
    }

    /**
     * 给施法者挂上「攻击距离 ×2 / 攻击速度 ×2」。重复调用只会覆盖同一个修饰器，
     * 所以魔鬼鱼和漩涡都能安全地各调一次。
     */
    public static void grantCasterBuffs(@Nullable LivingEntity caster) {
        if (!(caster instanceof Player player)) {
            return;
        }
        applyDoubling(player, Attributes.ENTITY_INTERACTION_RANGE, REACH_MODIFIER_ID);
        applyDoubling(player, Attributes.ATTACK_SPEED, ATTACK_SPEED_MODIFIER_ID);
    }

    /** 收掉 {@link #grantCasterBuffs} 挂的修饰器；玩家不在线或已死都安全。 */
    public static void revokeCasterBuffs(ServerLevel level, @Nullable UUID ownerUUID) {
        if (ownerUUID == null) {
            return;
        }
        if (level.getEntity(ownerUUID) instanceof Player player) {
            removeModifier(player, Attributes.ENTITY_INTERACTION_RANGE, REACH_MODIFIER_ID);
            removeModifier(player, Attributes.ATTACK_SPEED, ATTACK_SPEED_MODIFIER_ID);
        }
    }

    /**
     * 挂「×2」修饰符：1.20.1 的 {@code Operation.MULTIPLY_TOTAL} + amount 1.0 等价于
     * 1.21.1 的 {@code ADD_MULTIPLIED_TOTAL} + amount 1.0（最终值 ×(1+1)）；
     * record 构造没有 name 参数，名字信息由 id 承担。
     */
    private static void applyDoubling(Player player, Holder<Attribute> attribute, ResourceLocation id) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        instance.removeModifier(id);
        instance.addTransientModifier(
                new AttributeModifier(id, 1.0D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static void removeModifier(Player player, Holder<Attribute> attribute, ResourceLocation id) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) {
            instance.removeModifier(id);
        }
    }

    /** 飞行阶段：光环内（除施法者）的生物被沿飞行方向顶出去、减速，并按节奏吃伤害。 */
    public static void applyMantaAura(ServerLevel level, StormMantaEntity manta) {
        LivingEntity owner = manta.owner();
        Vec3 dir = manta.direction();
        AABB box = manta.getBoundingBox().inflate(StormMantaEntity.AURA_RADIUS);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
                target -> target.isAlive() && target != owner && !target.isSpectator());
        if (targets.isEmpty()) {
            return;
        }
        DamageSource source = level.damageSources().indirectMagic(manta, owner);
        boolean hurtTick = manta.tickCount % DAMAGE_INTERVAL == 0;
        for (LivingEntity target : targets) {
            // ??? + ???????????????????"?"????
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOW_TICKS, SLOW_AMPLIFIER, false, false));
            if (hurtTick && damagePlayerSpell(owner, target, source, DAMAGE)) {
                level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_SPLASH,
                        SoundSource.PLAYERS, 0.5F, 1.5F);
            }
        }
    }

    /** 漩涡阶段：范围内生物被沿切线甩动、被向心拉近、减速，并按节奏吃伤害。 */
    public static void applyWhirlpool(ServerLevel level, StormWhirlpoolEntity pool) {
        Vec3 center = pool.position();
        AABB box = new AABB(center, center).inflate(StormWhirlpoolEntity.RADIUS + 0.5D);
        UUID owner = pool.ownerUUID();
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, box,
                target -> target.isAlive() && !target.isSpectator()
                        && !(target.getUUID().equals(owner)));
        if (targets.isEmpty()) {
            return;
        }
        // 归因必须写施法者：击杀回蓝、成就、玩家击杀统计都靠 source.getEntity() 认人。
        ServerPlayer caster = casterOf(level, owner);
        DamageSource source = level.damageSources().indirectMagic(pool, caster);
        boolean hurtTick = pool.tickCount % DAMAGE_INTERVAL == 0;
        for (LivingEntity target : targets) {
            Vec3 offset = target.position().subtract(center);
            double distSqr = offset.x * offset.x + offset.z * offset.z;
            if (distSqr > StormWhirlpoolEntity.RADIUS * StormWhirlpoolEntity.RADIUS || distSqr < 1.0E-4D) {
                continue;
            }
            double dist = Math.sqrt(distSqr);
            Vec3 radial = new Vec3(offset.x / dist, 0.0D, offset.z / dist);
            Vec3 tangent = new Vec3(-radial.z, 0.0D, radial.x);
            // 外沿甩得凶、中心拉得狠：越靠外切向越大，越靠里向心越大。
            double swirl = POOL_SWIRL * Math.min(1.0D, dist / StormWhirlpoolEntity.RADIUS);
            Vec3 dv = tangent.scale(swirl).subtract(radial.scale(POOL_PULL));
            if (dv.length() > POOL_MAX_DV) {
                dv = dv.normalize().scale(POOL_MAX_DV);
            }
            target.setDeltaMovement(target.getDeltaMovement().add(dv));
            target.hurtMarked = true;
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOW_TICKS, SLOW_AMPLIFIER, false, false));
            if (hurtTick) {
                // 无视无敌帧：清零后再打，打完再清零。前者保证每 10 tick 必定结一次账，
                // 后者避免领域把目标的无敌帧一直占着、让玩家自己的攻击被吞。
                target.invulnerableTime = 0;
                boolean hit = damagePlayerSpell(caster, target, source, DAMAGE);
                target.invulnerableTime = 0;
                if (hit) {
                    level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_SPLASH,
                            SoundSource.PLAYERS, 0.4F, 1.2F);
                }
            }
        }
    }

    /**
     * 领域伤害的唯一出口。
     *
     * <p>有施法者时必须走 {@link SpellDamageUtil}：它会在落地前 post {@code MagicDamageEvent}，
     * 法强（{@code spell_power}）与法杖品阶的加成只在那条链上生效；直接
     * {@code target.hurt(...)} 会整段绕过，玩家会看到"法强没用"。</p>
     */
    private static boolean damagePlayerSpell(@Nullable LivingEntity caster, LivingEntity target,
                                             DamageSource source, float amount) {
        if (caster instanceof ServerPlayer player) {
            return SpellDamageUtil.hurtVanilla(target, source, ItemStack.EMPTY, player, amount);
        }
        return target.hurt(source, amount);
    }

    /** 漩涡只留了施法者 UUID，这里解析回玩家（离线/换维度后拿不到就返回 null）。 */
    @Nullable
    private static ServerPlayer casterOf(ServerLevel level, @Nullable UUID id) {
        if (id == null || level.getServer() == null) {
            return null;
        }
        return level.getServer().getPlayerList().getPlayer(id);
    }
}
