package org.bytechen.rottenruins.client.rend.text.effect;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;

/**
 * 收齐 BakedGlyph 的四角后扩出 1/4 字形的透明边，供辉光、火焰和星点使用。
 * 在变换后的两条边上插值，保留斜体、旋转和粗体的第二次绘制。字形仍只输出一个四边形。
 */
public final class GlyphShaderVertices extends VertexConsumerWrapper {
    private final int id, ticks, local, strength;
    private int corner, alpha, lightX, lightY;
    private double x, y, z, downX, downY, downZ, rightX, rightY, rightZ;
    private float u0, v0, u1, v1;

    public GlyphShaderVertices(VertexConsumer parent, GlyphFinish finish) {
        super(parent);
        id = finish.shaderId();
        ticks = Math.round((finish.time() % 12F) * (65535F / 12F));
        local = finish.local() & 255;
        strength = Math.round(finish.amp() * 127F);
    }

    @Override
    public VertexConsumer vertex(double vx, double vy, double vz) {
        switch (corner) {
            case 0 -> { x = vx; y = vy; z = vz; }
            case 1 -> { downX = vx - x; downY = vy - y; downZ = vz - z; }
            case 3 -> { rightX = vx - x; rightY = vy - y; rightZ = vz - z; }
        }
        return this;
    }

    @Override
    public VertexConsumer color(int r, int g, int b, int a) {
        alpha = a;
        return this;
    }

    @Override
    public VertexConsumer uv(float u, float v) {
        if (corner == 0) { u0 = u; v0 = v; }
        if (corner == 2) { u1 = u; v1 = v; }
        return this;
    }

    @Override
    public VertexConsumer uv2(int u, int v) {
        // 原版光照只用低八位。高八位随顶点携带字序与强度，避免逐字更新 uniform。
        lightX = (u & 255) | (local << 8);
        lightY = (v & 255) | (strength << 8);
        return this;
    }

    @Override
    public void endVertex() {
        if (++corner < 4) return;
        corner = 0;
        // FontTexture 为 256²，UV 边缘有 0.01 texel 内缩。用整数边界避免采到隔壁字形。
        int u = Math.round(u0 * 256) * 512 + Math.round(u1 * 256);
        int v = Math.round(v0 * 256) * 512 + Math.round(v1 * 256);
        emit(-0.25, -0.25, u, v);
        emit(-0.25, 1.25, u, v);
        emit(1.25, 1.25, u, v);
        emit(1.25, -0.25, u, v);
    }

    private void emit(double sx, double sy, int u, int v) {
        parent.vertex(x + sx * rightX + sy * downX, y + sx * rightY + sy * downY, z + sx * rightZ + sy * downZ)
                .color(id, ticks >> 8, ticks & 255, alpha)
                .uv(u + 262144, v + 262144).uv2(lightX, lightY).endVertex();
    }
}
