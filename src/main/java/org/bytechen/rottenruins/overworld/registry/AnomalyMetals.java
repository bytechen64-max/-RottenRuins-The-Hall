package org.bytechen.rottenruins.overworld.registry;

import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.RegistryObject;

public final class AnomalyMetals {
    public static final RegistryObject<Block> LIGHT_ORE = ore("light_anomaly_metal_ore", Blocks.DIAMOND_ORE);
    public static final RegistryObject<Block> DEEPSLATE_LIGHT_ORE = ore("deepslate_light_anomaly_metal_ore", Blocks.DEEPSLATE_DIAMOND_ORE);
    public static final RegistryObject<Item> RAW_LIGHT_METAL = RegisterItem.registerSimpleItem("raw_light_anomaly_metal");
    public static final RegistryObject<Item> LIGHT_STEEL = RegisterItem.registerSimpleItem("light_anomaly_steel");
    public static final RegistryObject<Block> LIGHT_STEEL_BLOCK = steelBlock("light_anomaly_steel_block", false);
    public static final RegistryObject<Block> LIGHT_GRATE = steelBlock("light_anomaly_steel_grate", true);

    public static final RegistryObject<Block> HEAVY_ORE = ore("heavy_anomaly_metal_ore", Blocks.DIAMOND_ORE);
    public static final RegistryObject<Block> DEEPSLATE_HEAVY_ORE = ore("deepslate_heavy_anomaly_metal_ore", Blocks.DEEPSLATE_DIAMOND_ORE);
    public static final RegistryObject<Item> RAW_HEAVY_METAL = RegisterItem.registerSimpleItem("raw_heavy_anomaly_metal");
    public static final RegistryObject<Item> HEAVY_STEEL = RegisterItem.registerSimpleItem("heavy_anomaly_steel");
    public static final RegistryObject<Block> HEAVY_STEEL_BLOCK = steelBlock("heavy_anomaly_steel_block", false);
    public static final RegistryObject<Block> HEAVY_FRAME = steelBlock("heavy_anomaly_steel_frame", true);

    private AnomalyMetals() {}

    /** Initialize these entries before the shared block and item registers are attached. */
    public static void init() {}

    private static RegistryObject<Block> ore(String name, Block base) {
        return RegisterBlock.registerBlockWithItem(name, () -> new Block(BlockBehaviour.Properties.copy(base)));
    }

    private static RegistryObject<Block> steelBlock(String name, boolean open) {
        return RegisterBlock.registerBlockWithItem(name, () -> {
            var properties = BlockBehaviour.Properties.copy(Blocks.DIAMOND_BLOCK).sound(SoundType.METAL);
            return new Block(open ? properties.noOcclusion() : properties);
        });
    }
}
