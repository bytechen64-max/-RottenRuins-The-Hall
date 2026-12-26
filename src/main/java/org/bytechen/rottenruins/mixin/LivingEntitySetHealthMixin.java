package org.bytechen.rottenruins.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.bytechen.rottenruins.utils.health.HealthEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 原版 {@code LivingEntity.setHealth(float)} 的参数入口。
 *
 * <p>把所有直接调用（包括原版 hurt 末尾的 setHealth、其他模组或项目里绕过
 * HealthAccess 的 raw setHealth）在真正写入前送入 HealthEngine 的血量修改事件。
 * 引擎自己派发并写回的调用由内部标记跳过，粘性重试也不会重复触发。</p>
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntitySetHealthMixin {
    @ModifyVariable(method = "setHealth", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float rottenruins$modifySetHealthArgument(float value) {
        if (!((Object) this instanceof ServerPlayer player)) return value;
        return HealthEngine.modifySetterArgument(player, player.getHealth(), value);
    }
}
