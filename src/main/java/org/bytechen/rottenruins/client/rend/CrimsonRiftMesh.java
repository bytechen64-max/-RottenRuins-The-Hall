package org.bytechen.rottenruins.client.rend;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.core.combat.CollapsarRiftStrike;

import java.util.Random;

import static org.bytechen.rottenruins.client.rend.RiftTiming.FRACTURE_START;
import static org.bytechen.rottenruins.client.rend.RiftTiming.HOLE_START;

/** Local-space triangles. Vertex color carries the material index and its strength. */
final class CrimsonRiftMesh {
    private static final int GLASS = 0, BLADE = 1, FLOOR = 2, CORE = 3, RING = 4, SHARD = 5, ARC = 6;
    private static final Vec3 CENTER = new Vec3(0, 3.2, -0.7);
    static final Vec3 BLADE_FOOT = Vec3.ZERO;
    static final Vec3 BLADE_TIP = new Vec3(0, CollapsarRiftStrike.HEIGHT, 0);
    private static final double TAU = Math.PI * 2;
    private final BufferBuilder buffer = Tesselator.getInstance().getBuilder();
    private final Vec3 eye;
    private final double time;
    private final double fracture;
    private final double opening;

    private CrimsonRiftMesh(Vec3 eye, RiftTiming timing) {
        this.eye = eye;
        time = timing.seconds();
        fracture = timing.fracture();
        opening = smooth(timing.opening());
    }

