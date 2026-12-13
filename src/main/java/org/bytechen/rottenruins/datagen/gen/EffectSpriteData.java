package org.bytechen.rottenruins.datagen.gen;

import org.bytechen.rottenruins.HallMod;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.common.data.SpriteSourceProvider;

import java.util.concurrent.CompletableFuture;

/**
 * 效果层 sprite source。
 * <p>1.21.1 的 {@code SpriteSourceProvider} 构造器是
 * {@code (PackOutput, CompletableFuture<HolderLookup.Provider>, String modId, ExistingFileHelper)}，
 * 比 1.20.1 多一个 lookup provider（用来解析 sprite 源里的注册表引用）。
 */
public class EffectSpriteData extends SpriteSourceProvider {
    public EffectSpriteData(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider,
                            ExistingFileHelper fileHelper) {
        super(output, lookupProvider, HallMod.MODID, fileHelper);
    }

    @Override
    protected void gather() {
        // no sprite sources registered yet
    }
}
