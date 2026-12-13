package org.bytechen.rottenruins.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.bytechen.rottenruins.overworld.registry.RegisterEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 凋亡（APOPTOSIS）时跳过两条自然回血分支（含它们的回血消耗度）。
 *
 * <p><b>1.21.1 的改动</b>：{@code FoodData.tick(Player)} 里 {@code player.isHurt()}
 * 出现<b>两次</b>（快回血 {@code foodLevel >= 20} 与慢回血 {@code foodLevel >= 18}），
 * 而 {@code @Redirect} 默认只接受唯一命中 —— 不指定 ordinal 会在加载期直接抛
 * "Multiple @Redirect"。这里用 {@code ordinal = 0} / {@code ordinal = 1} 各接一处，
 * 保证两条分支都被拦住，行为与 1.20.1 原实现一致。</p>
 */
@Mixin(FoodData.class)
public abstract class FoodDataMixin {

    // 1.21.1：@Redirect 没有 ordinal 成员（ordinal 属于 @At）；hasEffect 收 Holder<MobEffect>，不要 .get()
    @Redirect(method = "tick", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/entity/player/Player;isHurt()Z"))
    private boolean rottenRuins$canRegenerateFast(Player player) {
        return !player.hasEffect(RegisterEffect.APOPTOSIS) && player.isHurt();
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/entity/player/Player;isHurt()Z"))
    private boolean rottenRuins$canRegenerateSlow(Player player) {
        return !player.hasEffect(RegisterEffect.APOPTOSIS) && player.isHurt();
    }
}
