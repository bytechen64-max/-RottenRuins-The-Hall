package org.bytechen.rottenruins.client.combat.slash.trail.anchors;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Match the hand projection at birth, then leave the sample in world space. */
public final class TrailWorldTransform {
    private TrailWorldTransform() {}
    public static Matrix4f fromHand(Matrix4f item,Matrix4f handProjection,Matrix4f worldProjection,
                                    Matrix4f inverseWorldView,Vector3f cameraOffset) {
        // Keep hand clip X, Y and W, then place the sample farther along that ray.
        // Rebuild clip Z for the world near/far planes, independently of Iris's hand depth compression.
        float depth = 1.6F;
        float zPerW = worldProjection.m22() / worldProjection.m23();
        float zBias = worldProjection.m32() - zPerW * worldProjection.m33();
        Matrix4f clip = new Matrix4f().scaling(depth).m33(depth).mul(handProjection);
        clip.m02(zPerW * clip.m03()).m12(zPerW * clip.m13())
                .m22(zPerW * clip.m23()).m32(zPerW * clip.m33() + zBias);
        Matrix4f handToWorldView = worldProjection.invert(new Matrix4f()).mul(clip);
        return new Matrix4f().translation(cameraOffset).mul(inverseWorldView).mul(handToWorldView).mul(item);
    }
}
