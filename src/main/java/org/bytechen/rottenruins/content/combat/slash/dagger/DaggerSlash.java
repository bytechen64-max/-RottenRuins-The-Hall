package org.bytechen.rottenruins.content.combat.slash.dagger;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import org.bytechen.rottenruins.api.combat.slash.*;

/**
 * 匕首的突刺：直线棱柱判定、冷却短、目标少，命中附着纳酸，连段逐段加重。
 *
 * <p>匕首不适合扇形挥砍（固定冷却 + 大范围会把它变成弱化版剑），所以这里用
 * {@link SlashShape#THRUST}：只沿视线贯穿，目标上限 2，靠高频率与连段倍率拿输出。
 * 命中效果（凋亡）由武器自己在 {@code onSlashHit} 里挂，不依赖 {@code hurtEnemy}。</p>
 */
public final class DaggerSlash {
    /**
     * 双段突刺：同一刀里两个结算窗口（0.30 与 0.72），配合 6 tick 主动画就是“一送一收”的两下短刺。
     * 单段倍率刻意压到 0.62 / 0.52，两段合计 1.14 ≈ 原来单段的输出，差别在于多掷一次凋亡与附着。
     */
    public static final SlashSpec SPEC = SlashSpec.builder()
            .range(2.9, 0, 10, 0.5)
            .thrust(0.38)
            .timing(8, 6, 0.3F)
            .impacts(new SlashImpact(0.3F, 0.62F, true), new SlashImpact(0.72F, 0.52F, true))
            .damage(0.9F, 0.12F, 2, 1)
            .element(SlashElement.ACID, 2)
            .combo(24, SlashPose.UPPER_RIGHT_TO_LOWER_LEFT, SlashPose.RIGHT_TO_LEFT)
            .sounds(SoundEvents.PLAYER_ATTACK_SWEEP, SoundEvents.PLAYER_ATTACK_STRONG, 0.6F, 1.35F)
            .trail(new SlashTrail(SlashTrail.SHADER, SlashTrail.DEFAULT_TEXTURE, 0xFFB6FF9E, 0.4F, 1.6F, 6))
            .build();

    private DaggerSlash() {}

    /** 四段一套：第 n 段 ×(1 + 0.1n)，最高 ×1.3，鼓励连续突刺。 */
    public static float comboMultiplier(int comboIndex) {
        return 1.0F + 0.1F * Math.floorMod(comboIndex, 4);
    }

    /**
     * 连招派生：后退/潜行时改走反手撩刺，冲刺时走高位的斜下突刺，其余按连段循环。
     * 全部读服务端已知的玩家状态（潜行、冲刺），不需要新的客户端输入包。
     */
    public static SlashPose selectPose(net.minecraft.world.entity.player.Player player, SlashSpec spec, int comboIndex) {
        if (player.isShiftKeyDown()) return SlashPose.UPPER_RIGHT_TO_LOWER_LEFT;
        if (player.isSprinting()) return SlashPose.UPPER_LEFT_TO_LOWER_RIGHT;
        return spec.poses().get(Math.floorMod(comboIndex, spec.poses().size()));
    }
}
