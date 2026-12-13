package org.bytechen.rottenruins.platform.forge.infection.capability;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import org.bytechen.rottenruins.api.infection.IKillCounter;
import org.bytechen.rottenruins.api.infection.event.KillCountAddEvent;
import org.bytechen.rottenruins.api.infection.event.KillCountChangeEvent;
import org.bytechen.rottenruins.platform.forge.infection.attachment.AttachmentHelper;
import org.bytechen.rottenruins.platform.forge.infection.attachment.Attachments;
import org.bytechen.rottenruins.platform.forge.infection.attachment.KillCountAttachment;

/**
 * 击杀计数 —— 1.20.1 的 Capability 实现类，1.21.1 里已<b>退化</b>为两件东西：
 *
 * <ol>
 *   <li><b>真实存储</b>：{@link KillCountAttachment} 附件（
 *       {@link Attachments#KILL_COUNT}，Codec 持久化 + StreamCodec 同步 + copyOnDeath）；</li>
 *   <li><b>本类</b>：无状态门面 + 事件编排。所有 <b>static</b> 方法直接读写附件，
 *       instance 方法只在「脱离实体的数据视图」场景用（老 API 兼容）。</li>
 * </ol>
 *
 * <h3>事件时序逐条保留（对齐 1.20.1）</h3>
 * <ul>
 *   <li>{@code addKillCount(amount)}：{@code amount <= 0} 直接返回（<b>注意 1.20.1 这个重载不看 enabled</b>）；</li>
 *   <li>{@code addKillCount(entity, amount)}：{@code amount <= 0 || !enabled} 返回；</li>
 *   <li>先 post {@code KillCountAddEvent}（可取消，取消则不加），取 {@code event.getAmount()} 作为实际增量；</li>
 *   <li>累加后 post {@code KillCountChangeEvent(null/entity, old, new)}；</li>
 *   <li>{@code setKillCount} 夹 {@code Math.max(0, count)} 并发 Change 事件。</li>
 * </ul>
 * <p>与 1.20.1 的唯一差别：老实现里 {@code markSyncDataDirty()} 的位置，1.21.1 由
 * {@code setData + syncData(...)} 承担（同一时刻、同一触发条件）。</p>
 */
@Deprecated(forRemoval = true)
public class KillCountCapability extends AbstractCapability<KillCountCapability> implements IKillCounter {

    private int killCount;
    private boolean enabled = true;

    public KillCountCapability() {
    }

    public KillCountCapability(boolean enabled) {
        this.enabled = enabled;
    }

    // ==================== IKillCounter（脱离实体的数据视图） ====================

    @Override
    public boolean killCounterEnabled() {
        return enabled;
    }

    @Override
    public int getKillCount() {
        return killCount;
    }

    @Override
    public void setKillCount(int count) {
        setKillCount(null, count);
    }

    @Override
    public void addKillCount(int amount) {
        addKillCount(null, amount, false);
    }

    /** 1.20.1 原签名：带实体引用的增加（带 enabled 门）。 */
    public void addKillCount(LivingEntity entity, int amount) {
        addKillCount(entity, amount, true);
    }

    /** 1.20.1 原签名：带实体引用的设置。 */
    public void setKillCount(LivingEntity entity, int count) {
        int old = this.killCount;
        this.killCount = Math.max(0, count);
        if (entity != null) {
            AttachmentHelper.setKillCount(entity, this.killCount);
        }
        NeoForge.EVENT_BUS.post(new KillCountChangeEvent(entity, old, this.killCount));
    }

    private void addKillCount(LivingEntity entity, int amount, boolean checkEnabled) {
        if (amount <= 0) return;
        if (checkEnabled && !enabled) return;

        KillCountAddEvent event = new KillCountAddEvent(entity, amount);
        NeoForge.EVENT_BUS.post(event);

        int old = this.killCount;
        this.killCount += event.getAmount();
        if (entity != null) {
            AttachmentHelper.setKillCount(entity, this.killCount);
        }
        NeoForge.EVENT_BUS.post(new KillCountChangeEvent(entity, old, this.killCount));
    }

    // ==================== 附件真身（推荐入口） ====================

    /** 读某实体的击杀计数附件（缺省 0）。 */
    public static int getKillCount(LivingEntity entity) {
        return AttachmentHelper.killCount(entity);
    }

    /** 写某实体的击杀计数附件（夹下界 + 同步 + Change 事件）。 */
    public static void setKillCountFor(LivingEntity entity, int count) {
        int old = AttachmentHelper.killCount(entity);
        int next = Math.max(0, count);
        entity.setData(Attachments.KILL_COUNT, entity.getData(Attachments.KILL_COUNT).withKillCount(next));
        entity.syncData(Attachments.KILL_COUNT);
        NeoForge.EVENT_BUS.post(new KillCountChangeEvent(entity, old, next));
    }

    /** 加击杀（enabled 门 + AddEvent 可取消 + Change 事件），attach 侧同步。 */
    public static void addKillCountFor(LivingEntity entity, int amount) {
        if (amount <= 0) return;
        if (!AttachmentHelper.killCountEnabled(entity)) return;

        KillCountAddEvent event = new KillCountAddEvent(entity, amount);
        NeoForge.EVENT_BUS.post(event);

        int old = AttachmentHelper.killCount(entity);
        int next = old + event.getAmount();
        entity.setData(Attachments.KILL_COUNT, entity.getData(Attachments.KILL_COUNT).withKillCount(next));
        entity.syncData(Attachments.KILL_COUNT);
        NeoForge.EVENT_BUS.post(new KillCountChangeEvent(entity, old, next));
    }

    // ==================== NBT（垫片；真序列化在 Codec 里） ====================

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("killCount", killCount);
        tag.putBoolean("enabled", enabled);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        killCount = tag.getInt("killCount");
        if (tag.contains("enabled")) {
            enabled = tag.getBoolean("enabled");
        }
    }
}
