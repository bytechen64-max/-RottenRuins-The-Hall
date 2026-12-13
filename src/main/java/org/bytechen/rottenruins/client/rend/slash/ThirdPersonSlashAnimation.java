package org.bytechen.rottenruins.client.rend.slash;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/** The arm follows the original weapon pose, solved from the unmodified vanilla model. */
public final class ThirdPersonSlashAnimation {
    private static final float PIXEL = 1 / 16.0F;
    private static final float PALM_Y = 9 * PIXEL;

    private record ArmPose(ModelPart part, float x, float y, float z, float xRot, float yRot, float zRot) {
        ArmPose(ModelPart part) {
            this(part, part.x, part.y, part.z, part.xRot, part.yRot, part.zRot);
        }

        void restore() {
            part.setPos(x, y, z);
            part.setRotation(xRot, yRot, zRot);
        }
    }

    private record Frame(int entityId, ItemSlashAnimation.Frame weapon, ArmPose arm, ArmPose sleeve) {}
    private static final Map<PlayerModel<?>, Frame> FRAMES = new WeakHashMap<>();

    private ThirdPersonSlashAnimation() {}

    public static void poseArm(PlayerModel<?> model, AbstractClientPlayer player, Matrix4f root) {
        if (!player.isAlive() || player.isSpectator() || player.isSleeping() || model.young
                || player.isVisuallySwimming() || player.isFallFlying()) return;

        InteractionHand hand = slashHand(player);
        if (hand == null) return;
        ItemStack stack = player.getItemInHand(hand);
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        SlashMotion.Pose motion = ItemSlashAnimation.pose(player, hand, stack, partialTick, false);
        if (motion == null) return;

        HumanoidArm side = armOf(player, hand);
        boolean left = side == HumanoidArm.LEFT;
        ItemDisplayContext display = left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        ItemSlashAnimation.Frame weapon = solveWeapon(model, player, stack, display, side, root, motion, partialTick);
        if (weapon == null) return;

        ModelPart arm = left ? model.leftArm : model.rightArm;
        ModelPart sleeve = left ? model.leftSleeve : model.rightSleeve;
        FRAMES.put(model, new Frame(player.getId(), weapon, new ArmPose(arm), new ArmPose(sleeve)));
        followGrip(root, weapon, motion.weight(), arm, sleeve, left);
    }

    /** 当前这一刀出自哪只手；双持交替时会是副手。没有进行中的挥砍返回 null。 */
    private static InteractionHand slashHand(LivingEntity entity) {
        if (!(entity instanceof AbstractClientPlayer player)) return null;
        var active = org.bytechen.rottenruins.client.combat.slash.SlashClient.active(player);
        return active == null ? null : active.visual().hand();
    }

    /** 手对应的身体侧；副手永远在主手的另一侧。 */
    private static HumanoidArm armOf(LivingEntity entity, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? entity.getMainArm() : entity.getMainArm().getOpposite();
    }

    public static void finish(PlayerModel<?> model) {
        Frame frame = FRAMES.remove(model);
        if (frame != null) {
            frame.arm().restore();
            frame.sleeve().restore();
        }
    }

    public static ItemSlashAnimation.Frame weaponFor(ArmedModel model, LivingEntity entity, ItemStack stack,
                                                    ItemDisplayContext display, HumanoidArm side, Matrix4f root) {
        InteractionHand hand = slashHand(entity);
        if (hand == null || side != armOf(entity, hand)) return null;
        if (model instanceof PlayerModel<?> playerModel) {
            Frame frame = FRAMES.get(playerModel);
            if (frame != null && frame.entityId() == entity.getId()) return frame.weapon();
        }
        // Other model render paths still get the original weapon transform.
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        SlashMotion.Pose motion = ItemSlashAnimation.pose(entity, hand, stack, partialTick, false);
        if (motion == null) return null;
        return solveWeapon(model, entity, stack, display, side, root, motion, partialTick);
    }

    private static ItemSlashAnimation.Frame solveWeapon(ArmedModel model, LivingEntity entity, ItemStack stack,
                                                        ItemDisplayContext display, HumanoidArm side, Matrix4f root,
                                                        SlashMotion.Pose motion, float partialTick) {
        boolean left = side == HumanoidArm.LEFT;
        PoseStack idle = new PoseStack();
        idle.last().pose().set(root);
        model.translateToHand(side, idle);
        idle.mulPose(Axis.XP.rotationDegrees(-90));
        idle.mulPose(Axis.YP.rotationDegrees(180));
        idle.translate((left ? -1 : 1) / 16.0F, 0.125F, -0.625F);
        return ItemSlashAnimation.solve(root, entity, stack, display, left, motion, 0, idle.last().pose(), partialTick);
    }

    private static void followGrip(Matrix4f root, ItemSlashAnimation.Frame weapon, float weight,
                                   ModelPart arm, ModelPart sleeve, boolean left) {
        Matrix4f toModel = new Matrix4f(root).invert();
        Vector3f shoulder = new Vector3f(arm.x, arm.y, arm.z).mul(PIXEL);
        Vector3f fromShoulder = toModel.transformPosition(new Vector3f(weapon.grip())).sub(shoulder);
        Vector3f idleGrip = toModel.transformPosition(new Vector3f(weapon.idleGrip())).sub(shoulder);
        Quaternionf idle = new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot);
        // Half a pixel toward the palm center is inside both the slim and regular arm.
        float palmX = (left ? 0.5F : -0.5F) * PIXEL * arm.xScale;
        Vector3f localPalm = new Vector3f(palmX, PALM_Y * arm.yScale, 0);
        Vector3f idlePalm = idle.transform(localPalm, new Vector3f());
        // Fade the resting grip offset at entry and recovery so the limb returns to its vanilla pose.
        fromShoulder.fma(1 - weight, idleGrip.negate().add(idlePalm));
        if (!fromShoulder.isFinite() || !localPalm.isFinite() || localPalm.lengthSquared() <= 0.000001F) return;

        Quaternionf aimed = new Quaternionf(idle);
        if (fromShoulder.lengthSquared() > 0.000001F) {
            Vector3f direction = fromShoulder.normalize(new Vector3f());
            aimed.rotationTo(idlePalm.normalize(), direction).mul(idle).normalize();
        }
        Vector3f angles = aimed.getEulerAnglesZYX(new Vector3f());
        // Move the pivot by the remaining reach so the rigid arm lands at the grip.
        Vector3f shift = fromShoulder.sub(aimed.transform(localPalm)).div(PIXEL);
        arm.setPos(arm.x + shift.x, arm.y + shift.y, arm.z + shift.z);
        arm.setRotation(angles.x, angles.y, angles.z);
        sleeve.setPos(sleeve.x + shift.x, sleeve.y + shift.y, sleeve.z + shift.z);
        sleeve.setRotation(angles.x, angles.y, angles.z);
    }
}
