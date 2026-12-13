package org.bytechen.rottenruins.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.core.registries.BuiltInRegistries;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.gameplay.infection.blockspread.BlockSpreadManager;
import org.bytechen.rottenruins.platform.forge.infection.capability.CapabilityRegistry;
import org.bytechen.rottenruins.gameplay.infection.difficulty.DifficultyHelper;
import org.bytechen.rottenruins.platform.forge.infection.difficulty.GlobalDifficultyData;
import org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry;

@GameTestHolder(HallMod.MODID)
@PrefixGameTestTemplate(false)
public final class InfectionCoreGameTests {
    @GameTest(template = "potential_empty", batch = "infection_core")
    public static void infectedPlayerSpawnsWithInheritedSynchedData(GameTestHelper helper) {
        var player = helper.spawn(EntityTypeRegistry.INF_PLAYER.get(), new BlockPos(1, 2, 1));
        helper.assertTrue(player.isAlive(), "The infected player must initialize its inherited entity data");
        helper.succeed();
    }


    @GameTest(template = "potential_empty", batch = "infection_core")
    public static void deathEventCountsOnceAndInfects(GameTestHelper helper) {
        helper.assertTrue(!ModList.get().isLoaded("infcore"), "Core must work without a standalone mod");
        var killer = helper.spawn(EntityTypeRegistry.SCOUT.get(), new BlockPos(1, 2, 1));
        killer.setNoAi(true);
        var victim = helper.spawn(EntityType.SKELETON, new BlockPos(2, 2, 1));
        killer.getKillCount();
        helper.assertTrue(killer.hasData(CapabilityRegistry.KILL_COUNT),
                "Rotten Ruins must attach the infection capability");
        killer.setKillCount(0);
        NeoForge.EVENT_BUS.post(new LivingDeathEvent(victim, victim.damageSources().mobAttack(killer)));
        helper.assertTrue(killer.getKillCount() == 1, "One death event must count exactly once");
        helper.assertTrue(victim.isRemoved(), "The infection rule must replace the skeleton");
        helper.assertTrue(!helper.getLevel().getEntities(EntityTypeRegistry.INF_SKELETON.get(),
                victim.getBoundingBox().inflate(1), entity -> true).isEmpty(),
                "The infected skeleton must be spawned from the bundled rule");
        helper.succeed();
    }

    @GameTest(template = "potential_empty", batch = "infection_core")
    public static void legacyKillCountLoadsFromEntityNbt(GameTestHelper helper) {
        var entity = helper.spawn(EntityTypeRegistry.SCOUT.get(), new BlockPos(1, 2, 1));
        entity.setNoAi(true);
        CompoundTag saved = entity.serializeNBT(helper.getLevel().registryAccess());
        var registryAccess = helper.getLevel().registryAccess();
        entity.setKillCount(42);
        helper.assertTrue(entity.serializeNBT(registryAccess).getCompound("neoforge:attachments").contains("rotten_ruins:kill_count"),
                "Save kill count in the NeoForge attachment");
        CompoundTag caps = new CompoundTag();
        CompoundTag legacy = new CompoundTag();
        legacy.putInt("killCount", 27);
        legacy.putBoolean("enabled", true);
        caps.put("infcore:kill_count", legacy);
        saved.remove("neoforge:attachments");
        saved.put("ForgeCaps", caps);
        entity.deserializeNBT(registryAccess, saved);
        helper.assertTrue(entity.getKillCount() == 27, "Read the old save's kill count");
        helper.succeed();
    }

    @GameTest(template = "potential_empty", batch = "infection_core")
    public static void bundledSpreadRuleConvertsDirt(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
        boolean spread = BlockSpreadManager.applySpread(helper.getLevel(), pos,
                ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "spread"));
        helper.assertTrue(spread, "Find the bundled infcore_blockspread rule");
        helper.assertTrue(ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "hall_dirt").equals(
                BuiltInRegistries.BLOCK.getKey(helper.getLevel().getBlockState(pos).getBlock())),
                "Dirt must convert to hall dirt");
        helper.succeed();
    }

    @GameTest(template = "potential_empty", batch = "infection_core")
    public static void legacyDifficultyStorageAndCommandRemainAvailable(GameTestHelper helper) {
        var overworld = helper.getLevel().getServer().overworld();
        var storage = overworld.getDataStorage();
        // 1.21.1: DimensionDataStorage#computeIfAbsent 改为收 SavedData.Factory。
        var previous = storage.computeIfAbsent(new net.minecraft.world.level.saveddata.SavedData.Factory<>(
                GlobalDifficultyData::new, GlobalDifficultyData::load),
                "infcore_global_difficulty");
        CompoundTag legacy = new CompoundTag();
        legacy.putString("difficulty", "infcore:hard");
        try {
            storage.set("infcore_global_difficulty", GlobalDifficultyData.load(legacy, overworld.registryAccess()));
            helper.assertTrue("infcore:hard".equals(DifficultyHelper.getDifficulty(helper.getLevel()).toString()),
                    "Difficulty helper must read the legacy save name and ID");
            helper.assertTrue(helper.getLevel().getServer().getCommands().getDispatcher()
                    .getRoot().getChild("infcore") != null, "Register the legacy difficulty command");
        } finally {
            storage.set("infcore_global_difficulty", previous);
        }
        helper.succeed();
    }
}
