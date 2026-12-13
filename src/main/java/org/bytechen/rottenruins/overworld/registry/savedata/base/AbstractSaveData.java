package org.bytechen.rottenruins.overworld.registry.savedata.base;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

public abstract class AbstractSaveData extends SavedData implements ISaveData {
    @Override public CompoundTag save(CompoundTag nbt, net.minecraft.core.HolderLookup.Provider registries) { return serializeNBT(); }
    public void markDirty() { super.setDirty(); }
}
