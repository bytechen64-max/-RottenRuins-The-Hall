package org.bytechen.rottenruins.client.rend.text.effect;

/** 预设在一个字形上的采样结果。单位为 GUI 像素，时间与序号来自当前 span。 */
public record GlyphFinish(EffectSpec.Kind kind, int top, int bottom, float dx, float dy,
                          float phase, float energy, float amp, int local, float time) {

    public interface Layers {
        void echo(float dx, float dy, int color, float opacity);
        void pixel(float x, float y, float width, float height, int color, float opacity);
    }

    public static GlyphFinish sample(EffectSpan span, int ordinal, float seconds, float speed, float intensity) {
        EffectSpec spec = span.spec;
        int i = ordinal - span.visibleStart;
        float t = seconds * speed * spec.speed;
        float a = Math.min(2F, intensity * spec.amp);
        float seed = EffectMotion.hash01(i, 0, 7);
        float p, k, x = 0, y = 0;
        int top, bottom;
        switch (spec.kind) {
            case CROWN -> {
                // 金属反光沿字行扫过，窄白芯先于下缘亮起。
                p = fract(t / 3 + 0.25F - i / (float) Math.max(8, span.length() + 3));
                k = crest(p, 0.10F);
                top = mix(0xFFCD65, 0xFFFFEE, k);
                bottom = mix(0xB25A26, 0xFFED91, crest(p - 0.06F, 0.15F));
            }
            case EMBER -> {
                p = fract(t + seed);
                k = 0.65F * wave(t * 1.5F - i * 0.17F) + 0.35F * wave(p * 3);
                top = mix(0xB91839, 0xFF8230, k);
                bottom = mix(0xFF8A20, 0xFFF7AC, k);
                y = -0.85F * a * k * k;
            }
            case FROST -> {
                p = fract(t / 2 + i * 0.09375F);
                k = crest(p, 0.18F);
                top = mix(0x8ADFFF, 0xFFFFFF, k);
                bottom = mix(0x4261CA, 0xB3FFFF, Math.max(k, seed * 0.55F));
            }
            case ECLIPSE -> {
                p = fract(t / 4 - i / (float) Math.max(10, span.length()));
                k = wave(p);
                top = mix(0xFFAE69, 0xB476E0, k);
                bottom = mix(0xF14C53, 0x603C8B, k);
                y = a * (k - 0.5F);
            }
            case TIDE -> {
                p = fract(t / 2 - i * 0.09375F);
                k = wave(p);
                top = mix(0x2EC6D7, 0xE0FFF4, k);
                bottom = mix(0x1863A8, 0x12DDAB, k);
                y = a * (1.3F - 2.6F * k);
                x = 0.45F * a * (wave(p + 0.25F) * 2 - 1);
            }
            case RIFT -> {
                // 邻近三字一起错帧，冷却时保留细微双色边缘。
                int tick = (int) (t * 8);
                p = EffectMotion.hash01(i / 3, tick, 3);
                k = p > 0.79F ? 1F : 0.12F;
                top = mix(0xE6FFFF, 0x54FFFF, k);
                bottom = mix(0x9F9BFF, 0xFF62B7, k);
                x = (seed < 0.5F ? -1 : 1) * k * a * 0.7F;
            }
            case VENOM -> {
                p = fract(t / 2 + seed);
                k = p * p;
                top = mix(0x83BF3B, 0xE9FF70, wave(t / 3 - i * 0.08F));
                bottom = mix(0x239B66, 0xC0FD37, k);
                y = k * k * (1 - p) * 8 * a;
            }
            case ASTRAL -> {
                p = fract(t / 3 + i * 0.125F);
                k = crest(t / 2 + seed, 0.22F);
                top = mix(mix(0x938AFF, 0xFF9FEC, wave(p)), 0xFFFFFF, k);
                bottom = mix(0x7847CF, 0x8FE5FF, wave(p + 0.25F));
                y = (wave(p) - 0.5F) * 1.6F * a;
            }
            default -> throw new IllegalArgumentException("Not a glyph preset: " + spec.kind);
        }
        return new GlyphFinish(spec.kind, top, bottom, x, y, p, k, a, i, t);
    }

    /** 与 glyph_finish.fsh 的分支编号对应，不依赖枚举排列。 */
    public int shaderId() {
        return switch (kind) {
            case CROWN -> 1;
            case EMBER -> 2;
            case FROST -> 3;
            case ECLIPSE -> 4;
            case TIDE -> 5;
            case RIFT -> 6;
            case VENOM -> 7;
            case ASTRAL -> 8;
            default -> throw new IllegalStateException("Unexpected preset " + kind);
        };
    }

    /** 同一字形的薄边和残影先画，主字随后覆盖。 */
    public void echoes(Layers layers) {
        if (amp <= 0) return;
        switch (kind) {
            case ECLIPSE -> {
                float radius = (0.4F + energy * 0.65F) * amp;
                layers.echo(-radius, -radius * 0.5F, 0xFF803D, 0.72F);
                layers.echo(radius, radius * 0.5F, 0xFF335A, 0.66F);
            }
            case RIFT -> {
                float split = (0.45F + energy * 1.05F) * amp;
                layers.echo(-split, 0, 0x00FFFF, 0.68F);
                layers.echo(split, 0, 0xFF1688, 0.72F);
            }
            case TIDE -> layers.echo(-0.4F * amp, amp, 0x00E6DF, 0.32F);
            case ASTRAL -> layers.echo(-amp, -dy, 0xAF54FF, 0.42F);
            default -> {}
        }
    }

    /** 以字形左上角为原点，advance 含粗体增量。每字最多两个装饰矩形。 */
    public void details(float advance, Layers layers) {
        if (amp <= 0 || advance <= 0) return;
        float mid = advance * 0.5F;
        float fade = Math.min(amp, 1F);
        switch (kind) {
            case CROWN -> {
                if (energy > 0.45F) star(layers, advance * 0.74F, 0, energy * fade, 0xFFFFD9);
            }
            case EMBER -> {
                if (phase < 0.85F) layers.pixel(mid + (wave(phase) - 0.5F) * 3, 1 - phase * 3 * amp,
                        0.7F, 1, 0xFFBB41, (1 - phase) * fade);
            }
            case FROST -> {
                if (energy > 0.1F) {
                    layers.pixel(mid - 0.5F, 7, 1, (1 + energy) * amp, 0x90EFFF, energy * fade);
                    layers.pixel(mid - 1.5F, 7, 3, 0.55F, 0xFFFFFF, energy * fade);
                }
            }
            case TIDE -> {
                if (energy > 0.72F) layers.pixel(mid, -0.9F * amp, 1.6F, 0.6F, 0xE6FFFF, energy * fade);
            }
            case RIFT -> {
                if (energy > 0.9F) layers.pixel(-0.5F, (phase - 0.79F) * 32, advance, 0.6F, 0x55FFFF, 0.62F * fade);
            }
            case VENOM -> {
                if (phase > 0.45F) layers.pixel(mid, 7, 0.9F, 2.8F * energy * amp,
                        0xA6FF30, Math.min(1F, (1 - phase) * 8) * fade);
            }
            case ASTRAL -> {
                if (energy > 0.28F) star(layers, advance * wave(phase), 3.5F + (wave(phase + 0.25F) - 0.5F) * 9,
                        energy * fade, 0xFFF1FF);
            }
            default -> {}
        }
    }

    private static void star(Layers layers, float x, float y, float k, int rgb) {
        float r = 0.7F + k;
        layers.pixel(x - r, y - 0.35F, 2 * r, 0.7F, rgb, k);
        layers.pixel(x - 0.35F, y - r, 0.7F, 2 * r, rgb, k);
    }

    private static float fract(float t) {
        return t - (float) Math.floor(t);
    }

    private static float wave(float t) {
        return 0.5F + 0.5F * (float) Math.sin(t * 2 * Math.PI);
    }

    private static float crest(float phase, float radius) {
        float t = Math.max(0, 1 - Math.abs(fract(phase + 0.5F) - 0.5F) / radius);
        return t * t * (3 - 2 * t);
    }

    private static int mix(int a, int b, float k) {
        int w = Math.round(k * 256);
        int rb = (a & 0xFF00FF) * (256 - w) + (b & 0xFF00FF) * w;
        int g = (a & 0xFF00) * (256 - w) + (b & 0xFF00) * w;
        return ((rb >>> 8) & 0xFF00FF) | ((g >>> 8) & 0xFF00);
    }
}
