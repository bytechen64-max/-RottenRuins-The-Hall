package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.CrystalDomeEntity;
import org.joml.Matrix4f;

/** 玻璃穹顶：48 片棱面，逐面平面着色 + 镜面高光。 */
public class CrystalDomeRenderer extends EntityRenderer<CrystalDomeEntity> {

    private static final int SEGMENTS = 8;
    private static final int RINGS = 6;
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    public static final RenderType GLASS = RenderType.lightning();

    public CrystalDomeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(CrystalDomeEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       net.minecraft.client.renderer.MultiBufferSource buffers, int packedLight) {
        float radius = (float) entity.radius();
        if (radius <= 0.05F) {
            return;
        }
        Vec3 start = entity.getPosition(partialTick);
        poseStack.pushPose();
        poseStack.translate(-start.x, -start.y, -start.z);
        poseStack.translate(entity.getX(), entity.getY(), entity.getZ());
        Matrix4f matrix = poseStack.last().pose();
        var buffer = buffers.getBuffer(GLASS);
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double vx = eye.x - entity.getX();
        double vy = eye.y - (entity.getY() + radius * 0.5D);
        double vz = eye.z - entity.getZ();
        double vLen = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (vLen < 1.0E-4D) {
            vLen = 1.0D;
        }
        drawSphere(buffer, matrix, radius, partialTick + entity.tickCount,
                (float) (1.0D - radius / CrystalDomeEntity.RADIUS),
                (float) (vx / vLen), (float) (vy / vLen), (float) (vz / vLen));
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffers, packedLight);
    }

    private void drawSphere(com.mojang.blaze3d.vertex.VertexConsumer buffer, Matrix4f matrix, float radius,
                            float time, float growFade, float viewX, float viewY, float viewZ) {
        float fade = 1.0F - Math.min(1.0F, growFade);
        for (int ring = 0; ring < RINGS; ring++) {
            double phi0 = Math.PI * ring / RINGS - Math.PI / 2.0D;
            double phi1 = Math.PI * (ring + 1) / RINGS - Math.PI / 2.0D;
            for (int seg = 0; seg < SEGMENTS; seg++) {
                double theta0 = Math.PI * 2.0D * seg / SEGMENTS + time * 0.01D;
                double theta1 = Math.PI * 2.0D * (seg + 1) / SEGMENTS + time * 0.01D;
                double phiM = (phi0 + phi1) * 0.5D;
                double thetaM = (theta0 + theta1) * 0.5D;
                float nx = (float) (Math.cos(phiM) * Math.cos(thetaM));
                float ny = (float) Math.sin(phiM);
                float nz = (float) (Math.cos(phiM) * Math.sin(thetaM));
                // 5 档量化：每片棱面有明确明暗台阶
                float lit = Math.max(0.0F, nx * 0.42F + ny * 0.70F + nz * 0.55F);
                float step = (float) (Math.floor(lit * 5.0D) / 5.0D);
                // 每片随机反射增益，避免相邻面亮度完全一致
                float gain = 0.82F + 0.34F * (float) Math.abs(
                        Math.sin(nx * 12.9898D + ny * 78.233D + nz * 37.719D));
                // 镜面：半程向量 = 法向 + 视线，指数拉高做出亮片
                float hx = nx + viewX;
                float hy = ny + viewY;
                float hz = nz + viewZ;
                float hLen = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
                float spec = 0.0F;
                if (hLen > 1.0E-4F) {
                    float ndh = Math.max(0.0F, (nx * hx + ny * hy + nz * hz) / hLen);
                    spec = (float) Math.pow(ndh, 40.0D);
                }
                float surface = (0.08F + 0.58F * step) * gain;
                float r = surface + 0.94F * spec;
                float g = surface + 0.96F * spec;
                float b = surface + 1.00F * spec;
                float alpha = (0.22F + 0.18F * step + 0.58F * spec) * (0.35F + 0.65F * fade);
                quad(buffer, matrix, radius, phi0, phi1, theta0, theta1, r, g, b, alpha);
            }
        }
    }

    private void quad(com.mojang.blaze3d.vertex.VertexConsumer buffer, Matrix4f matrix, float radius,
                      double phi0, double phi1, double theta0, double theta1,
                      float r, float g, float b, float alpha) {
        vertex(buffer, matrix, radius, phi0, theta0, r, g, b, alpha);
        vertex(buffer, matrix, radius, phi1, theta0, r, g, b, alpha);
        vertex(buffer, matrix, radius, phi1, theta1, r, g, b, alpha);
        vertex(buffer, matrix, radius, phi0, theta1, r, g, b, alpha);
    }

    private void vertex(com.mojang.blaze3d.vertex.VertexConsumer buffer, Matrix4f matrix, float radius,
                        double phi, double theta, float r, float g, float b, float alpha) {
        float x = (float) (radius * Math.cos(phi) * Math.cos(theta));
        float y = (float) (radius * Math.sin(phi));
        float z = (float) (radius * Math.cos(phi) * Math.sin(theta));
        buffer.vertex(matrix, x, y, z).color(r, g, b, alpha).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(CrystalDomeEntity entity) {
        return WHITE;
    }
}
