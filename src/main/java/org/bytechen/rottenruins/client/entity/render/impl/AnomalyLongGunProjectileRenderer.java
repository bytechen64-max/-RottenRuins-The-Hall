package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.client.entity.model.GeoProjectileModel;
import org.bytechen.rottenruins.content.anomaly.AnomalyLongGunProjectile;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 异常弹丸渲染器 —— 让模型长轴始终对准飞行方向。
 *
 * <h3>为什么不用实体自身的 yaw/pitch</h3>
 * <p>{@code GeoEntityRenderer} 渲染非生物实体时<b>完全不使用</b> {@code entityYaw / xRot}
 * （它们只被拿去做动画的 {@code EntityModelData}），所以"给实体设朝向"这条路对
 * GeckoLib 投射物无效 —— 之前无论朝哪打都一样，就是因为没有别的东西读这两个值。
 * 这里改成直接用客户端实体自己的速度方向（出生包就带着
 * {@code f_131461_/f_131462_/f_131463_} 三个分量），速度为零时再退回同步字段
 * {@link AnomalyLongGunProjectile#aimYaw()} / {@link AnomalyLongGunProjectile#aimPitch()}
 * （发射瞬间由玩家视角写入）。</p>
 *
 * <h3>旋转怎么叠</h3>
 * <p>此时 {@code PoseStack} 里只有平移到实体位置，没有任何朝向旋转，
 * 所以直接用 {@link Quaternionf#rotationTo} 把模型自身的 -Z（模型空间里的"弹头朝向"）
 * 转到飞行方向，朝东朝西、朝上朝下都对得上。</p>
 */
public final class AnomalyLongGunProjectileRenderer extends GeoEntityRenderer<AnomalyLongGunProjectile> {

    /** 模型空间里的弹头方向（Bedrock 模型一律以 -Z 为正面）。 */
    private static final Vector3f MODEL_FORWARD = new Vector3f(0.0F, 0.0F, -1.0F);

    public AnomalyLongGunProjectileRenderer(EntityRendererProvider.Context context) {
        super(context, new GeoProjectileModel<AnomalyLongGunProjectile>());
    }

    @Override
    public void render(AnomalyLongGunProjectile entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        // GeoEntityRenderer 对非生物实体不做任何朝向旋转（entityYaw 只被拿去算动画数据），
        // 所以这里不需要"先逆掉再转"：姿态此时只有平移，直接把模型 -Z 转到飞行方向即可。
        Vector3f direction = flightDirection(entity);
        if (direction != null) {
            poseStack.mulPose(new Quaternionf().rotationTo(MODEL_FORWARD, direction));
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }

    /** 飞行方向：优先用客户端实体自己的速度（出生包 f_131461_ 等三个分量带过来了），速度为零时退回发射视角。 */
    private static Vector3f flightDirection(AnomalyLongGunProjectile entity) {
        Vec3 motion = entity.getDeltaMovement();
        if (motion.lengthSqr() > 1.0E-8D) {
            return new Vector3f((float) motion.x, (float) motion.y, (float) motion.z).normalize();
        }
        return aimDirection(entity);
    }

    /** 玩家视角 yaw/pitch → 单位方向向量；与 {@code Entity#getLookAngle} 同一套换算。 */
    private static Vector3f aimDirection(AnomalyLongGunProjectile entity) {
        double yaw = Math.toRadians(entity.aimYaw());
        double pitch = Math.toRadians(entity.aimPitch());
        double horizontal = Math.cos(pitch);
        Vector3f direction = new Vector3f(
                (float) (-Math.sin(yaw) * horizontal),
                (float) (-Math.sin(pitch)),
                (float) (Math.cos(yaw) * horizontal));
        return direction.lengthSquared() < 1.0E-6F ? null : direction.normalize();
    }
}
