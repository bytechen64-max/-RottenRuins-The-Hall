package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.content.armor.CourtCrystalRingItem;
import org.joml.Matrix4f;

public final class CourtCrystalRingRenderer {
    private static final int SEGMENTS = 64;
    private static final float[] X = new float[SEGMENTS + 1];
    private static final float[] Y = new float[SEGMENTS + 1];

    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = 2 * Math.PI * i / SEGMENTS;
            X[i] = (float) Math.cos(angle);
            Y[i] = (float) Math.sin(angle);
        }
    }

    public static void render(PoseStack pose, Camera camera, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var buffers = mc.renderBuffers().bufferSource();
        boolean drawn = false;
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity wearer)) continue;
            if (wearer == camera.getEntity() && mc.options.getCameraType().isFirstPerson()) continue;
            if (wearer.isSpectator() || wearer.isInvisible() || !wearer.isAlive()) continue;
            if (wearer.distanceToSqr(camera.getPosition()) > 64 * 64) continue;
            if (!CourtCrystalRingItem.visibleOn(wearer)) continue;
            Vec3 offset = wearer.getEyePosition(partial).subtract(camera.getPosition());
            pose.pushPose();
            pose.translate(offset.x, offset.y, offset.z);
            // Rotate local +Z onto the look ray before advancing from the eyes.
            pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, wearer.yHeadRotO, wearer.yHeadRot)));
            pose.mulPose(Axis.XP.rotationDegrees(wearer.getViewXRot(partial)));
            // Keep the mesh outside wider snouts while retaining the player offset.
            pose.translate(0, 0, Math.max(0.46, wearer.getBbWidth() * 0.5 + 0.16));
            mesh(buffers.getBuffer(RenderType.lightning()), pose.last().pose());
            pose.popPose();
            drawn = true;
        }
        if (drawn) buffers.endBatch(RenderType.lightning());
    }

    private static void mesh(VertexConsumer out, Matrix4f matrix) {
        // Unlit additive quads around a hollow, diamond-section tube.
        band(out, matrix, .142F, 0, .228F, 0, 12);
        band(out, matrix, .157F, 0, .213F, 0, 24);
        band(out, matrix, .169F, 0, .185F, .016F, 145);
        band(out, matrix, .185F, .016F, .201F, 0, 205);
        band(out, matrix, .201F, 0, .185F, -.016F, 165);
        band(out, matrix, .185F, -.016F, .169F, 0, 235);
    }

    private static void band(VertexConsumer out, Matrix4f matrix, float a, float za,
                             float b, float zb, int alpha) {
        for (int i = 0; i < SEGMENTS; i++) {
            vertex(out, matrix, i, a, za, alpha);
            vertex(out, matrix, i, b, zb, alpha);
            vertex(out, matrix, i + 1, b, zb, alpha);
            vertex(out, matrix, i + 1, a, za, alpha);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, int i, float radius, float z, int alpha) {
        out.vertex(matrix, X[i] * radius, Y[i] * radius, z).color(255, 12, 23, alpha).endVertex();
    }
}
