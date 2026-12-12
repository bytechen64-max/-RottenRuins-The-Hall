package org.bytechen.rottenruins.platform.minecraft.worldgen;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.bytechen.rottenruins.core.worldgen.RadialFalloff;

/**
 * 把大陆噪声按世界中心半径重映射的密度节点（规则在 {@link RadialFalloff}）。
 * <p>
 * 同时供两处使用，保证群系与地形同源：
 * <ul>
 *   <li>{@code NoiseRouter.continents} —— 决定海／陆群系（气候 continentalness 轴）；</li>
 *   <li>{@code SurrealTerrainDensity} 的 {@code continents} 入参 —— 决定地貌强度与海盆深度。</li>
 * </ul>
 * 不持有世界／服务器对象，坐标取自 {@link FunctionContext}。
 */
public record RadialFalloffDensity(DensityFunction original) implements DensityFunction {

    public static final KeyDispatchDataCodec<RadialFalloffDensity> CODEC = KeyDispatchDataCodec.of(
            RecordCodecBuilder.mapCodec(instance -> instance.group(
                    DensityFunction.HOLDER_HELPER_CODEC.fieldOf("original").forGetter(RadialFalloffDensity::original)
            ).apply(instance, RadialFalloffDensity::new)));

    @Override
    public double compute(FunctionContext context) {
        return RadialFalloff.continent(original.compute(context), context.blockX(), context.blockZ());
    }

    @Override
    public void fillArray(double[] values, ContextProvider provider) {
        provider.fillAllDirectly(values, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new RadialFalloffDensity(original.mapAll(visitor)));
    }

    @Override
    public double minValue() {
        return Math.min(original.minValue(), RadialFalloff.OCEAN_VALUE);
    }

    @Override
    public double maxValue() {
        return Math.max(original.maxValue() + RadialFalloff.CENTER_BOOST, RadialFalloff.CENTER_BOOST);
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
