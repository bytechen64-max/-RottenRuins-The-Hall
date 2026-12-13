package org.bytechen.rottenruins.platform.forge.magic;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.bytechen.rottenruins.gameplay.magic.state.ManaAccount;
import org.bytechen.rottenruins.platform.minecraft.magic.MagicStorage;

/**
 * 玩家法力数据的持有者 —— 1.20.1 的 {@code ICapabilitySerializable<CompoundTag>} 能力提供者，
 * 1.21.1 里 Forge Capability 已整体删除。
 *
 * <p><b>新增改动（本 wave）</b>：删掉 {@code ICapabilitySerializable} / {@code LazyOptional} /
 * {@code getCapability(Capability, Direction)} / {@code invalidate()} —— 这些类型在 NeoForge 21.1 不存在。
 * 数据本身与序列化之后的行为不变：
 * <ul>
 *   <li>{@link #account()} 取代老 {@code player.getCapability(MANA_CAP).orElse(...)}；
 *       1.21.1 的最终形态是 {@code player.getData(Attachments.MANA)}（见
 *       {@code platform.forge.infection.attachment.Attachments} 的 TODO 块）。</li>
 *   <li>{@code serializeNBT()} → {@link #serializeNBT(HolderLookup.Provider)}（1.21.1 的
 *       {@code INBTSerializable} 签名要求 Provider）；wire/NBT 内容仍由
 *       {@code MagicStorage.writeMana/readMana} 决定，<b>格式不变</b>。</li>
 *   <li>{@code invalidate()} 删除：附件随 holder 生命周期，没有 LazyOptional 可失效。</li>
 * </ul>
 */
public final class ManaProvider {

    private final ManaAccount account;

    public ManaProvider(Player owner) {
        this.account = new ManaAccount(owner);
    }

    /** == 老 {@code getCapability(MANA_CAP)} 拿到的实例。 */
    public ManaAccount account() {
        return account;
    }

    /** 1.21.1 签名（{@code INBTSerializable<CompoundTag>}）：NBT 格式与 1.20.1 逐字节相同。 */
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        return MagicStorage.writeMana(account.storedState());
    }

    /** 1.21.1 签名；{@code MagicStorage.readMana} 的上限仍取当前 {@code getMaxMana()}（与原实现一致）。 */
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        account.loadState(MagicStorage.readMana(tag, account.getMaxMana()));
    }

    /** 老 {@code invalidate()} 的占位（无 LazyOptional 可失效）；保留给调用点编译。 */
    @Deprecated(forRemoval = true)
    public void invalidate() {
        // no-op
    }
}
