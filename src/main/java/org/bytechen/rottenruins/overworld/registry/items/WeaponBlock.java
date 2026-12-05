package org.bytechen.rottenruins.overworld.registry.items;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.api.IBlockingWeapon;
import org.bytechen.rottenruins.gameplay.combat.slash.SlashParry;

/**
 * IBlockingWeapon 共用的格挡结算：减伤走倍率而非 invulnerableTime；正面判定取点积 > 0（90°），无来源伤害不算格挡。
 *
 * <p>顺手做弹反：上手 {@code parryWindowTicks()} 之内挡下的攻击视为完美格挡，再减半并给玩家的下一刀挥砍
 * 一次伤害加成（{@link SlashParry}）。窗口与倍率由武器声明，这里只做判定与派发。</p>
 */
public final class WeaponBlock {

    /** 完美格挡在普通格挡减伤之上的额外乘算。 */
    public static final float PARRY_REDUCTION = 0.5F;

    private WeaponBlock() {}

    private static boolean frontalOnly(IBlockingWeapon weapon) {
        return weapon.blockOnlyFrontal();
    }

    /** 事件入口：格挡中的玩家受到的（正面）伤害打折并派发 onBlockedHit；只对玩家生效以免影响刷怪/AI 平衡。 */
    public static float mitigate(LivingEntity entity, DamageSource source, float amount) {
        if (amount <= 0f) return amount;
        if (!(entity instanceof Player)) return amount;

        IBlockingWeapon weapon = IBlockingWeapon.blockingWeapon(entity);
        if (weapon == null) return amount;
        if (frontalOnly(weapon) && !isFrontal(entity, source)) return amount;

        int held = IBlockingWeapon.heldTicks(entity);
        boolean parried = weapon.parryWindowTicks() > 0 && held <= weapon.parryWindowTicks();

        float reduced = amount * weapon.blockDamageMultiplier();
        if (parried) {
            reduced *= PARRY_REDUCTION;
            grantParry(entity, weapon, source, amount, held);
        }

        // 挡下之后派发回调（内部还会处理提示 / 粒子 / 兜底音效）
        IBlockingWeapon.notifyBlockedHit(entity, source, amount, reduced);

        return reduced;
    }

    /** 弹反奖励只给服务端玩家：格挡减免本身两端同构，但奖励账本在服务端。 */
    private static void grantParry(LivingEntity entity, IBlockingWeapon weapon, DamageSource source,
                                   float original, int held) {
        if (entity.level().isClientSide()) return;
        weapon.onParried(entity.getUseItem(), entity.level(), (Player) entity, source, original, held);
        if (entity instanceof ServerPlayer player) {
            SlashParry.grant(player, weapon.parryDamageMultiplier(), weapon.parryBonusTicks());
        }
        if (entity.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CRIT,
                    entity.getX(), entity.getY() + entity.getBbHeight() * 0.6, entity.getZ(),
                    12, 0.3, 0.3, 0.3, 0.1);
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.9F);
        }
    }

    public static boolean isFrontal(LivingEntity entity, DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker == null) return false;

        Vec3 from;
        Vec3 src = source.getSourcePosition();
        from = (src != null) ? src : attacker.position();

        Vec3 toSource = from.subtract(entity.position());
        Vec3 flat = new Vec3(toSource.x, 0.0, toSource.z);
        if (flat.lengthSqr() < 1.0e-6) {
            // 来源就在脚下/重叠：无法判定方向，按"挡不住"处理，避免贴脸时白送减伤
            return false;
        }
        Vec3 look = entity.getLookAngle();
        Vec3 flatLook = new Vec3(look.x, 0.0, look.z);
        if (flatLook.lengthSqr() < 1.0e-6) return false;

        return flat.normalize().dot(flatLook.normalize()) > 0.0;
    }
}
