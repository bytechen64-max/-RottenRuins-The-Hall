package org.bytechen.rottenruins.content.combat.slash.withered;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import org.bytechen.rottenruins.api.combat.slash.SlashSpec;
import org.bytechen.rottenruins.api.combat.slash.SlashTrail;

/**
 * 凋零之刃的挥砍声明与数值开关。
 *
 * <p>基础伤害不在这里：它来自武器自身的属性（与钻石剑同级），
 * 本类只声明体积、节奏、刀光，以及「凋零概率 / 头颅间隔」这些可调常量，
 * 方便以后单点调整而不用碰物品类。</p>
 *
 * <p>刀光是<b>粒子刀光</b>：{@link #PARTICLE_TRAIL} 这个渲染器 key 由客户端
 * {@code WitheredParticleTrail} 注册，用凋零／灵魂粒子沿切割弧线铺出轨迹；
 * 内置网格刀光检测到同 key 已有渲染器会自动让位，两者不会叠加。
 * 这里 {@link SlashTrail} 的 {@code radius} / {@code width} 被当成弧面的
 * 外半径与刃带宽度（外 3.8 格、内含 1.7 格），颜色留给工具链做色卡。</p>
 */
public final class WitheredBladeSlash {
    /** 每次命中施加凋零的概率。 */
    public static final float WITHER_CHANCE = 0.30F;
    /** 凋零持续时间：3 秒。 */
    public static final int WITHER_TICKS = 60;
    /** 凋零等级：0 = 凋零 I。 */
    public static final int WITHER_AMPLIFIER = 0;
    /** 每挥砍这么多刀，朝面向方向甩出一颗蓝色凋零头颅。 */
    public static final int SWINGS_PER_SKULL = 5;
    /**
     * 头颅飞行速度：每 tick 加速度（power）。
     *
     * <p>蓝色头颅惯性 0.73，稳态速度 ≈ {@code power × 2.7} 格/tick。原版构造器把 power
     * 归一化死在 0.1（约 0.27 格/tick、5 格/秒），这里给 0.30 → 约 0.81 格/tick
     * （约 16 格/秒，接近原版三倍）。往上调到 0.6 左右还行，再高就开始有"瞬移"感。</p>
     */
    public static final double SKULL_POWER = 0.30D;
    /** 粒子刀光的渲染器 key（客户端 {@code WitheredParticleTrail} 注册同名 key）。 */
    public static final ResourceLocation PARTICLE_TRAIL = SlashTrail.id("withered_particles");

    public static final SlashSpec SPEC = SlashSpec.builder()
            /* 体积与云顶之剑同一档，只是刀身更宽一点。 */
            .range(3.8, 0, 128, 1.05)
            /* 12 tick 冷却贴近钻石剑 1.6 攻速的手感，命中窗口仍在挥砍中段。 */
            .timing(12, 11, 0.47F)
            .damage(1, 0.4F, 16, 1)
            .sounds(SoundEvents.PLAYER_ATTACK_SWEEP, SoundEvents.PLAYER_ATTACK_STRONG, 0.9F, 0.9F)
            .trail(new SlashTrail(PARTICLE_TRAIL, SlashTrail.DEFAULT_TEXTURE, 0xFF6FA8DC, 1.7F, 3.8F, 4))
            .build();

    private WitheredBladeSlash() {}
}
