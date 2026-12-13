package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.client.rend.glint.LateOutlineRenderState;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** Replays world-space effects on the composed scene using their captured view and projection. */
public final class CrimsonVowLateRenderQueue {

    private CrimsonVowLateRenderQueue() {}

    private record FieldEntry(CrimsonVowFieldRenderer.Params params, Matrix4f view,
                              float[] basis, Vec3 camera, Matrix4f projection) {}

    private static final List<FieldEntry> FIELDS = new ArrayList<>();
    private static final List<ChargeEntry> CHARGES = new ArrayList<>();

    private record ChargeEntry(CrimsonVowChargeRenderer.Snapshot snapshot, Matrix4f view,
                               Matrix4f projection) {}

    public static void enqueueField(CrimsonVowFieldRenderer.Params params,
                                    Matrix4f view, float[] basis, Vec3 camera) {
        FIELDS.add(new FieldEntry(params, new Matrix4f(view), basis.clone(), camera,
                WorldEffectMatrices.captureProjection()));
    }

    public static void enqueueCharge(CrimsonVowChargeRenderer.Snapshot snapshot, Matrix4f view) {
        if (snapshot == null || !snapshot.valid) return;
        CHARGES.add(new ChargeEntry(snapshot, new Matrix4f(view), WorldEffectMatrices.captureProjection()));
    }
    /** 由 {@code CosmicAfterLevelMixin} 在 场景合成之后 调用。 */
    public static void renderAll() {
        if (FIELDS.isEmpty() && CHARGES.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            clear();
            return;
        }

        LateOutlineRenderState.prepareMainTargetPass();

        try (var projection = new WorldEffectMatrices.ProjectionScope()) {
            if (!FIELDS.isEmpty()) ShockwaveRenderer.doSceneCopy();
            for (FieldEntry e : FIELDS) {
                projection.use(e.projection());
                RenderSystem.disableScissor();
                CrimsonVowFieldRenderer.drawAllDeferred(e.params(), e.view(), e.basis(), e.camera());
            }
            for (ChargeEntry e : CHARGES) {
                projection.use(e.projection());
                RenderSystem.disableScissor();
                CrimsonVowChargeRenderer.draw(e.snapshot(), e.view(), mc.level);
            }
        } finally {
            LateOutlineRenderState.finishMainTargetPass();
            clear();
        }
    }

    private static void clear() {
        FIELDS.clear();
        CHARGES.clear();
    }
}
