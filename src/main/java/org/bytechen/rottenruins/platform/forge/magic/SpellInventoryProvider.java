package org.bytechen.rottenruins.platform.forge.magic;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.bytechen.rottenruins.gameplay.magic.inventory.PlayerSpellInventories;
import org.bytechen.rottenruins.gameplay.magic.inventory.SpellInventory;
import org.bytechen.rottenruins.platform.minecraft.magic.MagicStorage;

/**
 * 玩家法术槽数据的持有者 —— 1.20.1 的 {@code ICapabilitySerializable<CompoundTag>} 能力提供者。
 *
 * <p><b>新增改动（本 wave）</b>：删掉 {@code ICapabilitySerializable} / {@code LazyOptional} /
 * {@code getCapability(Capability, Direction)}。老实现里「玩家克隆后
 * {@code if (!capability.isPresent()) capability = LazyOptional.of(() -> inventory)} 重建视图、
 * 但<b>保留同一份 inventory 供复制</b>」这段逻辑在 1.21.1 由附件 + {@code copyOnDeath()} 承担
 * （见 {@code Attachments} 的 TODO 块），因此这里只保留数据本体。</p>
 *
 * <p>NBT 内容仍由 {@code MagicStorage.writePool/readPool} 决定，<b>存档格式不变</b>；
 * 只把签名换成 1.21.1 的 {@code HolderLookup.Provider} 版。</p>
 */
public final class SpellInventoryProvider {

    private final SpellInventory inventory;

    public SpellInventoryProvider(Player owner) {
        this.inventory = PlayerSpellInventories.create(owner);
    }

    /** == 老 {@code getCapability(MAGIC_POOL_CAP)} 拿到的实例。 */
    public SpellInventory inventory() {
        return inventory;
    }

    /** 1.21.1 签名；存档内容与 1.20.1 一致。 */
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        return MagicStorage.writePool(inventory.snapshot(), provider);
    }

    /** 1.21.1 签名；存档内容与 1.20.1 一致。 */
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        inventory.applySnapshot(MagicStorage.readPool(tag, provider));
    }

    /** 老 {@code invalidate()} 的占位；保留给调用点编译。 */
    @Deprecated(forRemoval = true)
    public void invalidate() {
        // no-op
    }
}
