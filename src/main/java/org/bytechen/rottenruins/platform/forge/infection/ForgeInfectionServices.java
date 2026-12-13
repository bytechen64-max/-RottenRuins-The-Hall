package org.bytechen.rottenruins.platform.forge.infection;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import org.bytechen.rottenruins.api.infection.event.BlockSpreadEvent;
import org.bytechen.rottenruins.api.infection.event.EntityEvolveEvent;
import org.bytechen.rottenruins.gameplay.infection.InfectionRuntime;
import org.bytechen.rottenruins.platform.forge.infection.difficulty.GlobalDifficultyData;

/**
 * Registry resolution, event delivery and persistent difficulty for the Forge runtime（1.21.1 版）。
 *
 * <h3>迁移点</h3>
 * <ol>
 *   <li>{@code ForgeRegistries.ENTITY_TYPES/BLOCKS} → {@code BuiltInRegistries.ENTITY_TYPE/BLOCK}；
 *       且 21.1 的 {@code Registry} <b>没有 {@code getValue(ResourceLocation)}</b>，只有
 *       {@code get(ResourceLocation)}（源码核验）→ 两处 {@code getValue} 改 {@code get}。</li>
 *   <li>{@code MinecraftForge.EVENT_BUS} → {@code NeoForge.EVENT_BUS}。</li>
 *   <li>{@code DimensionDataStorage#computeIfAbsent(Function, Supplier, String)} 三参已删除 →
 *       {@code computeIfAbsent(SavedData.Factory, String)}；Factory 的读取器是
 *       {@code BiFunction<CompoundTag, HolderLookup.Provider, T>}，所以
 *       {@link GlobalDifficultyData#load} 也换成了两参（存档文件名 {@value #DATA_NAME} 不变）。</li>
 * </ol>
 */
public final class ForgeInfectionServices implements InfectionRuntime.Services {
    private static final String DATA_NAME = "infcore_global_difficulty";

    @Override public ResourceLocation entityId(EntityType<?> type) { return BuiltInRegistries.ENTITY_TYPE.getKey(type); }
    @Override public EntityType<?> entity(ResourceLocation id) { return BuiltInRegistries.ENTITY_TYPE.get(id); }
    @Override public ResourceLocation blockId(Block block) { return BuiltInRegistries.BLOCK.getKey(block); }
    @Override public Block block(ResourceLocation id) { return BuiltInRegistries.BLOCK.get(id); }
    @Override public boolean beforeSpread(BlockSpreadEvent.Pre event) { return NeoForge.EVENT_BUS.post(event).isCanceled(); }
    @Override public void afterSpread(BlockSpreadEvent.Post event) { NeoForge.EVENT_BUS.post(event); }
    @Override public void afterEvolution(EntityEvolveEvent event) { NeoForge.EVENT_BUS.post(event); }

    private static GlobalDifficultyData data(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(GlobalDifficultyData::new, GlobalDifficultyData::load, null),
                DATA_NAME);
    }

    @Override public ResourceLocation difficulty(ServerLevel level) { return data(level).getCurrentDifficulty(); }

    @Override public boolean changeDifficulty(ServerLevel level, ResourceLocation difficulty) {
        return data(level).setDifficulty(level.getServer().overworld(), difficulty);
    }
}
