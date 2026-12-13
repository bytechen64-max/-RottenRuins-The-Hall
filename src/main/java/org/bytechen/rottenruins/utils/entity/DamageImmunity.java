package org.bytechen.rottenruins.utils.entity;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * 技能伤害的目标豁免判定。
 *
 * <p>创造与旁观玩家不该被任何「直接写血量」的技能伤到 —— 原版 {@code hurt()} 自己会拦，
 * 但走 {@code setHealth} 的改血路径绕过了那层判定，所以这里集中给出白名单式检查，
 * 让所有改血入口共用同一份规则。</p>
 */
public final class DamageImmunity {

    private DamageImmunity() {}

    /** 该实体是否免于技能改血：创造模式玩家、旁观玩家、旁观生物。 */
    public static boolean isImmune(@Nullable Entity entity) {
        if (entity == null) {
            return true;
        }
        if (entity instanceof Player player) {
            return player.isCreative() || player.isSpectator();
        }
        return entity.isSpectator();
    }
}
