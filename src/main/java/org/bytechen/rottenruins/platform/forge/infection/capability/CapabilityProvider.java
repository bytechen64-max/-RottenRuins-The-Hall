package org.bytechen.rottenruins.platform.forge.infection.capability;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;

/**
 * <b>DEPRECATED 兼容壳</b> —— 1.20.1 的 {@code CapabilityProvider implements ICapabilitySerializable<CompoundTag>}。
 *
 * <p>1.21.1 里 {@code ICapabilitySerializable}/{@code Capability}/{@code LazyOptional} 全部不存在，
 * 而且 <b>不再需要「挂载事件 + Provider」</b>：{@code Entity}/{@code Level}/{@code BlockEntity}
 * 都已 {@code extends AttachmentHolder}，注册 {@code AttachmentType} 后
 * {@code holder.getData(TYPE)} 首次调用自动创建默认值。</p>
 *
 * <p>因此本类退化为<b>纯持有者</b>：保留原构造签名 {@code (capToken, instance)} 与
 * {@link #initSync(Entity)}，让 {@code RegisterAttributes}/{@code InfCoreEventHelpers}/
 * {@code ForgeEventHelpers} 暂时编译；{@code getCapability(...)}、{@code serializeNBT()}/{@code deserializeNBT(CompoundTag)}
 * 的原签名已删除，改为 {@link #serializeNBT(HolderLookup.Provider)} /
 * {@link #deserializeNBT(HolderLookup.Provider, CompoundTag)}（对齐 1.21.1 的 {@code INBTSerializable}）。</p>
 *
 * <p>自建同步链路（{@code markSyncDataDirty → sync() → PacketSyncCapability}）整块删除：
 * 1.21.1 由 {@code AttachmentType.Builder.sync(StreamCodec)} + {@code holder.syncData(TYPE)} 承担。</p>
 *
 * @param <T> 能力/数据类型（签名兼容保留）
 * @param <C> 数据实现类型
 */
@Deprecated(forRemoval = true)
public class CapabilityProvider<T, C extends AbstractCapability<T>> {

    private final C instance;
    private Entity entity;

    /** 老签名保留；第一个参数（Capability token）在 1.21.1 无意义，接受任意对象。 */
    public CapabilityProvider(Object capToken, C instance) {
        this.instance = instance;
    }

    public C instance() {
        return instance;
    }

    /** 老 {@code initSync(Entity)}：1.21.1 里同步目标就是 holder 本身，这里只记一下便于调用方迁移。 */
    public void initSync(Entity entity) {
        this.entity = entity;
    }

    /** 可能为 null（老代码在 AttachCapabilitiesEvent 里 initSync）。 */
    public Entity syncTarget() {
        return entity;
    }

    /** 1.21.1 签名（HolderLookup.Provider）。 */
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        return instance.serializeNBT();
    }

    /** 1.21.1 签名（HolderLookup.Provider）。 */
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        instance.deserializeNBT(tag);
    }
}
