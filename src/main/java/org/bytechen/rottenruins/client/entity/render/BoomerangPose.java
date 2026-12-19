package org.bytechen.rottenruins.client.entity.render;

import org.bytechen.rottenruins.client.rend.slash.BladeGeometry;
import org.bytechen.rottenruins.client.rend.slash.SlashProjection;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Align the detected broad face to the flight plane, independently of the camera. */
public final class BoomerangPose {
    private BoomerangPose() {}

    public static Quaternionf rotation(BladeGeometry.Profile geometry, float yaw, float pitch,
                                       float turnBank, float age, long seed) {
        float yawRadians = (float) Math.toRadians(yaw);
        float pitchRadians = (float) Math.toRadians(pitch);
        float sinYaw = (float) Math.sin(yawRadians);
        float cosYaw = (float) Math.cos(yawRadians);
        float cosPitch = (float) Math.cos(pitchRadians);
        // Yaw defines the edge even when the forward vector is vertical.
        Vector3f edge = new Vector3f(-cosYaw, 0, -sinYaw);
        Vector3f forward = new Vector3f(-sinYaw * cosPitch, (float) -Math.sin(pitchRadians), cosYaw * cosPitch);
        Vector3f normal = new Vector3f(edge).cross(forward);
        float bank = turnBank + signed(seed, 0) * 8.0F;
        float tilt = signed(seed, 16) * 6.0F;
        float phase = (signed(seed, 32) + 1.0F) * 180.0F;
        float spin = age * (60.0F + signed(seed, 48) * 5.0F) + phase;
        Quaternionf source = SlashProjection.orientation(vector(geometry.edge()), vector(geometry.blade()),
                vector(geometry.normal())).conjugate();
        return SlashProjection.orientation(edge, forward, normal)
                .rotateX((float) Math.toRadians(tilt)).rotateY((float) Math.toRadians(bank))
                .rotateZ((float) Math.toRadians(spin)).mul(source);
    }

    private static float signed(long seed, int shift) { return ((seed >>> shift) & 65535) / 32767.5F - 1.0F; }
    private static Vector3f vector(BladeGeometry.Vec v) { return new Vector3f((float) v.x(), (float) v.y(), (float) v.z()); }
}
