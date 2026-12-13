package org.bytechen.rottenruins.api.render;

import net.minecraft.world.phys.Vec3;

/**
 * 渲染期各向异性缩放：x / y / z 用不同比例，供「收窄拉长」「压扁」这类纯视觉形变使用。
 *
 * <p>只作用于渲染矩阵（以实体脚底为原点），碰撞箱、命中判定都不受影响。返回值按 {@code (1,1,1)}
 * 表示不缩放；实现方应当允许 {@code partialTick} 用于插值，避免高速形变看起来一顿一顿。</p>
 */
public interface IRenderScale {
    Vec3 renderScale(float partialTick);
}