    static void draw(Vec3 eye, RiftTiming timing, boolean white) {
        CrimsonRiftMesh mesh = new CrimsonRiftMesh(eye, timing);
        mesh.buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR_TEX);
        mesh.cut(white);
        if (mesh.opening > 0.001) mesh.eclipse();
        if (mesh.fracture > 0) mesh.shards();
        BufferUploader.drawWithShader(mesh.buffer.end());
        if (mesh.fracture <= 0) return;
        // Thin luminous ribbons test against the terrain and solid pieces, never against other glows.
        RenderSystem.depthMask(false);
        mesh.buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR_TEX);
        mesh.bolts();
        BufferUploader.drawWithShader(mesh.buffer.end());
    }

    private static double smooth(double x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private void vertex(Vec3 p, int type, double power, float u, float v) {
        buffer.vertex(p.x, p.y, p.z).color(type, (int) (255 * Mth.clamp(power, 0, 1)), 0, 255)
                .uv(u, v).endVertex();
    }

    private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int type, double power) {
        quad(a, b, c, d, type, power, 0, 1);
    }

    private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int type, double power, float u0, float u1) {
        vertex(a, type, power, u0, 0);
        vertex(b, type, power, u1, 0);
        vertex(c, type, power, u1, 1);
        vertex(a, type, power, u0, 0);
        vertex(c, type, power, u1, 1);
        vertex(d, type, power, u0, 1);
    }

    private void cut(boolean white) {
        if (fracture > 0) {
            double spread = smooth(fracture * 4);
            double power = smooth(fracture * 5);
            if (white) {
                double width = CollapsarRiftStrike.HALF_WIDTH * spread;
                double length = CollapsarRiftStrike.HALF_LENGTH * spread;
                for (int side = -1; side <= 1; side += 2) {
                    quad(new Vec3(-width, 0, 0), new Vec3(width, 0, 0),
                            new Vec3(width, 0, side * length), new Vec3(-width, 0, side * length), FLOOR, power);
                }
            } else {
                double length = 0.04 + 8.6 * spread;
                quad(new Vec3(-0.65, 0, 0), new Vec3(0.65, 0, 0),
                        new Vec3(-1.45, 0, length), new Vec3(-2.75, 0, length), FLOOR, power);
            }
            for (int side = -1; side <= 1; side += 2) {
                for (int row = 0; row < 14; row++) {
                    for (int col = 0; col < 6; col++) {
                        quad(wing(side, row, col), wing(side, row, col + 1),
                                wing(side, row + 1, col + 1), wing(side, row + 1, col), GLASS, 1,
                                col / 6F, (col + 1) / 6F);
                    }
                }
            }
        }
        if (opening < 1) {
            // Both ribbons share the exact axis used for the projected flash.
            for (int i = 0; i < 2; i++) {
                Vec3 w = i == 0 ? new Vec3(0.94, 0, 0) : new Vec3(0, 0, 0.84);
                quad(BLADE_FOOT.subtract(w), BLADE_FOOT.add(w), BLADE_TIP.add(w), BLADE_TIP.subtract(w),
                        BLADE, 1 - opening);
            }
        }
    }

    private Vec3 wing(int side, int row, int col) {
        double y = row * 0.66;
        double u = col / 6.0;
        double ridge = Math.sin(row * 3.91 + side) * 0.45 + Math.sin(row * 1.7) * 0.24;
        double gap = opening * Math.max(0.08, 2.48 - 0.16 * (y - 4) * (y - 4) + ridge);
        double span = (1.6 + 0.52 * y) * (0.22 + 0.78 * smooth(fracture));
        double x = gap + u * span;
        double z = (0.21 * u + opening * 1.1) * (ridge + 1.6 * u + 0.30 * Math.sin(col * 4.31 + row));
        return new Vec3(side * x, y + u * (ridge + 0.65), z);
    }

    private void eclipse() {
        double radius = opening * (2.6 + 0.65 * Math.exp(-1.7 * (time - HOLE_START)));
        for (int i = 0; i < 48; i++) {
            double a = TAU * i / 48, b = TAU * (i + 1) / 48;
            for (int j = 0; j < 20; j++) {
                double lo = Math.PI * (j / 20.0 - 0.5), hi = lo + Math.PI / 20;
                quad(sphere(a, lo, radius), sphere(b, lo, radius),
                        sphere(b, hi, radius), sphere(a, hi, radius), CORE, 1);
            }
            for (int k = 0; k < 3; k++) {
                double r = radius * (1.03 + k * 0.14);
                double w = (k == 0 ? 0.29 : 0.16) * opening;
                float tilt = (float) (0.08 + k * 0.12 * Math.sin(time + k));
                quad(ring(a, r - w, tilt), ring(a, r + w, tilt),
                        ring(b, r + w, tilt), ring(b, r - w, tilt), RING, 1.0 - k * 0.26);
            }
        }
    }

    private static Vec3 sphere(double a, double lat, double r) {
        double h = Math.cos(lat) * r;
        return CENTER.add(Math.cos(a) * h, Math.sin(lat) * r, Math.sin(a) * h);
    }

    private static Vec3 ring(double a, double r, float tilt) {
        return CENTER.add(new Vec3(Math.cos(a) * r, Math.sin(a) * r, 0).xRot(tilt));
    }

    private void shards() {
        Random rng = new Random(417);
        for (int i = 0; i < 94; i++) {
            double a = rng.nextDouble() * TAU;
            double age = time - (i < 32 ? FRACTURE_START : HOLE_START) - rng.nextDouble() * 0.62;
            double speed = 1.7 + 4 * rng.nextDouble();
            double size = 0.055 + 0.36 * Math.pow(rng.nextDouble(), 3);
            double height = 1.4 + 5 * rng.nextDouble();
            if (age < 0) continue;
            double r = speed * (1 - Math.exp(-age * 1.28));
            Vec3 p = new Vec3(r * Math.cos(a), height + age * (1.4 - 0.65 * age), r * Math.sin(a));
            if (p.y < 0) continue;
            Vec3 u = new Vec3(size, 0, 0).yRot((float) (a + age * 3.1));
            Vec3 v = new Vec3(0, size * 1.9, 0).xRot((float) (age * 2.6)).yRot((float) (a + age * 3.1));
            double fade = smooth(age * 10) * smooth(p.y * 2);
            vertex(p.subtract(u), SHARD, fade, 0, 0);
            vertex(p.add(u).subtract(v.scale(0.35)), SHARD, fade, 1, 0);
            vertex(p.add(v), SHARD, fade, 0, 1);
        }
    }

    private void bolts() {
        for (int i = 0; i < 17; i++) {
            double beat = time * 6 + i * 0.371;
            double phase = beat - Math.floor(beat);
            Random rng = new Random((long) beat * 17239 + i * 967L);
            double a = i * 2.4 + rng.nextDouble();
            double y = 0.45 + rng.nextDouble() * 5.7;
            Vec3 start = new Vec3(0, y, 0);
            Vec3 dir = new Vec3(Math.cos(a), rng.nextDouble() - 0.46, Math.sin(a)).normalize();
            Vec3 end = start.add(dir.scale((2.7 + rng.nextDouble() * 4.4) * (0.5 + smooth(phase * 4) * 0.5)));
            double power = Math.sin(phase * Math.PI) * (0.61 + 0.39 * opening) * smooth(fracture * 6);
            lightning(rng, start, end, 0.14, power, true);
        }
    }

    private void lightning(Random rng, Vec3 start, Vec3 end, double width, double power, boolean fork) {
        Vec3 prev = start;
        int n = fork ? 13 : 6;
        for (int i = 1; i <= n; i++) {
            double u = i / (double) n;
            double jitter = width * 3.8 * Math.sin(u * Math.PI);
            Vec3 next = start.lerp(end, u).add((rng.nextDouble() - 0.5) * jitter,
                    (rng.nextDouble() - 0.5) * jitter, (rng.nextDouble() - 0.5) * jitter);
            Vec3 w = next.subtract(prev).cross(eye.subtract(prev)).normalize().scale(width * (1.1 - u * 0.72));
            quad(prev.subtract(w), prev.add(w), next.add(w), next.subtract(w), ARC, power * (1.1 - u * 0.6));
            if (fork && i == 6) {
                Vec3 branch = next.add(end.subtract(next).yRot(0.82F).scale(0.71));
                lightning(rng, next, branch, width * 0.55, power * 0.77, false);
            }
            prev = next;
        }
    }
}
