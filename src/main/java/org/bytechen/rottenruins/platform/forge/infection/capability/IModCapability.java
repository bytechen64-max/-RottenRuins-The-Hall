package org.bytechen.rottenruins.platform.forge.infection.capability;

import net.minecraft.nbt.CompoundTag;

/**
 * <b>DEPRECATED 兼容壳</b> —— 1.20.1 的 {@code IModCapability extends INBTSerializable<CompoundTag>}。
 *
 * <p>1.21.1 的 {@code net.neoforged.neoforge.common.util.INBTSerializable} 已改成
 * {@code serializeNBT(HolderLookup.Provider)} / {@code deserializeNBT(HolderLookup.Provider, Tag)}，
 * 老的无参写法不成立。为让外部子类（{@code AnomalyCapability}/{@code ThreatCapability}/
 * {@code CustomEffectHolder}/{@code IModWorldData}）暂时仍能编译，这里退化为
 * <b>不继承 INBTSerializable 的标记接口</b>，两个无参方法降级为 default 空实现。</p>
 *
 * <p>下一次 wave：数据全部走 {@code AttachmentType.Builder.serialize(Codec)}，
 * 本接口连同 {@code AbstractCapability}/{@code CapabilityProvider} 一并删除。</p>
 */
@Deprecated(forRemoval = true)
public interface IModCapability {

    /** 1.20.1 的无参 NBT 写出；1.21.1 用 Codec 取代。 */
    default CompoundTag serializeNBT() {
        return new CompoundTag();
    }

    /** 1.20.1 的无参 NBT 读入；1.21.1 用 Codec 取代。 */
    default void deserializeNBT(CompoundTag tag) {
        // no-op
    }
}
