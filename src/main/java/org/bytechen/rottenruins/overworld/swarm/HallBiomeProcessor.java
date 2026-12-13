package org.bytechen.rottenruins.overworld.swarm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.gameplay.infection.biome.BiomeSpreadHelper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;

/**
 * Hall 群系扩散处理器：异步队列 + 每 tick 固定数量任务以保护 TPS，群系写入委托
 * infcore 的 {@link BiomeSpreadHelper}，方块快照经异步 IO 落盘供净化（回退）使用。
 * 状态按维度隔离（{@link DimensionState}）：不同维度存在相同方块坐标，共用
 * PENDING_POS / CHUNK_CACHE 会让回退把 A 维度的原始方块还原到 B 维度。
 */
@SuppressWarnings("removal")
public final class HallBiomeProcessor {

    private static final Map<ResourceKey<Level>, DimensionState> STATES = new ConcurrentHashMap<>();

    /** 快照 IO 线程池（全局共享，单线程串行写入） */
    private static ExecutorService IO_EXECUTOR;

    private static final int QUEUE_HARD_LIMIT = 10000;
    private static final int MAX_PER_TICK = 40;

    private static final int MAX_CACHED_CHUNKS = 2000;

    private HallBiomeProcessor() {}

    private static final class DimensionState {

        final ResourceKey<Level> dimension;

        final HallDiskStorage storage;

        final Set<BlockPos> pendingPos = ConcurrentHashMap.newKeySet();

        final Queue<SpreadTask> taskQueue = new ConcurrentLinkedQueue<>();

        final Map<ChunkPos, Map<BlockPos, String>> chunkCache;

        DimensionState(ServerLevel level) {
            this.dimension = level.dimension();
            this.storage = new HallDiskStorage(resolveDimensionDir(level));
            this.chunkCache = Collections.synchronizedMap(
                    new LinkedHashMap<>(256, 0.75f, true) {
                        @Override
                        protected boolean removeEldestEntry(Map.Entry<ChunkPos, Map<BlockPos, String>> eldest) {
                            return size() > MAX_CACHED_CHUNKS;
                        }
                    }
            );
        }
    }

    /**
     * 解析维度数据目录 {@code <world>/hall_data/<namespace>_<path>}。旧版用裸 {@code getPath()}，
     * 命名空间不同的模组会撞名，故在旧目录存在且新目录未建时迁移一次，避免老存档丢快照。
     */
    private static Path resolveDimensionDir(ServerLevel level) {
        Path root = level.getServer().getWorldPath(LevelResource.ROOT).resolve("hall_data");
        ResourceLocation dimId = level.dimension().location();
        String flatName = dimId.getNamespace() + "_" + dimId.getPath();

        Path current = root.resolve(flatName);
        Path legacy = root.resolve(dimId.getPath());

        if (Files.isDirectory(legacy) && !Files.exists(current)) {
            try {
                Files.move(legacy, current);
                HallMod.LOGGER.info("[HallBiome] 已迁移旧快照目录 {} -> {}",
                        legacy.getFileName(), current.getFileName());
            } catch (IOException e) {
                HallMod.LOGGER.warn("[HallBiome] 旧快照目录迁移失败，回退到使用旧目录: {}", legacy, e);
                return legacy;
            }
        }
        return current;
    }

    private static DimensionState state(ServerLevel level) {
        return STATES.computeIfAbsent(level.dimension(), k -> new DimensionState(level));
    }

