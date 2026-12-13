package org.bytechen.rottenruins.client.combat.slash.trail;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.bytechen.rottenruins.api.combat.slash.SlashTrail;
import java.util.HashMap;
import java.util.Map;

public final class SlashTrailRenderType extends RenderType {
    /** 1.21.1 删除了 PCT_FMT，按 1.20.1 元素顺序（Position/Color/UV0）重建。 */
    private static final com.mojang.blaze3d.vertex.VertexFormat PCT_FMT =
            com.mojang.blaze3d.vertex.VertexFormat.builder()
                    .add("Position", com.mojang.blaze3d.vertex.VertexFormatElement.POSITION)
                    .add("Color", com.mojang.blaze3d.vertex.VertexFormatElement.COLOR)
                    .add("UV0", com.mojang.blaze3d.vertex.VertexFormatElement.UV0)
                    .build();

    private record TextureKey(ResourceLocation location, boolean writeDepth) {}
    private static final Map<TextureKey, RenderType> TEXTURES = new HashMap<>();
    private static final RenderType AIR = create("slash_air", PCT_FMT,
            VertexFormat.Mode.QUADS, 32768, false, false, CompositeState.builder()
            .setShaderState(new ShaderStateShard(()->SlashTrailShaders.air)).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setCullState(NO_CULL).setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
    public static RenderType air(){return AIR;}
    private static final RenderType SHADER = create("slash_procedural", PCT_FMT,
            VertexFormat.Mode.QUADS, 4096, false, true, state(true, SlashTrail.DEFAULT_TEXTURE, false));
    private static final RenderType WORLD_SHADER = create("slash_procedural_world", PCT_FMT,
            VertexFormat.Mode.QUADS, 4096, false, true, state(true, SlashTrail.DEFAULT_TEXTURE, true));
    private SlashTrailRenderType() { super("unused", PCT_FMT, VertexFormat.Mode.QUADS, 256, false, true, () -> {}, () -> {}); }
    public static RenderType texture(ResourceLocation texture) {
        return texture(texture, false);
    }
    public static RenderType texture(ResourceLocation texture, boolean writeDepth) {
        return TEXTURES.computeIfAbsent(new TextureKey(texture, writeDepth), key ->
                create("slash_texture", DefaultVertexFormat.POSITION_TEX_COLOR,
                        VertexFormat.Mode.QUADS, 4096, false, true, state(false, key.location(), key.writeDepth())));
    }
    public static RenderType shader(boolean writeDepth) { return writeDepth ? WORLD_SHADER : SHADER; }
    private static CompositeState state(boolean shader, ResourceLocation texture, boolean writeDepth) {
        return CompositeState.builder().setShaderState(new ShaderStateShard(shader ? () -> SlashTrailShaders.shader : GameRenderer::getPositionTexColorShader))
                .setTextureState(new TextureStateShard(texture, false, false)).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setCullState(NO_CULL).setDepthTestState(LEQUAL_DEPTH_TEST)
                .setWriteMaskState(writeDepth ? COLOR_DEPTH_WRITE : COLOR_WRITE).createCompositeState(false);
    }
}
