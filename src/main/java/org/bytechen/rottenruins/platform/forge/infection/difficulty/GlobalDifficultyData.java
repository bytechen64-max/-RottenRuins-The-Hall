package org.bytechen.rottenruins.platform.forge.infection.difficulty;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import org.bytechen.rottenruins.api.infection.difficulty.DifficultyType;
import org.bytechen.rottenruins.api.infection.event.DifficultyChangeEvent;
import org.bytechen.rottenruins.platform.forge.infection.network.NetworkHelper;
import org.bytechen.rottenruins.platform.forge.infection.network.PacketSyncDifficulty;
import org.bytechen.rottenruins.utils.logging.InfectionLog;
import org.jetbrains.annotations.ApiStatus;

/**
 * SavedData holding the single global difficulty for the server（1.21.1 版）.
 * <p>
 * Persisted to disk on the overworld dimension. Synced to all clients on change.
 * Only one instance exists per server (stored on the overworld).
 *
 * <h3>本文件的迁移点</h3>
 * <ol>
 *   <li>{@code MinecraftForge.EVENT_BUS} → {@code NeoForge.EVENT_BUS}（两处：Pre 可取消判定、Post 通知）。</li>
 *   <li>{@code SavedData#save(CompoundTag)} → {@code save(CompoundTag, HolderLookup.Provider)}
 *       （21.1 签名变化；存档 key {@code "difficulty"} 不变）。</li>
 *   <li>{@code load(CompoundTag)} → {@code load(CompoundTag, HolderLookup.Provider)}：
 *       它作为 {@code SavedData.Factory} 的读取器，签名必须是
 *       {@code BiFunction<CompoundTag, HolderLookup.Provider, T>}。调用点在
 *       {@code ForgeInfectionServices#data}（{@code computeIfAbsent(new SavedData.Factory<>(...), DATA_NAME)}），
 *       <b>存档文件名 {@code "infcore_global_difficulty"} 不变</b>。</li>
 *   <li>同步包：{@code PacketSyncDifficulty} 仍是本包里的 payload（{@code playToClient} 已注册），
 *       {@code NetworkHelper.sendToAllClients(payload)} 签名不变。</li>
 * </ol>
 *
 * <p><b>Internal class.</b> Downstream mods should use {@code DifficultyHelper#getDifficulty(ServerLevel)} /
 * {@code setDifficulty(ServerLevel, ResourceLocation)} instead of touching this class directly.</p>
 */
public class GlobalDifficultyData extends SavedData {

    private static final String KEY_DIFFICULTY = "difficulty";
    private ResourceLocation currentDifficulty;

    public GlobalDifficultyData() {
        this.currentDifficulty = DifficultyType.NORMAL.getId();
    }

    // ==================== Getters / Setters ====================

    /** Get the current global difficulty ResourceLocation. */
    public ResourceLocation getCurrentDifficulty() {
        return currentDifficulty;
    }

    /**
     * Attempt to change the global difficulty.
     * <p>
     * Fires {@link DifficultyChangeEvent.Pre} (cancelable), then applies the change,
     * persists to disk, syncs to all clients, then fires {@link DifficultyChangeEvent.Post}.
     *
     * @param overworld     the server overworld (for event context)
     * @param newDifficulty the new difficulty identifier
     * @return true if the change was applied, false if canceled or already active
     */
    public boolean setDifficulty(ServerLevel overworld, ResourceLocation newDifficulty) {
        if (newDifficulty == null || newDifficulty.equals(currentDifficulty)) {
            return false;
        }

        // Pre event (cancelable)
        DifficultyChangeEvent.Pre preEvent =
                new DifficultyChangeEvent.Pre(overworld, currentDifficulty, newDifficulty);
        if (NeoForge.EVENT_BUS.post(preEvent).isCanceled()) {
            InfectionLog.LOGGER.debug("Difficulty change from {} to {} was canceled by event listener.",
                    currentDifficulty, newDifficulty);
            return false;
        }

        ResourceLocation old = this.currentDifficulty;
        this.currentDifficulty = newDifficulty;
        setDirty();  // SavedData persistence

        // Sync to all clients
        NetworkHelper.sendToAllClients(new PacketSyncDifficulty(newDifficulty));

        InfectionLog.LOGGER.info("Global difficulty changed: {} -> {}", old, newDifficulty);

        // Post event (notification)
        NeoForge.EVENT_BUS.post(new DifficultyChangeEvent.Post(overworld, old, newDifficulty));
        return true;
    }

    // ==================== SavedData persistence ====================

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putString(KEY_DIFFICULTY, currentDifficulty.toString());
        return tag;
    }

    /** Load from disk factory. Called by {@code DimensionDataStorage#computeIfAbsent(SavedData.Factory, String)}. */
    @ApiStatus.Internal
    public static GlobalDifficultyData load(CompoundTag tag, HolderLookup.Provider provider) {
        GlobalDifficultyData data = new GlobalDifficultyData();
        String raw = tag.getString(KEY_DIFFICULTY);
        if (!raw.isEmpty()) {
            ResourceLocation parsed = ResourceLocation.tryParse(raw);
            if (parsed != null) {
                data.currentDifficulty = parsed;
            }
        }
        return data;
    }
}
