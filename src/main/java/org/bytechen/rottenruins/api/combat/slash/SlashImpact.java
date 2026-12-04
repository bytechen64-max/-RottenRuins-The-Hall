package org.bytechen.rottenruins.api.combat.slash;

/**
 * 一次结算窗口：在主动画时长的 {@code progress} 处对当前扇形／棱柱内的目标结算一次。
 *
 * <p>一把武器可以有多段窗口（例如“轻-轻-重”三连），每段有自己的伤害倍率与是否参与暴击判定。
 * 多段窗口之间的间隔若短于目标无敌帧，引擎会在该段结算前清一次无敌帧，保证真的能连上。</p>
 *
 * @param progress         本段命中时刻，相对主动画时长的比例，(0,1)
 * @param damageMultiplier 本段在武器伤害上的额外倍率，可小于 1 做“轻击”
 * @param critical         本段是否参与暴击判定；为 false 时该段固定按普通伤害结算
 */
public record SlashImpact(float progress, float damageMultiplier, boolean critical) {
    public SlashImpact {
        if (!Float.isFinite(progress + damageMultiplier) || progress <= 0 || progress >= 1
                || damageMultiplier < 0 || damageMultiplier > 16) {
            throw new IllegalArgumentException("Invalid slash impact");
        }
    }

    /** 单段满倍率、可暴击的默认窗口。 */
    public static SlashImpact of(float progress) {
        return new SlashImpact(progress, 1.0F, true);
    }
}
