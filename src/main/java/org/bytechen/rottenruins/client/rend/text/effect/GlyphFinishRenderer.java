package org.bytechen.rottenruins.client.rend.text.effect;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import org.joml.Matrix4f;

import java.util.function.Consumer;

/** 只包装当前字形，保留原版的图集、UV、光照、透明度和渲染类型。 */
public final class GlyphFinishRenderer extends VertexConsumerWrapper implements GlyphFinish.Layers {
    private final GlyphFinish finish;
    private final BakedGlyph glyph;
    private final boolean italic;
    private final float x, y, alpha;
    private final Matrix4f pose;
    private final int light;
    private final Consumer<BakedGlyph.Effect> effects;
    private int corner;

    public GlyphFinishRenderer(VertexConsumer parent, GlyphFinish finish, BakedGlyph glyph,
                               boolean italic, float x, float y, float alpha, Matrix4f pose, int light,
                               Consumer<BakedGlyph.Effect> effects) {
        super(parent);
        this.finish = finish;
        this.glyph = glyph;
        this.italic = italic;
        this.x = x;
        this.y = y;
        this.alpha = alpha;
        this.pose = pose;
        this.light = light;
        this.effects = effects;
    }

    @Override
    public VertexConsumer color(int r, int g, int b, int a) {
        // 1.20.1 BakedGlyph.render 顶点顺序为左上、左下、右下、右上，粗体再重复一轮。
        int i = corner++ & 3;
        int rgb = i == 0 || i == 3 ? finish.top() : finish.bottom();
        return super.color(rgb >> 16, rgb >> 8 & 255, rgb & 255, a);
    }

    @Override
    public void echo(float dx, float dy, int rgb, float opacity) {
        glyph.render(italic, x + dx, y + dy, pose, parent, (rgb >> 16) / 255F,
                (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, alpha * opacity, light);
    }

    @Override
    public void pixel(float dx, float dy, float width, float height, int rgb, float opacity) {
        // 沿用原版下划线的绕序和深度，在 StringRenderOutput.finish 统一绘制。
        effects.accept(new BakedGlyph.Effect(x + dx, y + dy + height, x + dx + width, y + dy, 0.01F,
                (rgb >> 16) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, alpha * opacity));
    }

    public void details(float endX) {
        finish.details(endX - x, this);
    }
}
