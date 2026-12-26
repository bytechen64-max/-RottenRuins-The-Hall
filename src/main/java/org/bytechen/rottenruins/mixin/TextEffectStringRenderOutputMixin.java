package org.bytechen.rottenruins.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Style;
import org.bytechen.rottenruins.client.rend.text.effect.GlyphEffectSink;
import org.bytechen.rottenruins.client.rend.text.effect.GlyphEffectState;
import org.bytechen.rottenruins.client.rend.text.effect.GlyphFinishRenderer;
import org.joml.Matrix4f;
import org.bytechen.rottenruins.client.rend.text.effect.GlyphShaderType;
import org.bytechen.rottenruins.client.rend.text.effect.GlyphShaderVertices;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 位移只在 accept 内有效，字宽、粗体和字形绘制仍由原版控制。 */
@Mixin(targets = "net.minecraft.client.gui.Font$StringRenderOutput")
public abstract class TextEffectStringRenderOutputMixin implements GlyphEffectSink {
    @Shadow float x;
    @Shadow float y;
    @Shadow @Final private boolean dropShadow;
    @Shadow @Final private Font.DisplayMode mode;
    @Unique private boolean rrs$useShader;

    @Shadow
    private void addEffect(BakedGlyph.Effect effect) {
        throw new AssertionError();
    }

    @Unique private GlyphEffectState rrs$pending;
    @Unique private GlyphFinishRenderer rrs$renderer;
    @Unique private float rrs$dx;
    @Unique private float rrs$dy;

    @Override
    public void rrs$setPending(GlyphEffectState state) {
        this.rrs$pending = state;
    }

    @Override
    public void rrs$clearPending() {
        this.rrs$pending = null;
    }

    @Inject(method = "accept(ILnet/minecraft/network/chat/Style;I)Z", at = @At("HEAD"))
    private void rrs$shiftByPending(int index, Style style, int codePoint, CallbackInfoReturnable<Boolean> cir) {
        GlyphEffectState state = rrs$pending != null ? rrs$pending : GlyphEffectSink.currentPending();
        if (state == null) return;
        rrs$dx = state.dx();
        rrs$dy = state.dy();
        x += rrs$dx;
        y += rrs$dy;
    }

    // 原版选定图集后才选择渲染层。阴影、描边、透视文字保留原有路径。
    @ModifyArg(method = "accept(ILnet/minecraft/network/chat/Style;I)Z", index = 0, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MultiBufferSource;"
                    + "getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private RenderType rrs$glyphLayer(RenderType original) {
        if (dropShadow || mode != Font.DisplayMode.NORMAL || rrs$pending == null
                || rrs$pending.finish() == null || rrs$pending.finish().amp() <= 0F) return original;
        RenderType layer = GlyphShaderType.forFont(original);
        rrs$useShader = layer != original;
        return layer;
    }

    // 仅装饰主字形的顶点消费者。
    @ModifyArg(method = "accept(ILnet/minecraft/network/chat/Style;I)Z", index = 7, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;renderChar("
                    + "Lnet/minecraft/client/gui/font/glyphs/BakedGlyph;ZZFFFLorg/joml/Matrix4f;"
                    + "Lcom/mojang/blaze3d/vertex/VertexConsumer;FFFFI)V"))
    private VertexConsumer rrs$decorate(BakedGlyph glyph, boolean bold, boolean italic, float boldOffset,
                                        float glyphX, float glyphY, Matrix4f pose, VertexConsumer vertices,
                                        float r, float g, float b, float alpha, int light) {
        if (dropShadow || rrs$pending == null || rrs$pending.finish() == null) return vertices;
        if (rrs$useShader) return new GlyphShaderVertices(vertices, rrs$pending.finish());
        rrs$renderer = new GlyphFinishRenderer(vertices, rrs$pending.finish(), glyph, italic, glyphX,
                glyphY, alpha, pose, light, this::addEffect);
        rrs$pending.finish().echoes(rrs$renderer);
        return rrs$renderer;
    }

    @Inject(method = "accept(ILnet/minecraft/network/chat/Style;I)Z", at = @At("RETURN"))
    private void rrs$restoreAfterAccept(int index, Style style, int codePoint, CallbackInfoReturnable<Boolean> cir) {
        if (rrs$renderer != null) rrs$renderer.details(x);
        rrs$restore();
    }

    @Inject(method = "finish(IF)F", at = @At("HEAD"))
    private void rrs$restoreBeforeFinish(int backgroundColor, float startX, CallbackInfoReturnable<Float> cir) {
        rrs$restore();
    }

    @Unique
    private void rrs$restore() {
        // accept 已将 getAdvance(bold) 加到 x。只抵消临时偏移，不能把 x 重置为入参。
        x -= rrs$dx;
        y -= rrs$dy;
        rrs$dx = 0;
        rrs$dy = 0;
        rrs$useShader = false;
        rrs$renderer = null;
        rrs$pending = null;
    }
}
