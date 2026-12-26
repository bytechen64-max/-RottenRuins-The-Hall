package org.bytechen.rottenruins.client.entity.layer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.api.combat.slash.SlashTrail;
import org.bytechen.rottenruins.client.combat.slash.trail.anchors.SlashEffect;
import org.bytechen.rottenruins.client.combat.slash.trail.anchors.TrackedSlashTrails;
import org.bytechen.rottenruins.client.entity.IGeoLayerProvider;
import org.bytechen.rottenruins.client.entity.IGeoModelBehavior;
import org.bytechen.rottenruins.client.entity.model.GeoBaseModel;
import org.bytechen.rottenruins.client.entity.render.GeoBaseRender;
import org.bytechen.rottenruins.client.rend.glint.ShaderPackDetector;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.apostle.CollapsarEntity;
import org.joml.Vector3d;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.animation.AnimationState;

/** Track pivots during the main GeckoLib pass, before the emissive layer replays the model. */
public final class CollapsarBladeLayer implements IGeoModelBehavior, IGeoLayerProvider {
    private static final String ROOT = "Waist", GRIP = "B", TIP = "A";
    private static final double MIN_SPEED = 0.35; // blocks per tick in Waist space
    private static final double GRACE_TICKS = 2.5;
    private static final SlashTrail WHITE = new SlashTrail(SlashTrail.SHADER, SlashTrail.DEFAULT_TEXTURE,
            0xFFFFFFFF, 1, 1, 5);
    private static final SlashEffect EFFECT = new SlashEffect("shader", WHITE.texture().toString(), "inherit",
            .96F, 1.45F, 1, .025F, WHITE.lifetimeTicks(), .05F, .58F, .52F, .22F,
            1.2F, 1.3F, 0, 0, 0, 0);

    @Override
    public void onModelCustomAnimations(GeoBaseModel<?> model, LivingEntity entity, long id, AnimationState<?> state) {
        model.getBone(ROOT).ifPresent(bone -> bone.setTrackingMatrices(true));
        model.getBone(GRIP).ifPresent(bone -> bone.setTrackingMatrices(true));
        model.getBone(TIP).ifPresent(bone -> bone.setTrackingMatrices(true));
    }

    @Override
    public void renderAdditionalLayer(GeoBaseRender<?> renderer, LivingEntity entity, BakedGeoModel bakedModel,
                                      RenderType renderType, MultiBufferSource source, VertexConsumer buffer,
                                      PoseStack poses, float partialTick, int light, int overlay) {
        if (ShaderPackDetector.isShadowPass() || entity.level() != Minecraft.getInstance().level) return;
        if (!(entity instanceof CollapsarEntity boss) || !boss.isAlive() || boss.isInvisible()
                || boss.renderScale(partialTick).x < 1 || boss.getBurstScale(partialTick) != 1) {
            TrackedSlashTrails.clearBoneTrail(entity);
            return;
        }
        var model = renderer.getGeoModel();
        GeoBone root = model.getBone(ROOT).orElse(null);
        GeoBone grip = model.getBone(GRIP).orElse(null);
        GeoBone tip = model.getBone(TIP).orElse(null);
        if (root == null || grip == null || tip == null || !root.isTrackingMatrices()
                || !grip.isTrackingMatrices() || !tip.isTrackingMatrices()) {
            TrackedSlashTrails.clearBoneTrail(entity);
            return;
        }

        // GeckoLib's world matrix uses the un-interpolated entity position. Use the actual
        // render position plus local offsets, keeping the world translation in doubles.
        Vec3 pos = entity.getPosition(partialTick);
        Vector3d worldGrip = grip.getLocalPosition().add(pos.x, pos.y, pos.z);
        Vector3d worldTip = tip.getLocalPosition().add(pos.x, pos.y, pos.z);
        TrackedSlashTrails.boneTrail(entity, WHITE, EFFECT, MIN_SPEED, GRACE_TICKS).sample(
                entity.level().getGameTime() + (double) partialTick, root.getModelSpaceMatrix(),
                grip.getModelSpaceMatrix(), tip.getModelSpaceMatrix(), worldGrip, worldTip);
    }
}
