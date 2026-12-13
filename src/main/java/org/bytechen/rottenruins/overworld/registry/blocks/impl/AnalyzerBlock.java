package org.bytechen.rottenruins.overworld.registry.blocks.impl;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** 解析仪外壳：仅支持放置朝向，暂不接入源荷网络、容器或运行逻辑。 */
public final class AnalyzerBlock extends HorizontalDirectionalBlock {

    /** 1.21.1：{@code BlockBehaviour#codec()} 变成抽象方法，方块子类必须给出自己的 MapCodec。 */
    public static final com.mojang.serialization.MapCodec<AnalyzerBlock> CODEC = simpleCodec(AnalyzerBlock::new);

    @Override
    public com.mojang.serialization.MapCodec<? extends AnalyzerBlock> codec() {
        return CODEC;
    }
    public AnalyzerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }
}