    private static synchronized ExecutorService getExecutor() {
        if (IO_EXECUTOR == null || IO_EXECUTOR.isShutdown() || IO_EXECUTOR.isTerminated()) {
            IO_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "Hall-IO");
                t.setDaemon(true);
                return t;
            });
        }
        return IO_EXECUTOR;
    }

    /** 幂等：同一维度重复调用不会重建存储。 */
    public static void initStorage(ServerLevel level) {
        state(level);
        getExecutor();
    }

    /** 该维度当前的队列负载（0.0 ~ 1.0+），用于节流判定 */
    public static double getLoadFactor(ServerLevel level) {
        DimensionState st = STATES.get(level.dimension());
        if (st == null) return 0.0D;
        return (double) st.taskQueue.size() / QUEUE_HARD_LIMIT;
    }

    /** 该维度当前的队列负载（取所有维度中的最大值） */
    public static double getLoadFactor() {
        int max = 0;
        for (DimensionState st : STATES.values()) {
            max = Math.max(max, st.taskQueue.size());
        }
        return (double) max / QUEUE_HARD_LIMIT;
    }

    public static void enqueueForward(ServerLevel level, BlockPos pos, Holder<Biome> targetBiome,
                                      BlockState originalState) {
        DimensionState st = state(level);
        getExecutor();
        saveSnapshotAsync(st, pos, originalState);
        HallInfectionTracker.markChunkDirty(level.dimension(), pos);

        if (level.getBiome(pos).equals(targetBiome)) return;

        BlockPos immutablePos = pos.immutable();
        if (st.pendingPos.add(immutablePos)) {
            if (st.taskQueue.size() < QUEUE_HARD_LIMIT) {
                st.taskQueue.add(new SpreadTask(immutablePos, targetBiome, level.dimension()));
            } else {
                st.pendingPos.remove(immutablePos);
            }
        }
    }

    public static BlockState enqueueReverse(ServerLevel level, BlockPos pos, BlockState fallbackState) {
        DimensionState st = state(level);
        BlockState original = getOriginalState(level, pos);

        BlockPos immutablePos = pos.immutable();
        if (st.pendingPos.add(immutablePos)) {
            Holder<Biome> defaultBiome = level.registryAccess()
                    .lookupOrThrow(Registries.BIOME)
                    .getOrThrow(Biomes.PLAINS);
            st.taskQueue.add(new SpreadTask(immutablePos, defaultBiome, level.dimension()));
        }

        return original != null ? original : fallbackState;
    }

    /**
     * 每 tick 从该维度自己的队列取出并处理最多 {@value MAX_PER_TICK} 个任务，
     * 群系写入委托 infcore 的 {@link BiomeSpreadHelper#setColumnQuartBiome}。
     */
    public static void processBatch(ServerLevel currentLevel) {
        DimensionState st = state(currentLevel);
        if (st.taskQueue.isEmpty()) return;

        int attempted = 0;
        Set<ChunkPos> dirtyChunks = new HashSet<>();

        while (!st.taskQueue.isEmpty() && attempted < MAX_PER_TICK) {
            SpreadTask task = st.taskQueue.poll();
            if (task == null) continue;
            attempted++;

            st.pendingPos.remove(task.pos());

            if (task.dimension().equals(currentLevel.dimension())) {
                if (BiomeSpreadHelper.setColumnQuartBiome(currentLevel, task.pos(), task.targetBiome())) {
                    dirtyChunks.add(new ChunkPos(task.pos()));
                }
            }
        }

        for (ChunkPos cp : dirtyChunks) {
            BiomeSpreadHelper.syncChunk(currentLevel, cp);
        }
    }

    private static void saveSnapshotAsync(DimensionState st, BlockPos pos, BlockState state) {
        ExecutorService executor = getExecutor();
        if (executor.isShutdown()) return;

        ChunkPos cp = new ChunkPos(pos);
        String blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        BlockPos immutablePos = pos.immutable();

        Map<BlockPos, String> snapshot;
        synchronized (st.chunkCache) {
            Map<BlockPos, String> data = st.chunkCache.computeIfAbsent(cp,
                    k -> new HashMap<>(st.storage.readChunk(cp)));
            if (data.containsKey(immutablePos)) return;
            data.put(immutablePos, blockId);
            snapshot = new HashMap<>(data);
        }
        try {
            executor.submit(() -> {
                synchronized (st.storage) {
                    st.storage.writeChunk(cp, snapshot);
                }
            });
        } catch (RejectedExecutionException e) {
            HallMod.LOGGER.warn("[HallBiome] 快照任务提交被拒绝，可能正在关服");
        }
    }

    public static BlockState getOriginalState(ServerLevel level, BlockPos pos) {
        DimensionState st = state(level);
        ChunkPos cp = new ChunkPos(pos);
        synchronized (st.chunkCache) {
            Map<BlockPos, String> data = st.chunkCache.computeIfAbsent(cp,
                    k -> new HashMap<>(st.storage.readChunk(cp)));
            String id = data.get(pos);
            if (id == null) return null;
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
            return block != null ? block.defaultBlockState() : Blocks.STONE.defaultBlockState();
        }
    }

    /** 清空指定维度的运行状态（不影响其它维度与磁盘数据） */
    public static void resetDimension(ServerLevel level) {
        DimensionState st = STATES.remove(level.dimension());
        if (st != null) {
            st.chunkCache.clear();
            st.pendingPos.clear();
            st.taskQueue.clear();
        }
    }

    public static void resetProcessor() {
        STATES.clear();
    }

    /** 强制刷盘并关闭 IO 线程池（关服时调用） */
    public static void forceFlushAll() {
        if (IO_EXECUTOR == null || IO_EXECUTOR.isShutdown()) {
            resetProcessor();
            return;
        }

        HallMod.LOGGER.warn("[HallBiome] 正在强制保存 IO 任务并关闭线程池...");
        IO_EXECUTOR.shutdown();
        try {
            if (!IO_EXECUTOR.awaitTermination(30, TimeUnit.SECONDS)) {
                IO_EXECUTOR.shutdownNow();
            }
        } catch (InterruptedException e) {
            IO_EXECUTOR.shutdownNow();
            Thread.currentThread().interrupt();
        } finally {
            resetProcessor();
        }
    }

    public record SpreadTask(BlockPos pos, Holder<Biome> targetBiome, ResourceKey<Level> dimension) {}
}
