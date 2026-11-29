package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import org.bytechen.rottenruins.HallMod;

/**
 * Custom {@link RenderType} for collapse entity rendering.
 * <p>
 * Uses {@link VertexFormat.Mode#TRIANGLES} with {@link DefaultVertexFormat#POSITION_COLOR}
 * and additive blending ({@code SRC_ALPHA, ONE}), matching the original
 * {@link RenderType#lightning()} render state but using TRIANGLES instead of QUADS
 * draw mode so that programmatic triangle geometry renders correctly.
 */
public abstract class CollapseRenderType extends RenderType {

    public CollapseRenderType(String name, VertexFormat format, VertexFormat.Mode mode,
                              int bufferSize, boolean affectsCrumbling, boolean sortOnUpload,
                              Runnable setupState, Runnable clearState) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
    }

    /**
     * Additive-blended, no-cull, depth-testing, TRIANGLES render type for collapse effects.
     * Render state mirrors {@link RenderType#lightning()} exactly except for {@code TRIANGLES} mode.
     */
    public static final RenderType COLLAPSE = RenderType.create(
            HallMod.MODID + ":collapse_glow",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.TRIANGLES,
            256,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(COLOR_DEPTH_WRITE)
                    .setLightmapState(NO_LIGHTMAP)
                    .setOverlayState(NO_OVERLAY)
                    .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                    .createCompositeState(false)
    );

    /**
     * 正十二面体的半透明面片填充。
     *
     * <p>和 {@link #COLLAPSE} 的差别：这里是**普通 alpha 混合**（{@code SRC_ALPHA, ONE_MINUS_SRC_ALPHA}），
     * 而不是加色发光 —— 12 个五边形叠在一起时加色会迅速爆成白团，读不出"浅蓝色的面"。
     * 同时关掉深度写入，避免前面的面把后面的面裁掉。</p>
     */
    public static final RenderType DODECAHEDRON_FILL = RenderType.create(
            HallMod.MODID + ":dodecahedron_fill",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.TRIANGLES,
            1536,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setDepthTestState(LEQUAL_DEPTH_TEST)
                    .setWriteMaskState(COLOR_WRITE)
                    .setLightmapState(NO_LIGHTMAP)
                    .setOverlayState(NO_OVERLAY)
                    .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                    .createCompositeState(false)
    );
}
