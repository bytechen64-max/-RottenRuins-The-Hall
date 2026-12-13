package org.bytechen.rottenruins.overworld.difficulty;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * 世界级持久化数据：记录玩家是否已完成首次难度选择。
 * <p>
 * 存储在 overworld 的 SavedData 中，世界重启后依然有效。
 * 确保难度选择界面仅在全新世界首次进入时弹出一次。
 */
public class HallWorldData extends SavedData {

    private static final String DATA_NAME = "hall_difficulty_selected";
    private static final String KEY_SELECTED = "DifficultySelected";

    private boolean difficultySelected;

    private HallWorldData() {
        this.difficultySelected = false;
    }

    /**
     * 从 NBT 加载或创建新实例。
     * 由 {@link net.minecraft.world.level.storage.DimensionDataStorage#computeIfAbsent} 调用。
     */
    public static HallWorldData load(CompoundTag tag) {
        HallWorldData data = new HallWorldData();
        data.difficultySelected = tag.getBoolean(KEY_SELECTED);
        return data;
    }

    public static HallWorldData create() {
        return new HallWorldData();
    }

    public boolean isDifficultySelected() {
        return difficultySelected;
    }

    public void markDifficultySelected() {
        if (!this.difficultySelected) {
            this.difficultySelected = true;
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        tag.putBoolean(KEY_SELECTED, difficultySelected);
        return tag;
    }

    private static final Factory<HallWorldData> FACTORY =
            new Factory<>(HallWorldData::new, (tag, registries) -> load(tag));

    public static HallWorldData get(net.minecraft.server.level.ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }
}
