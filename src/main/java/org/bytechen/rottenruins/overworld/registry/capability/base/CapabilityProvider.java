package org.bytechen.rottenruins.overworld.registry.capability.base;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

/**
 * <b>DEPRECATED 兼容壳（与 platform 那套同名类同一职责，已无任何真实逻辑）</b>。
 *
 * <p>1.20.1 的 Provider 干三件事：{@code ICapabilitySerializable} 桥接、{@code LazyOptional} 持有、
 * 手动 {@code sync()} 发包。1.21.1 三件全没了：</p>
 * <ul>
 *   <li>附件不需要 Provider（{@code Entity}/{@code Level}/{@code BlockEntity} 都是 {@code AttachmentHolder}）；</li>
 *   <li>没有 {@code LazyOptional}；</li>
 *   <li>同步走 {@code AttachmentType.Builder.sync(StreamCodec)} + {@code holder.syncData(TYPE)}。</li>
 * </ul>
 *
 * <p><b>收敛说明</b>：本文件与
 * {@code platform.forge.infection.capability.CapabilityProvider} 现在是「同一份空壳」的两个包名拷贝，
 * 都只保留数据持有 + 1.21.1 签名（{@code HolderLookup.Provider}）的 NBT 转发，<b>不含任何挂载/同步逻辑</b>，
 * 因此不会再出现「两套半成品实现」的语义分叉。真正生效的数据通路是
 * {@code platform.forge.infection.attachment.Attachments} 注册的附件。
 * 下一次清理 wave：把外部调用点全部改成 {@code getData(Attachments.X)} 后，两个 Provider 一起删。</p>
 */
@Deprecated(forRemoval = true)
public class CapabilityProvider<T extends IModCapability> {

    private final T impl;

    /** 老签名保留：第一个参数（1.20.1 的 {@code Capability}）在 1.21.1 无意义，接受任意对象。 */
    public CapabilityProvider(Object capability, T impl) {
        this.impl = impl;
    }

    /** 数据本体（老 {@code getCapability} 拿到的那个实例）。 */
    public T instance() {
        return impl;
    }

    /** 1.21.1 签名（{@code INBTSerializable<CompoundTag>} 已带 {@code HolderLookup.Provider}）。 */
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        return impl.serializeNBT();
    }

    /** 1.21.1 签名。 */
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag nbt) {
        impl.deserializeNBT(nbt);
    }
}
