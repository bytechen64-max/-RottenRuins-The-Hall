package org.bytechen.rottenruins.overworld.registry.blocks.impl;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.overworld.registry.RegisterBlock;

/**
 * 异常不稳定晶矿：贴地生长的四阶段晶体，长满后有极小概率在附近感染石上生出随机类型的新晶。
 */
public class AnomalyCrystalBlock extends Block {

    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    private static final List<VoxelShape> SHAPES = List.of(
            box(6.0D, 0.0D, 6.0D, 10.0D, 4.0D, 10.0D),
            box(5.0D, 0.0D, 5.0D, 11.0D, 6.0D, 11.0D),
            box(4.0D, 0.0D, 4.0D, 12.0D, 9.0D, 12.0D),
            box(2.0D, 0.0D, 2.0D, 14.0D, 12.0D, 14.0D));
    private static final int GROW_CHANCE = 5;
    private static final double SPREAD_CHANCE = 1.0E-10D;

    private final AnomalyType anomalyType;

    public AnomalyCrystalBlock(AnomalyType anomalyType) {
        super(BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .strength(1.5F)
                .sound(SoundType.AMETHYST)
                .noOcclusion()
                .randomTicks()
                .lightLevel(state -> 2 + state.getValue(AGE)));
        this.anomalyType = anomalyType;
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }

    public AnomalyType anomalyType() {
        return anomalyType;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(AGE));
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState();
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (age < 3) {
            if (random.nextInt(GROW_CHANCE) == 0) {
                level.setBlock(pos, state.setValue(AGE, age + 1), 2);
            }
            return;
        }
        if (random.nextDouble() < SPREAD_CHANCE) {
            spread(level, pos, random);
        }
    }

    private void spread(ServerLevel level, BlockPos pos, RandomSource random) {
        Block target = pickType(level, pos, random);
        for (int attempt = 0; attempt < 6; attempt++) {
            BlockPos base = pos.offset(random.nextInt(7) - 3, random.nextInt(3) - 1, random.nextInt(7) - 3);
            BlockPos above = base.above();
            if (!level.isEmptyBlock(above) || !level.getBlockState(base).isFaceSturdy(level, base, Direction.UP)) {
                continue;
            }
            level.setBlock(above, target.defaultBlockState(), 2);
            return;
        }
    }

    /** 按周围环境选类型：岩浆/沙/下界→热，雪/冰/水→冷，陶土/深板岩/矿道→酸，其余随机。 */
    private Block pickType(ServerLevel level, BlockPos pos, RandomSource random) {
        int heat = 0;
        int cold = 0;
        int acid = 0;
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-3, -2, -3), pos.offset(3, 2, 3))) {
            BlockState state = level.getBlockState(near);
            if (state.is(Blocks.LAVA) || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.FIRE)
                    || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.NETHERRACK)
                    || state.is(Blocks.SAND) || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SAND)) {
                heat++;
            } else if (state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.ICE)
                    || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE) || state.is(Blocks.WATER)) {
                cold++;
            } else if (state.is(Blocks.CLAY) || state.is(Blocks.TERRACOTTA) || state.is(Blocks.DEEPSLATE)
                    || state.is(Blocks.RAIL) || state.is(Blocks.COBBLESTONE) || state.is(Blocks.OAK_PLANKS)) {
                acid++;
            } else if (state.getBlock() instanceof AnomalyCrystalBlock) {
                acid += 3;
            }
        }
        int best = Math.max(heat, Math.max(cold, acid));
        if (best <= 0) {
            return randomType(random);
        }
        if (acid == best) {
            return RegisterBlock.ACID_ANOMALY_CRYSTAL.get();
        }
        if (heat == best) {
            return RegisterBlock.HEAT_ANOMALY_CRYSTAL.get();
        }
        return RegisterBlock.COLD_ANOMALY_CRYSTAL.get();
    }

    private static Block randomType(RandomSource random) {
        return switch (random.nextInt(3)) {
            case 0 -> RegisterBlock.COLD_ANOMALY_CRYSTAL.get();
            case 1 -> RegisterBlock.HEAT_ANOMALY_CRYSTAL.get();
            default -> RegisterBlock.ACID_ANOMALY_CRYSTAL.get();
        };
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (!level.isClientSide && !state.canSurvive(level, pos)) {
            level.destroyBlock(pos, true);
        }
    }
}
