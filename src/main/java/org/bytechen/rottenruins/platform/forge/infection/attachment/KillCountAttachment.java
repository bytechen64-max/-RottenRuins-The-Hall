package org.bytechen.rottenruins.platform.forge.infection.attachment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * 击杀计数附件 —— 替代 1.20.1 的
 * {@code platform.forge.infection.capability.KillCountCapability}
 * （可变对象 + {@code AbstractCapability.markSyncDataDirty()} + {@code LazyOptional}）。
 *
 * <p>1.21.1 的附件是<b>值</b>：改数据 = {@code new} 一份 + {@code IAttachmentHolder#setData}，
 * 没有脏标记、没有 {@code invalidate()}。同步由
 * {@code AttachmentType.Builder.sync(STREAM_CODEC)} 声明式完成。</p>
 *
 * <h3>与 1.20.1 字段的逐条对齐（一条都没丢）</h3>
 * <table border="1">
 *   <tr><th>1.20.1</th><th>此处</th></tr>
 *   <tr><td>{@code int killCount}（NBT key {@code "killCount"}）</td><td>{@code killCount}（Codec/StreamCodec 同序）</td></tr>
 *   <tr><td>{@code boolean enabled = true}（NBT key {@code "enabled"}，缺省 true）</td><td>{@code enabled}（Codec 用 {@code orElse(true)}）</td></tr>
 *   <tr><td>{@code writeSyncData} 只写 {@code killCount}</td><td>{@link #STREAM_CODEC} 只写 {@code killCount}（wire 与老 {@code PacketSyncCapability} 的 tag 等价）</td></tr>
 *   <tr><td>{@code deserializeNBT} 里 {@code tag.contains("enabled")} 才覆盖</td><td>Codec {@code orElse(true)} 语义相同</td></tr>
 *   <tr><td>{@code setKillCount} 用 {@code Math.max(0, count)} 夹下界</td><td>{@link #withKillCount} 同</td></tr>
 *   <tr><td>{@code addKillCount(amount <= 0) return}</td><td>{@link #plusKills} 同</td></tr>
 * </table>
 *
 * <p><b>事件仍在原处发</b>（{@code KillCountAddEvent}/{@code KillCountChangeEvent}）：
 * 见本包的 {@code KillCountAttachmentOps}。附件本身不发事件 —— 事件需要实体引用，
 * 而附件拿不到 holder，所以事件保留在调用侧（与原实现的 {@code addKillCount(LivingEntity, int)} 重载一致）。</p>
 */
public record KillCountAttachment(int killCount, boolean enabled) {

    public static final Codec<KillCountAttachment> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.INT.fieldOf("killCount").orElse(0).forGetter(KillCountAttachment::killCount),
            Codec.BOOL.fieldOf("enabled").orElse(true).forGetter(KillCountAttachment::enabled)
    ).apply(inst, KillCountAttachment::new));

    /**
     * wire 格式：只有 {@code killCount}（varint）。
     * <p>与 1.20.1 {@code KillCountCapability#writeSyncData}（只 putInt("killCount")）逐字段一致；
     * 老的 {@code PacketSyncCapability} 里包的是 {@code CompoundTag}，改编成裸 varint 后
     * 整包字节序列变了 —— 这是 1.21.1 附件同步的固有形态，已在 port-notes 单列。
     */
    public static final StreamCodec<RegistryFriendlyByteBuf, KillCountAttachment> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, KillCountAttachment::killCount,
                    (killCount) -> new KillCountAttachment(killCount, true));

    /** 默认值：等价 1.20.1 的 {@code new KillCountCapability()}（killCount=0, enabled=true）。 */
    public KillCountAttachment() {
        this(0, true);
    }

    public KillCountAttachment withKillCount(int count) {
        return new KillCountAttachment(Math.max(0, count), enabled);
    }

    public KillCountAttachment plusKills(int amount) {
        return amount <= 0 ? this : withKillCount(this.killCount + amount);
    }

    public KillCountAttachment withEnabled(boolean value) {
        return new KillCountAttachment(this.killCount, value);
    }
}
