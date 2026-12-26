package org.bytechen.rottenruins.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.bytechen.rottenruins.api.boomerang.IBoomerangItem;
import org.bytechen.rottenruins.gameplay.boomerang.BoomerangAim;
import org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry;
import org.bytechen.rottenruins.overworld.registry.RegisterItem;
import org.bytechen.rottenruins.overworld.registry.entities.projectile.BoomerangEntity;

@GameTestHolder("rotten_ruins_boomerang_tests")
@PrefixGameTestTemplate(false)
public final class BoomerangGameTests {
    @GameTest(template = "empty", batch = "boomerang")
    public static void cosmicRangeAndReturn(GameTestHelper helper) {
        Player player = player(helper);
        player.setXRot(-90);
        BoomerangEntity projectile = BoomerangEntity.create(helper.getLevel(), player,
                new ItemStack(RegisterItem.COSMIC_BOOMERANG.get()));
        Vec3 origin = projectile.position();
        double furthest = 0;
        for (int tick = 0; tick < 45 && !projectile.isRemoved(); tick++) {
            projectile.tick();
            furthest = Math.max(furthest, projectile.position().distanceTo(origin));
        }
        helper.assertTrue(Math.abs(furthest - 30.0D) < 1.0e-5D, "The cosmic throw must turn at 30 blocks");
        helper.assertTrue(projectile.isRemoved() && projectile.position().distanceTo(origin) <= 0.75D,
                "The cosmic boomerang must return after reaching its range");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "boomerang")
    public static void cosmicImpactSetsHealthToZero(GameTestHelper helper) {
        Player player = player(helper);
        var cow = EntityType.COW.create(helper.getLevel());
        cow.setPos(player.position().add(0, 0.5, 2.5));
        cow.invulnerableTime = 20;
        helper.getLevel().addFreshEntity(cow);
        BoomerangEntity projectile = BoomerangEntity.create(helper.getLevel(), player,
                new ItemStack(RegisterItem.COSMIC_BOOMERANG.get()));
        for (int tick = 0; tick < 3 && !projectile.isReturning(); tick++) projectile.tick();
        helper.assertTrue(projectile.isReturning() && cow.getHealth() == 0.0F && cow.isDeadOrDying(),
                "A cosmic hit must set health to zero during hurt cooldown and turn back");
        projectile.discard();
        cow.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "boomerang")
    public static void survivalLaunchAndCooldown(GameTestHelper helper) {
        Player player = player(helper);
        ItemStack stack = new ItemStack(RegisterItem.HALL_BOOMERANG.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem() == stack && stack.getCount() == 1 && stack.getDamageValue() == 1,
                "Launch must retain the held stack and charge exactly one durability");
        helper.assertTrue(player.getCooldowns().isOnCooldown(stack.getItem()), "Launch must start cooldown");
        stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(stack.getDamageValue() == 1, "Cooldown must reject a second launch without charging durability");
        var projectiles = helper.getLevel().getEntitiesOfClass(BoomerangEntity.class,
                player.getBoundingBox().inflate(2), entity -> entity.getOwner() == player);
        helper.assertTrue(projectiles.size() == 1, "Cooldown must prevent a second projectile");
        projectiles.forEach(BoomerangEntity::discard);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "boomerang")
    public static void offhandAndCreativeCosts(GameTestHelper helper) {
        Player player = player(helper);
        ItemStack main = new ItemStack(net.minecraft.world.item.Items.STICK);
        ItemStack stack = new ItemStack(RegisterItem.HALL_BOOMERANG.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, main);
        player.setItemInHand(InteractionHand.OFF_HAND, stack);
        stack.use(helper.getLevel(), player, InteractionHand.OFF_HAND);
        helper.assertTrue(player.getOffhandItem() == stack && stack.getDamageValue() == 1 && player.getMainHandItem() == main,
                "Offhand launch must charge only the offhand boomerang");
        player.getCooldowns().removeCooldown(stack.getItem());
        player.getAbilities().instabuild = true;
        stack.use(helper.getLevel(), player, InteractionHand.OFF_HAND);
        helper.assertTrue(stack.getDamageValue() == 1 && stack.getCount() == 1,
                "Creative launch must retain count and durability");
        helper.getLevel().getEntitiesOfClass(BoomerangEntity.class, player.getBoundingBox().inflate(2),
                entity -> entity.getOwner() == player).forEach(BoomerangEntity::discard);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "boomerang")
    public static void returnDoesNotRefundOrDuplicate(GameTestHelper helper) {
        Player player = player(helper);
        ItemStack stack = new ItemStack(RegisterItem.HALL_BOOMERANG.get());
        stack.setDamageValue(10);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BoomerangEntity projectile = BoomerangEntity.create(helper.getLevel(), player, stack);
        projectile.beginReturn();
        projectile.tick();
        helper.assertTrue(projectile.isRemoved(), "Projectile at its owner must finish returning");
        helper.assertTrue(player.getMainHandItem() == stack && stack.getCount() == 1 && stack.getDamageValue() == 10,
                "Returning must neither create an inventory stack nor repair/recharge the held item");
        helper.assertTrue(player.getInventory().countItem(stack.getItem()) == 1, "Returning must not duplicate items");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "boomerang")
    public static void sweptEntityHitReturnsAndDamages(GameTestHelper helper) {
        Player player = player(helper);
        var cow = EntityType.COW.create(helper.getLevel());
        cow.setNoAi(true);
        cow.setNoGravity(true);
        cow.setPos(player.position().add(0, 0.5, 2.5));
        helper.getLevel().addFreshEntity(cow);
        BoomerangEntity projectile = BoomerangEntity.create(helper.getLevel(), player, new ItemStack(RegisterItem.HALL_BOOMERANG.get()));
        for (int i = 0; i < 4 && !projectile.isReturning(); i++) projectile.tick();
        helper.assertTrue(projectile.isReturning() && cow.getHealth() < cow.getMaxHealth(),
                "Swept collision must damage a target and start the return leg");
        helper.assertTrue(player.getHealth() == player.getMaxHealth(), "Owner must never be hit");
        projectile.discard();
        cow.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "boomerang")
    public static void blockCollisionAndSavedReturn(GameTestHelper helper) {
        Player player = player(helper);
        BlockPos wall = BlockPos.containing(player.getEyePosition().add(0, 0, 2));
        helper.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        BoomerangEntity projectile = BoomerangEntity.create(helper.getLevel(), player, new ItemStack(RegisterItem.HALL_BOOMERANG.get()));
        for (int i = 0; i < 4 && !projectile.isReturning(); i++) projectile.tick();
        helper.assertTrue(projectile.isReturning(), "A wall must turn the boomerang back");
        CompoundTag saved = new CompoundTag();
        projectile.addAdditionalSaveData(saved);
        BoomerangEntity loaded = new BoomerangEntity(EntityTypeRegistry.BOOMERANG.get(), helper.getLevel());
        loaded.readAdditionalSaveData(saved);
        helper.assertTrue(loaded.isReturning() && loaded.getItem().is(RegisterItem.HALL_BOOMERANG.get()),
                "Saved projectile must retain its item and return state");
        projectile.discard();
        loaded.discard();
        helper.getLevel().setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "boomerang")
    public static void timedReturnAndMissingOwnerCleanup(GameTestHelper helper) {
        Player player = player(helper);
        BoomerangEntity projectile = BoomerangEntity.create(helper.getLevel(), player, new ItemStack(RegisterItem.HALL_BOOMERANG.get()));
        projectile.setPos(player.position().add(0, 12, 0));
        projectile.setDeltaMovement(new Vec3(0, 0.9, 0));
        IBoomerangItem behavior = (IBoomerangItem) projectile.getItem().getItem();
        int outboundTicks = behavior.outboundTicks(projectile.getItem());
        for (int i = 0; i < outboundTicks; i++) projectile.tick();
        helper.assertTrue(projectile.isReturning(), "Unobstructed flight must turn back after outbound duration");
        player.discard();
        projectile.tick();
        helper.assertTrue(projectile.isRemoved(), "A projectile without its owner must be removed");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "boomerang")
    public static void returnTurnsAndCatches(GameTestHelper helper) {
        Player player = player(helper);
        BoomerangEntity projectile = throwWithView(helper, player, -8, 0);
        projectile.setPos(projectile.position().add(0, 0, 9));
        Vec3 outbound = projectile.getDeltaMovement().normalize();
        projectile.beginReturn();
        projectile.tick();
        Vec3 returning = projectile.getDeltaMovement().normalize();
        double alignment = outbound.dot(returning);
        helper.assertTrue(alignment > 0.7D && alignment < 0.99D,
                "The first return step must turn without reversing direction");
        for (int i = 0; i < 32 && !projectile.isRemoved(); i++) projectile.tick();
        helper.assertTrue(projectile.isRemoved()
                        && projectile.position().distanceTo(player.getEyePosition().add(0, -0.15D, 0)) <= 0.75D,
                "An unobstructed curved return must reach the catch point well before expiry");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "boomerang")
    public static void neutralThrowFliesStraightOutAndBack(GameTestHelper helper) {
        Player player = player(helper);
        player.setPos(player.position().add(0, 12, 0));
        player.setXRot(-15);
        BoomerangEntity projectile = throwWithView(helper, player, -4, 0);
        Vec3 origin = projectile.position();
        Vec3 direction = projectile.getDeltaMovement().normalize();

        for (int i = 0; i < 32 && !projectile.isRemoved(); i++) {
            Vec3 before = projectile.position();
            projectile.tick();
            if (projectile.isRemoved()) break;

            Vec3 displacement = projectile.position().subtract(before);
            helper.assertTrue(displacement.cross(direction).lengthSqr() < 1.0e-10D,
                    "Neutral flight must stay on the launch line, including its pitch");
            double alongLine = displacement.dot(direction);
            helper.assertTrue(projectile.isReturning() ? alongLine < 0 : alongLine > 0,
                    "Neutral flight must reverse along the line immediately when return starts");
        }
        helper.assertTrue(projectile.isReturning() && projectile.isRemoved()
                        && projectile.position().distanceTo(origin) <= 0.75D,
                "Neutral flight must reach the catch point");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "boomerang")
    public static void throwFollowsViewTurnPastThreshold(GameTestHelper helper) {
        helper.assertTrue(outboundYawChange(helper, 179, -173) > 1, "Right turn across yaw wrap must curve right");
        helper.assertTrue(outboundYawChange(helper, -179, 173) < -1, "Left turn across yaw wrap must curve left");
        helper.assertTrue(Math.abs(outboundYawChange(helper, 179, -178)) < 0.01F,
                "A small turn across yaw wrap must fly straight");
        helper.assertTrue(Math.abs(outboundYawChange(helper, 0, -4)) < 0.01F,
                "The threshold itself must fly straight");
        helper.succeed();
    }

    private static float outboundYawChange(GameTestHelper helper, float previousYaw, float throwYaw) {
        Player player = player(helper);
        BoomerangEntity projectile = throwWithView(helper, player, previousYaw, throwYaw);
        projectile.setPos(projectile.position().add(0, 12, 0));
        float initialYaw = projectile.getYRot();
        player.setYRot(previousYaw);
        for (int i = 0; i < 5; i++) projectile.tick();
        float change = Mth.wrapDegrees(projectile.getYRot() - initialYaw);
        projectile.discard();
        return change;
    }

    private static BoomerangEntity throwWithView(GameTestHelper helper, Player player, float previousYaw, float throwYaw) {
        player.setYRot(previousYaw);
        BoomerangAim.sample(player);
        player.setYRot(throwYaw);
        BoomerangEntity projectile = BoomerangEntity.create(helper.getLevel(), player,
                new ItemStack(RegisterItem.HALL_BOOMERANG.get()));
        BoomerangAim.clear(player.getUUID());
        return projectile;
    }

    private static Player player(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 3, 2)));
        player.moveTo(pos.x, pos.y, pos.z, 0, 0);
        player.getAbilities().instabuild = false;
        player.setNoGravity(true);
        return player;
    }
}
