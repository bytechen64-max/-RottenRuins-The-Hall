package org.bytechen.rottenruins.client.rend.text.effect;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import org.bytechen.rottenruins.client.rend.SplendidingShaders;

import java.util.IdentityHashMap;
import java.util.Map;

/** 同一图集的所有预设共用一次批绘，原始层仍负责纹理、光照、混合和清理。 */
public final class GlyphShaderType extends RenderType {
    private static final Map<RenderType, GlyphShaderType> LAYERS = new IdentityHashMap<>();
    public static void clearCache() {
        LAYERS.clear();
    }

    private GlyphShaderType(RenderType source) {
        super("rrs_glyph_finish", source.format(), source.mode(), source.bufferSize(), false, true,
                () -> bind(source), source::clearRenderState);
    }

    public static RenderType forFont(RenderType source) {
        if (SplendidingShaders.glyphFinishShader == null || source.format() != DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP
                || source.mode() != VertexFormat.Mode.QUADS) return source;
        return LAYERS.computeIfAbsent(source, GlyphShaderType::new);
    }

    private static void bind(RenderType source) {
        source.setupRenderState();
        // 字体图集有 RED 强度和 RGBA 两种。沿用原版选定的通道，不猜测纹理路径。
        boolean intensity = RenderSystem.getShader() == GameRenderer.getRendertypeTextIntensityShader();
        ShaderInstance shader = SplendidingShaders.glyphFinishShader;
        if (shader != null) {
            shader.safeGetUniform("Intensity").set(intensity ? 1 : 0);
            RenderSystem.setShader(() -> shader);
        }
    }
}
