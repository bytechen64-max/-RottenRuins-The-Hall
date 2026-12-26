package org.bytechen.rottenruins.client.rend;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.client.fx.ItemFxQuad;
import org.bytechen.rottenruins.client.rend.glint.ShaderPackDetector;
import org.bytechen.rottenruins.core.combat.CollapsarRiftStrike;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A fixed local frame. +Y is up, +Z points back toward the caster at the instant of casting. */
public final class CrimsonRiftEffect {
    private record Cast(Vec3 origin, float rotation, long tick, int impactDelay) {
        boolean isSkill() { return impactDelay > 0; }

        float lifetime() {
            return isSkill() ? RiftTiming.skillDuration(impactDelay) : 20 * RiftTiming.PREVIEW_END;
        }
    }

    private record Frame(Matrix4f clip, Vec3 eye, RiftTiming timing, boolean white, boolean viewerInside) {}
    private static Cast preview;
    private static final Map<UUID, Cast> skillCasts = new HashMap<>();
    private static final List<Frame> pending = new ArrayList<>();
    private static final List<Frame> flashes = new ArrayList<>();
    private static TextureTarget target;

    private CrimsonRiftEffect() {}

    public static void play(Player player, double right) {
        Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
        Vec3 aim = player.position().add(forward.scale(10)).add(-forward.z * right, 0, forward.x * right);
        var floor = player.level().clip(new ClipContext(aim.add(0, 3, 0), aim.add(0, -6, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 origin = floor.getType() == HitResult.Type.BLOCK ? floor.getLocation() : aim;
        preview = new Cast(origin.add(0, 0.035, 0), (float) Math.toRadians(180 - player.getYRot()),
                player.level().getGameTime(), 0);
    }

    public static void playSkill(UUID caster, CompoundTag data) {
        var level = Minecraft.getInstance().level;
        if (level == null || data == null || !level.dimension().location().toString().equals(data.getString("dimension"))
                || !data.contains("startTick", Tag.TAG_LONG)) return;
        Vec3 pos = new Vec3(data.getDouble("x"), data.getDouble("y"), data.getDouble("z"));
        float yaw = data.getFloat("yaw");
        int impactDelay = data.getInt("impactDelay");
        if (impactDelay <= 0 || impactDelay > 20 || !Double.isFinite(pos.x + pos.y + pos.z) || !Float.isFinite(yaw)) {
            return;
        }
        long tick = data.getLong("startTick");
        if (level.getGameTime() - tick >= RiftTiming.skillDuration(impactDelay)) return;
        Cast current = skillCasts.get(caster);
        if (current != null && current.tick >= tick) return;
        skillCasts.put(caster, new Cast(pos.add(0, 0.035, 0), (float) Math.toRadians(180 - yaw), tick, impactDelay));
    }

    public static void stopPreview() {
        preview = null;
        pending.removeIf(frame -> !frame.white);
        flashes.removeIf(frame -> !frame.white);
        if (skillCasts.isEmpty()) releaseTarget();
    }

    public static void stop() {
        preview = null;
        skillCasts.clear();
        pending.clear();
        flashes.clear();
        releaseTarget();
    }

    private static void releaseTarget() {
        if (target != null) {
            // destroyBuffers unbinds both framebuffer targets, including during a world render.
            int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            target.destroyBuffers();
            target = null;
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
            RenderSystem.bindTexture(texture);
        }
    }

    public static void capture(Vec3 camera, Matrix4f view, Matrix4f projection, float partialTick) {
        if (ShaderPackDetector.isShadowPass()) return;
        pending.clear();
        flashes.clear();
        if (preview == null && skillCasts.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null) {
            stop();
            return;
        }
        long tick = level.getGameTime();
        Vec3 viewer = mc.player == null ? camera : mc.player.getPosition(partialTick);
        if (preview != null && !captureCast(preview, tick, partialTick, camera, viewer, view, projection)) {
            preview = null;
        }
        skillCasts.values().removeIf(cast -> !captureCast(cast, tick, partialTick, camera, viewer, view, projection));
        if (preview == null && skillCasts.isEmpty()) releaseTarget();
    }

    private static boolean captureCast(Cast cast, long tick, float partialTick, Vec3 camera, Vec3 viewer,
                                       Matrix4f view, Matrix4f projection) {
        float age = tick - cast.tick + partialTick;
        if (age >= cast.lifetime()) return false;
        if (age < 0 || SplendidingShaders.crimsonRiftShader == null) return true;

        Vec3 d = cast.origin.subtract(camera);
        Matrix4f clip = new Matrix4f(projection).mul(view)
                .translate((float) d.x, (float) d.y, (float) d.z).rotateY(cast.rotation);
        boolean visible = new FrustumIntersection(clip).testAab(-10, -2, -10, 10, 13, 10);
        RiftTiming timing = cast.isSkill() ? RiftTiming.skill(age, cast.impactDelay) : RiftTiming.at(age / 20);
        boolean flashActive = timing.flash() > 0 && timing.flash() < 1;
        boolean viewerInside = false;
        if (cast.isSkill() && flashActive) {
            Vec3 localViewer = viewer.subtract(cast.origin).yRot(-cast.rotation);
            viewerInside = localViewer.y >= -1 && localViewer.y <= CollapsarRiftStrike.HEIGHT
                    && CollapsarRiftStrike.contains(localViewer.x, localViewer.z);
        }
        if (!visible && !viewerInside) return true;
        Frame frame = new Frame(clip, d.scale(-1).yRot(-cast.rotation), timing, cast.isSkill(), viewerInside);
        if (visible) pending.add(frame);
        if (flashActive) flashes.add(frame);
        return true;
    }

    /** Draw into a private copy of world color + depth. Never sample from the attachment being written. */
    public static void drawBeforeHand() {
        if (pending.isEmpty() || ShaderPackDetector.isShadowPass()) return;
        ShaderInstance shader = SplendidingShaders.crimsonRiftShader;
        if (shader == null) return;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        ShaderInstance previous = RenderSystem.getShader();
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int func = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        try {
            if (target == null || target.width != main.width || target.height != main.height
                    || target.isStencilEnabled() != main.isStencilEnabled()) {
                if (target != null) target.destroyBuffers();
                target = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
                if (main.isStencilEnabled()) target.enableStencil();
            }
            blit(main, target, GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            target.bindWrite(true);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(() -> shader);
            shader.setSampler("SceneTexture", main.getColorTextureId());
            // Draw farthest first so a fading rift does not hide another rift behind it.
            pending.sort(Comparator.comparingDouble((Frame frame) -> frame.eye.lengthSqr()).reversed());
            for (Frame frame : pending) {
                RenderSystem.depthMask(true);
                shader.safeGetUniform("RiftToClip").set(frame.clip);
                shader.safeGetUniform("LocalEye").set((float) frame.eye.x, (float) frame.eye.y, (float) frame.eye.z);
                RiftTiming t = frame.timing;
                shader.safeGetUniform("Seconds").set(t.seconds());
                shader.safeGetUniform("Stages").set(t.cut(), t.fracture(), t.opening(), t.opacity());
                shader.safeGetUniform("White").set(frame.white ? 1F : 0F);
                CrimsonRiftMesh.draw(frame.eye, t, frame.white);
            }
            blit(target, main, GL11.GL_COLOR_BUFFER_BIT);
        } finally {
            pending.clear();
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            RenderSystem.setShader(() -> previous);
            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
            RenderSystem.bindTexture(texture);
            RenderSystem.activeTexture(unit);
            RenderSystem.depthMask(depthWrite);
            RenderSystem.depthFunc(func);
            if (!depth) RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            if (!blend) RenderSystem.disableBlend();
        }
    }

    private static Vector4f project(Matrix4f clip, Vec3 point) {
        return clip.transform(new Vector4f((float) point.x, (float) point.y, (float) point.z, 1));
    }

    /** After hand rendering, use the same world transform that placed the blade, before the HUD. */
    public static void drawFlash() {
        if (flashes.isEmpty() || ShaderPackDetector.isShadowPass()) return;
        ShaderInstance shader = SplendidingShaders.crimsonRiftFlashShader;
        try {
            if (shader == null) return;
            // Prefer the nearest visible seam when multiple casts flash at the same time.
            RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
            flashes.sort(Comparator.comparingDouble(frame -> frame.eye.lengthSqr()));
            for (Frame frame : flashes) {
                Vector4f seam = projectedSeam(frame.clip, main);
                if (seam != null) {
                    drawFlash(frame, shader, main, seam);
                    return;
                }
            }
            for (Frame frame : flashes) {
                if (frame.viewerInside) {
                    drawFlash(frame, shader, main, new Vector4f(main.width * .5F, main.height * .15F, 0, main.height * .7F));
                    return;
                }
            }
        } finally {
            flashes.clear();
        }
    }

    private static Vector4f projectedSeam(Matrix4f clip, RenderTarget main) {
        Vector4f foot = project(clip, CrimsonRiftMesh.BLADE_FOOT);
        Vector4f tip = project(clip, CrimsonRiftMesh.BLADE_TIP);
        // Clip before the perspective divide so walking past the seam never reverses the flash.
        float a = foot.z + foot.w, b = tip.z + tip.w;
        if (a <= 0 && b <= 0) return null;
        if (a < 0) foot.lerp(tip, a / (a - b));
        if (b < 0) tip.lerp(foot, b / (b - a));
        if (foot.w <= 0 || tip.w <= 0) return null;
        float x0 = foot.x / foot.w, y0 = foot.y / foot.w;
        float x1 = tip.x / tip.w, y1 = tip.y / tip.w;
        if (Math.min(x0, x1) > 1 || Math.max(x0, x1) < -1
                || Math.min(y0, y1) > 1 || Math.max(y0, y1) < -1) return null;

        float dx = (x1 - x0) * main.width * 0.5F;
        float dy = (y1 - y0) * main.height * 0.5F;
        if (dx * dx + dy * dy < 1) return null;
        return new Vector4f((x0 + 1) * main.width * 0.5F,
                (y0 + 1) * main.height * 0.5F, dx, dy);
    }

    private static void drawFlash(Frame frame, ShaderInstance shader, RenderTarget main, Vector4f seam) {
        shader.safeGetUniform("SeamPixels").set(seam);
        shader.safeGetUniform("Resolution").set((float) main.width, (float) main.height);
        shader.safeGetUniform("Progress").set(frame.timing.flash());
        shader.safeGetUniform("White").set(frame.white ? 1F : 0F);
        ShaderInstance previous = RenderSystem.getShader();
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        try {
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            ItemFxQuad.draw(shader);
        } finally {
            RenderSystem.setShader(() -> previous);
            RenderSystem.depthMask(depthWrite);
            if (depth) RenderSystem.enableDepthTest();
            if (!blend) RenderSystem.disableBlend();
        }
    }

    private static void blit(RenderTarget from, RenderTarget to, int mask) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.frameBufferId);
        GL30.glBlitFramebuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, mask, GL11.GL_NEAREST);
    }
}
