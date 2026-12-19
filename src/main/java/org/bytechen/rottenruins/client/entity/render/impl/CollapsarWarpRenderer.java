package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.client.rend.glint.HeldItemOutlineCompat;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.apostle.CollapsarEntity;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** 坍缩使徒瞬移时的周边空间扭曲，由 CollapsarHaloRenderer 调用，着色器与延迟回放复用 ApostleSlashWarp。 */
public final class CollapsarWarpRenderer {

    private CollapsarWarpRenderer() {}

    public static void render(PoseStack poseStack, float partialTick, Vec3 camera) {
        if (HeldItemOutlineCompat.isOculusShadowPass()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        List<CollapsarEntity> warps = new ArrayList<>(2);
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof CollapsarEntity collapsar && collapsar.warpDistortionAlpha(partialTick) > 0.01F) {
                warps.add(collapsar);
            }
        }
        if (warps.isEmpty()) return;
        boolean defer = HeldItemOutlineCompat.isOculusShaderPackActive();
        if (!defer) ShockwaveRenderer.doSceneCopy();
        for (CollapsarEntity collapsar : warps) {
            float radius = collapsar.warpDistortionRadius(partialTick);
            float alpha = collapsar.warpDistortionAlpha(partialTick);
            float progress = collapsar.warpDistortionProgress(partialTick);
            double x = Mth.lerp(partialTick, collapsar.xo, collapsar.getX());
            double y = Mth.lerp(partialTick, collapsar.yo, collapsar.getY()) + collapsar.getBbHeight() * 0.5D;
            double z = Mth.lerp(partialTick, collapsar.zo, collapsar.getZ());
            poseStack.pushPose();
            poseStack.translate(x - camera.x, y - camera.y, z - camera.z);
            poseStack.scale(radius, radius, radius);
            Matrix4f pose = new Matrix4f(poseStack.last().pose());
            Matrix3f normal = new Matrix3f(poseStack.last().normal());
            poseStack.popPose();
            if (defer) {
                ApostleSlashWarpQueue.enqueue(pose, normal, radius, alpha, progress);
            } else {
                ApostleSlashWarp.renderDistortion(pose, normal, radius, alpha, progress);
            }
        }
    }
}
