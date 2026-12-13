package org.bytechen.rottenruins.platform.forge.worldgen;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.content.worldgen.IslandVegetationFeature;
import org.bytechen.rottenruins.platform.minecraft.worldgen.RadialFalloffDensity;
import org.bytechen.rottenruins.platform.minecraft.worldgen.SurrealTerrainDensity;

/**
 * 超现实地形/群系的 worldgen 注册（1.21.1 版）。
 *
 * <h3>重建时的三处迁移（都对过源码）</h3>
 * <ul>
 *   <li>{@code Registries.DENSITY_FUNCTION_TYPE} 在 21.1 是
 *       {@code ResourceKey<Registry<MapCodec<? extends DensityFunction>>>} —— 注册表存的是
 *       {@code MapCodec} 而不是 {@code Codec}，所以 {@code DENSITIES} 的类型与注册值都要跟着改
 *       （{@code XxxDensity.CODEC} 本身就是 {@code MapCodec}，老的 {@code .codec()} 反而多余）。</li>
 *   <li>{@code RegistryObject} → {@code DeferredHolder}；因为 {@code FEATURES} 是
 *       {@code DeferredRegister<Feature<?>>}，所以持有者类型必须是
 *       {@code DeferredHolder<Feature<?>, IslandVegetationFeature>}（registry / task-16 的回填）。</li>
 *   <li>事件订阅已切换到 NeoForge。</li>
 * </ul>
 */
public final class SurrealWorldgen {
    private static final DeferredRegister<MapCodec<? extends DensityFunction>> DENSITIES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, HallMod.MODID);
    private static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, HallMod.MODID);
    public static final DeferredHolder<Feature<?>, IslandVegetationFeature> ISLAND_VEGETATION =
            FEATURES.register("island_vegetation", IslandVegetationFeature::new);
    static {
        DENSITIES.register("surreal_terrain", () -> SurrealTerrainDensity.CODEC.codec());
        DENSITIES.register("radial_falloff", () -> RadialFalloffDensity.CODEC.codec());
    }
    private SurrealWorldgen() {}
    public static void register(IEventBus bus) { DENSITIES.register(bus); FEATURES.register(bus); }
}
