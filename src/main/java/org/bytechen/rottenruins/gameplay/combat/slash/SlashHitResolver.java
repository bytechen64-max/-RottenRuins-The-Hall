package org.bytechen.rottenruins.gameplay.combat.slash;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.api.combat.slash.SlashContext;
import org.bytechen.rottenruins.api.combat.slash.SlashShape;
import org.bytechen.rottenruins.api.combat.slash.SlashSpec;
import org.bytechen.rottenruins.core.combat.slash.SweptSlashVolume;
import org.bytechen.rottenruins.core.combat.thrust.SweptThrustVolume;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * 候选目标查询：按 {@link SlashShape} 选择扇形环或直线棱柱，先 AABB 粗筛再做精确体积检测。
 *
 * <p>{@code planeOffset} 把体积沿切割平面法线平移，用来做“下劈压向脚边”“上挑抬向头部”。
 * 通用过滤（自己、队友、驯服生物、PVP、视线）与结算侧同源，避免预览与命中不一致。</p>
 */
public final class SlashHitResolver {
    private SlashHitResolver() {}

    public static List<LivingEntity> collect(SlashContext context) {
        var p = context.player(); var spec = context.spec();
        Vec3 origin = p.getEyePosition();
        Vec3 forward = context.forward(), side = context.cutDirection();
        Vec3 normal = forward.cross(side).normalize();
        Predicate<SweptSlashVolume.Box> inside = volume(spec, forward, side);
        Vec3 shift = spec.shape() == SlashShape.THRUST ? Vec3.ZERO : normal.scale(spec.planeOffset());
        AABB broad = new AABB(origin, origin).inflate(spec.reach() + spec.halfThickness() + Math.abs(spec.planeOffset()));
        return p.level().getEntitiesOfClass(LivingEntity.class, broad, target -> {
            if (target == p || !target.isAlive() || target.isSpectator() || !target.isPickable()
                    || target.isPassengerOfSameVehicle(p)) return false;
            if (!spec.hitAllies() && (p.isAlliedTo(target) || target.isAlliedTo(p)
                    || target instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isOwnedBy(p))) return false;
            if (target instanceof net.minecraft.world.entity.player.Player other && (!p.canHarmPlayer(other) || !p.server.isPvpAllowed())) return false;
            if (spec.requireLineOfSight() && !p.hasLineOfSight(target)) return false;
            AABB box = target.getBoundingBox().move(origin.scale(-1)).move(shift.scale(-1));
            return inside.test(new SweptSlashVolume.Box(vector(box.getCenter()),
                    new SweptSlashVolume.Vec(box.getXsize() / 2, box.getYsize() / 2, box.getZsize() / 2)));
        }).stream().sorted(Comparator.comparingDouble(p::distanceToSqr)).toList();
    }

    private static Predicate<SweptSlashVolume.Box> volume(SlashSpec spec, Vec3 forward, Vec3 side) {
        SweptSlashVolume.Vec f = vector(forward), s = vector(side);
        if (spec.shape() == SlashShape.THRUST) {
            var thrust = new SweptThrustVolume(f, s, spec.innerReach(), spec.reach(),
                    spec.thrustRadius(), spec.planeOffset());
            return thrust::intersects;
        }
        var arc = new SweptSlashVolume(f, s, spec.reach(), spec.innerReach(), spec.arcDegrees(), spec.halfThickness());
        return arc::intersects;
    }

    private static SweptSlashVolume.Vec vector(Vec3 v) { return new SweptSlashVolume.Vec(v.x, v.y, v.z); }
}
