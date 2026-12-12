package org.bytechen.rottenruins.content.combat.slash.axe;

import net.minecraft.sounds.SoundEvents;
import org.bytechen.rottenruins.api.combat.slash.*;

/**
 * 斧类的劈砍：弧宽、目标少、击退与挑空明显，命中附着热。
 *
 * <p>斧的定位是“一次打两三个、把人推开、第三刀更重”，所以目标数与连段倍率都比剑窄，
 * 冷却更长、耐久每刀 2 点。破盾不写在参数里：引擎按 {@code ItemStack#canDisableShield}
 * 判定，原版斧类天然通过。</p>
 */
public final class AxeSlash {
    /** 多米勒特斧：合金级，第三次劈砍加重。 */
    public static final SlashSpec SPEC = SlashSpec.builder()
            .range(3.5, 0, 108, 1.2)
            .timing(20, 14, 0.46F)
            .damage(0.85F, 0.6F, 4, 2)
            .launch(0.18F)
            .element(SlashElement.HEAT, 3)
            .combo(34, SlashPose.UPPER_LEFT_TO_LOWER_RIGHT, SlashPose.LEFT_TO_RIGHT, SlashPose.RIGHT_TO_LEFT)
            .sounds(SoundEvents.PLAYER_ATTACK_SWEEP, SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 0.8F)
            .trail(new SlashTrail(SlashTrail.SHADER, SlashTrail.DEFAULT_TEXTURE, 0xFFFFC27A, 0.75F, 3.2F, 10))
            .build();

    /** 粗制斧：早期工具，范围与目标数再收一档。 */
    public static final SlashSpec CRUDE_SPEC = SlashSpec.builder()
            .range(3.2, 0, 100, 1.1)
            .timing(24, 16, 0.48F)
            .damage(0.8F, 0.5F, 3, 1)
            .launch(0.14F)
            .element(SlashElement.HEAT, 2)
            .combo(34, SlashPose.UPPER_LEFT_TO_LOWER_RIGHT, SlashPose.RIGHT_TO_LEFT)
            .sounds(SoundEvents.PLAYER_ATTACK_SWEEP, SoundEvents.PLAYER_ATTACK_STRONG, 0.9F, 0.85F)
            .trail(new SlashTrail(SlashTrail.TEXTURE,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("rotten_ruins", "textures/effect/true_copper_slash_crescent.png"),
                    0xFFFFB37A, 0.6F, 2.6F, 8))
            .build();

    private AxeSlash() {}

    /** 三段一套：第三刀 ×1.25，鼓励打完整套而不是一路平推。 */
    public static float comboMultiplier(int comboIndex) {
        return Math.floorMod(comboIndex, 3) == 2 ? 1.25F : 1.0F;
    }

    /**
     * 连招派生：潜行改成反向斜劈（换切割平面），冲刺改成斜下劈，其余按连段循环。
     * 只读服务端已知的玩家状态，不需要额外的输入包。
     */
    public static SlashPose selectPose(net.minecraft.world.entity.player.Player player, SlashSpec spec, int comboIndex) {
        if (player.isShiftKeyDown()) return SlashPose.UPPER_RIGHT_TO_LOWER_LEFT;
        if (player.isSprinting()) return SlashPose.UPPER_LEFT_TO_LOWER_RIGHT;
        return spec.poses().get(Math.floorMod(comboIndex, spec.poses().size()));
    }
}
