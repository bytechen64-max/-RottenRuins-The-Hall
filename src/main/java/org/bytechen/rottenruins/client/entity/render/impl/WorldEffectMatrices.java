package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Matrices for effects whose vertex shaders accept positions already in view space. */
final class WorldEffectMatrices {
    private WorldEffectMatrices() {}

    static PoseStack worldToView(RenderLevelStageEvent event) {
        PoseStack pose = new PoseStack();
        pose.mulPose(event.getModelViewMatrix());
        Vec3 camera = event.getCamera().getPosition();
        pose.translate(-camera.x, -camera.y, -camera.z);
        return pose;
    }

    static Matrix4f captureProjection() {
        return new Matrix4f(RenderSystem.getProjectionMatrix());
    }

    static final class ProjectionScope implements AutoCloseable {
        private final Matrix4f previous = captureProjection();
        private final VertexSorting sorting = RenderSystem.getVertexSorting();

        void use(Matrix4f projection) {
            RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
        }

        @Override
        public void close() {
            RenderSystem.setProjectionMatrix(previous, sorting);
        }
    }
}
