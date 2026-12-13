package org.bytechen.rottenruins.event.impl;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.registry.RegisterBlock;

import java.util.Map;

/** 王庭感染石块会把紧邻的原版矿吃掉，替换成腐质矿。 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class OreInfectionHandler {

    private static final int INTERVAL = 40;
    private static final int RADIUS = 24;

    private static final class Holder {
            private static final Map<Block, Block> HOSTILE = Map.ofEntries(
                Map.entry(Blocks.COAL_ORE, RegisterBlock.CORRUPTED_COAL_ORE.get()),
                Map.entry(Blocks.DEEPSLATE_COAL_ORE, RegisterBlock.CORRUPTED_COAL_ORE.get()),
                Map.entry(Blocks.IRON_ORE, RegisterBlock.CORRUPTED_IRON_ORE.get()),
                Map.entry(Blocks.DEEPSLATE_IRON_ORE, RegisterBlock.CORRUPTED_IRON_ORE.get()),
                Map.entry(Blocks.COPPER_ORE, RegisterBlock.CORRUPTED_COPPER_ORE.get()),
                Map.entry(Blocks.DEEPSLATE_COPPER_ORE, RegisterBlock.CORRUPTED_COPPER_ORE.get()),
                Map.entry(Blocks.GOLD_ORE, RegisterBlock.CORRUPTED_GOLD_ORE.get()),
                Map.entry(Blocks.DEEPSLATE_GOLD_ORE, RegisterBlock.CORRUPTED_GOLD_ORE.get()),
                Map.entry(Blocks.EMERALD_ORE, RegisterBlock.CORRUPTED_EMERALD_ORE.get()),
                Map.entry(Blocks.DEEPSLATE_EMERALD_ORE, RegisterBlock.CORRUPTED_EMERALD_ORE.get()),
                Map.entry(Blocks.LAPIS_ORE, RegisterBlock.CORRUPTED_LAPIS_ORE.get()),
                Map.entry(Blocks.DEEPSLATE_LAPIS_ORE, RegisterBlock.CORRUPTED_LAPIS_ORE.get()),
                Map.entry(Blocks.DIAMOND_ORE, RegisterBlock.COLLAPSE_DIAMOND_ORE.get()),
                Map.entry(Blocks.DEEPSLATE_DIAMOND_ORE, RegisterBlock.COLLAPSE_DIAMOND_ORE.get()),
                Map.entry(Blocks.REDSTONE_ORE, RegisterBlock.COMPILED_DUST_ORE.get()),
                Map.entry(Blocks.DEEPSLATE_REDSTONE_ORE, RegisterBlock.COMPILED_DUST_ORE.get()));
    }


    private OreInfectionHandler() {
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (level.getGameTime() % INTERVAL != 0 || level.players().isEmpty()) {
            return;
        }
        RandomSource random = level.random;
        for (ServerPlayer player : level.players()) {
            for (int i = 0; i < 32; i++) {
                BlockPos pos = player.blockPosition().offset(
                        random.nextInt(RADIUS * 2 + 1) - RADIUS,
                        random.nextInt(32) - 16,
                        random.nextInt(RADIUS * 2 + 1) - RADIUS);
                tryInfect(level, pos, random);
            }
        }
    }

    private static void tryInfect(ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.isLoaded(pos)) return;
        BlockState state = level.getBlockState(pos);
        Block replacement = Holder.HOSTILE.get(state.getBlock());
        if (replacement == null || random.nextFloat() >= 0.12F) {
            return;
        }
        if (!touchesHallStone(level, pos)) {
            return;
        }
        level.setBlock(pos, replacement.defaultBlockState(), 2);
    }

    private static boolean touchesHallStone(ServerLevel level, BlockPos pos) {
        for (var direction : net.minecraft.core.Direction.values()) {
            BlockPos neighbor = pos.relative(direction);
            if (!level.isLoaded(neighbor)) continue;
            BlockState near = level.getBlockState(neighbor);
            if (near.is(RegisterBlock.HALL_STONE.get())) {
                return true;
            }
        }
        return false;
    }
}
