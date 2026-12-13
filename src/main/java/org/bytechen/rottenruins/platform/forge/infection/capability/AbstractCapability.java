package org.bytechen.rottenruins.platform.forge.infection.capability;

import net.minecraft.nbt.CompoundTag;

/**
 * <b>DEPRECATED 兼容壳</b> —— 1.20.1 的能力基类在 1.21.1 已整体失效，职责被数据附件吃掉。
 *
 * <table border="1">
 *   <tr><th>1.20.1 职责</th><th>1.21.1 由谁承担</th></tr>
 *   <tr><td>{@code syncData} + {@code writeSyncData/readSyncData}</td>
 *       <td>{@code AttachmentType.Builder.sync(StreamCodec)}</td></tr>
 *   <tr><td>{@code syncDirty / markSyncDataDirty / clearSyncDirty}</td>
 *       <td>无脏标记：改值 = {@code setData} + {@code syncData(type)}</td></tr>
 *   <tr><td>{@code LazyOptional<T> holder / getHolder / invalidate}</td>
 *       <td>无 LazyOptional（附件随 holder 生命周期）</td></tr>
 *   <tr><td>{@code syncCallback}</td><td>无（{@code syncData} 自带）</td></tr>
 * </table>
 *
 * <p>本 wave 把语义搬到 {@code platform.forge.infection.attachment/**}，
 * <b>保留类名当编译垫片</b>，让 {@code AnomalyCapability}/{@code ThreatCapability}/{@code CustomEffectHolder}
 * （属 {@code overworld/**}，非本 agent 写作用域）暂时仍能编译。
 * 下一次 wave 必须把这些子类改成 {@code record + Codec} 或普通数据类，然后删掉本文件。</p>
 *
 * <p>已删除成员（外部引用会失败，见 port-notes 清单）：{@code getHolder()}、{@code invalidate()}、
 * {@code setHolder(LazyOptional)}、{@code setSyncCallback(Runnable)}、{@code syncData} 字段。</p>
 *
 * @param <T> 数据实现类型（仅为签名兼容保留）
 */
@Deprecated(forRemoval = true)
public abstract class AbstractCapability<T> implements IModCapability {

    /** 1.20.1：把同步数据写进 tag。1.21.1：由 StreamCodec 描述，此处无副作用。 */
    public void writeSyncData(CompoundTag tag) {
        // no-op（附件同步走 AttachmentType.Builder#sync）
    }

    /** 1.20.1：从 tag 读回。1.21.1：无对应物。 */
    public void readSyncData(CompoundTag tag) {
        // no-op
    }

    /** 1.20.1：标脏 + 触发发包。1.21.1 等价动作是 {@code holder.syncData(TYPE)}。 */
    public void markSyncDataDirty() {
        // no-op：改成 IAttachmentHolder#setData + #syncData(Attachments.X)
    }

    /** 1.20.1 发包后会被清；1.21.1 无脏标记，恒 false。 */
    public boolean isSyncDirty() {
        return false;
    }

    /** no-op。 */
    public void clearSyncDirty() {
        // no-op
    }
}
