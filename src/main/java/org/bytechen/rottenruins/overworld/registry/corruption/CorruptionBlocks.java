package org.bytechen.rottenruins.overworld.registry.corruption;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.registry.blocks.impl.corruption.CorruptionSpreadBlock;
import org.bytechen.rottenruins.overworld.registry.blocks.impl.corruption.CorruptionGrassBlock;
import org.bytechen.rottenruins.overworld.registry.blocks.impl.corruption.CorruptionVariableHeightCropBlock;
import org.bytechen.rottenruins.overworld.registry.blocks.impl.corruption.FleshbedBlock;
import org.bytechen.rottenruins.overworld.registry.blocks.impl.corruption.RemainsBlock;

import java.util.function.Supplier;

/**
 * 腐化系方块注册表。
 *
 * <p>{@code spread_dirt} / {@code spread_stone} / {@code infection_cobblestone_block} /
 * {@code spread_infection_leaves} / {@code spread_infection_wood} 已是
 * {@link CorruptionSpreadBlock}（随机刻自主扩散，并触发群系跟随）；其余地貌方块仍是
 * {@code cube_all} 满方块，等美术出图后再换模型。以下"特殊模型/数据格式"的方块
 * 已经按 corruption 原实现移植：</p>
 * <ul>
 *   <li>残骸 ×9：{@link RemainsBlock}（六向 facing + 十字交叉模型，datagen 生成）</li>
 *   <li>腐染矮草：{@link CorruptionGrassBlock}（cutout cross，只认腐染泥土）</li>
 *   <li>腐染经络：{@link CorruptionVariableHeightCropBlock}（age/section 三段模型 + 生长）</li>
 *   <li>血肉温床：{@link FleshbedBlock}（手写模型 + 水平朝向 + BlockEntity 交互；
 *       原工程的配方配置与 InfectionItem 转化仍是缺口）</li>
 * </ul>
 * <p>id 沿用 corruption 原 id（KING 系列已剔除）。</p>
 */
@SuppressWarnings("removal")
public class CorruptionBlocks {

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(BuiltInRegistries.BLOCK, HallMod.MODID);

    private static DeferredHolder<Block, Block> block(String name, Supplier<Block> supplier) {
        DeferredHolder<Block, Block> registered = BLOCKS.register(name, supplier);
        CorruptionItems.ITEMS.register(name,
                () -> new net.minecraft.world.item.BlockItem(registered.get(), new Item.Properties()));
        return registered;
    }

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.STONE);
    }

    private static BlockBehaviour.Properties soil() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.DIRT);
    }

    private static BlockBehaviour.Properties organic() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.NETHER_WART_BLOCK);
    }

    /** 植物类（腐染矮草 / 腐染经络）：小麦属性 + 无碰撞 + 瞬间破坏 + 植物音效。 */
    private static BlockBehaviour.Properties plant() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.WHEAT)
                .noCollission()
                .instabreak()
                .sound(SoundType.CROP)
                .noOcclusion();
    }

    public static final DeferredHolder<Block, Block> SPREAD_DIRT =
            block("spread_dirt", () -> new CorruptionSpreadBlock(soil().randomTicks()));
    public static final DeferredHolder<Block, Block> SPREAD_STONE =
            block("spread_stone", () -> new CorruptionSpreadBlock(stone().randomTicks()));
    public static final DeferredHolder<Block, Block> INFECTION_COBBLESTONE_BLOCK =
            block("infection_cobblestone_block", () -> new CorruptionSpreadBlock(stone().randomTicks()));
    public static final DeferredHolder<Block, Block> SPREAD_INFECTION_LEAVES =
            block("spread_infection_leaves",
                    () -> new CorruptionSpreadBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES).randomTicks()));
    public static final DeferredHolder<Block, Block> SPREAD_INFECTION_WOOD =
            // 注意：不能 copy(OAK_LOG)——它的 mapColor 回调会读 RotatedPillarBlock.AXIS，
            // 普通 Block 没有该属性会在注册期直接抛异常。用 OAK_PLANKS 的静态属性。
            block("spread_infection_wood",
                    () -> new CorruptionSpreadBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS).randomTicks()));
    public static final DeferredHolder<Block, Block> CORRUPTION_GRASS =
            block("corruption_grass", () -> new CorruptionGrassBlock(plant().randomTicks()));
    public static final DeferredHolder<Block, Block> CORRUPTION_TRACHEA = block("corruption_trachea", () -> new Block(organic()));
    public static final DeferredHolder<Block, Block> CONNECT_BLOCK = block("connect_block", () -> new Block(organic()));
    public static final DeferredHolder<Block, Block> DECIDUAL_TISSUE_BLOCK = block("decidual_tissue_block", () -> new Block(organic()));
    public static final DeferredHolder<Block, Block> FLESHBED = block("fleshbed", FleshbedBlock::new);
    public static final DeferredHolder<Block, Block> VARIABLE_HEIGHT_CROP =
            block("variable_height_crop",
                    () -> new CorruptionVariableHeightCropBlock(plant().randomTicks()));
    public static final DeferredHolder<Block, Block> SPIRACLE_BLOCK = block("spiracle_block", () -> new Block(organic()));

    public static final DeferredHolder<Block, Block> DEGENERATE_REMAINS_SMALL = block("degenerate_remains_small", RemainsBlock::new);
    public static final DeferredHolder<Block, Block> DEGENERATE_REMAINS_MEDIUM = block("degenerate_remains_medium", RemainsBlock::new);
    public static final DeferredHolder<Block, Block> DEGENERATE_REMAINS_LARGE = block("degenerate_remains_large", RemainsBlock::new);
    public static final DeferredHolder<Block, Block> HOST_REMAINS_SMALL = block("host_remains_small", RemainsBlock::new);
    public static final DeferredHolder<Block, Block> HOST_REMAINS_MEDIUM = block("host_remains_medium", RemainsBlock::new);
    public static final DeferredHolder<Block, Block> HOST_REMAINS_LARGE = block("host_remains_large", RemainsBlock::new);
    public static final DeferredHolder<Block, Block> REFACTORED_REMAINS_SMALL = block("refactored_remains_small", RemainsBlock::new);
    public static final DeferredHolder<Block, Block> REFACTORED_REMAINS_MEDIUM = block("refactored_remains_medium", RemainsBlock::new);
    public static final DeferredHolder<Block, Block> REFACTORED_REMAINS_LARGE = block("refactored_remains_large", RemainsBlock::new);
}
