package org.bytechen.rottenruins.client.rend.text.effect;

import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSink;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** String 与缓存的 FormattedCharSequence 共用逐字采样，位移只在绘制时生效。 */
@OnlyIn(Dist.CLIENT)
public record GlyphEffectState(float dx, float dy, GlyphFinish finish) {

    public static boolean accept(FormattedCharSink sink, int index, Style style, int codePoint,
                                 EffectPlan plan, int ordinal, float time, float speed, float intensity,
                                 int limit) {
        EffectSpan color = plan.colorSpanAt(ordinal);
        EffectSpan motion = plan.motionSpanAt(ordinal);
        GlyphFinish finish = null;
        float dx = 0, dy = 0;
        if (color != null) {
            if (color.spec.isPreset()) {
                // 构建缓存和测宽时保留原色，以便已缓存的行也能响应 /rrsfx off。
                boolean animate = ordinal < limit;
                GlyphFinish sample = GlyphFinish.sample(color, ordinal, animate ? time : 0F, speed,
                        animate ? intensity : 0F);
                dx = sample.dx();
                dy = sample.dy();
                // 描边等包装 sink 只传位移，不向描边重复发残影和装饰。
                if (sink instanceof GlyphEffectSink) {
                    style = style.withColor(sample.top());
                    if (animate) finish = sample;
                }
            } else {
                int rgb = EffectColor.colorFor(color, ordinal, time, speed);
                if (rgb >= 0) style = style.withColor(rgb);
            }
        }
        if (motion != null) {
            EffectMotion.Offset offset = EffectMotion.offsetFor(motion, ordinal, time, speed);
            if (offset != null) {
                dx += offset.dx * intensity;
                dy += offset.dy * intensity;
            }
        }
        GlyphEffectState state = finish == null && dx == 0 && dy == 0 ? null : new GlyphEffectState(dx, dy, finish);
        GlyphEffectSink.setIfPossible(sink, state);
        try {
            return sink.accept(index, style, codePoint);
        } finally {
            GlyphEffectSink.clearIfPossible(sink);
        }
    }
}
