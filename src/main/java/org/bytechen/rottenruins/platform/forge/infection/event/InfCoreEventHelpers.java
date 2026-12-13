package org.bytechen.rottenruins.platform.forge.infection.event;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.bytechen.rottenruins.api.infection.IKillCounter;
import org.bytechen.rottenruins.platform.forge.infection.attachment.AttachmentHelper;
import org.bytechen.rottenruins.platform.forge.infection.attachment.Attachments;
import org.bytechen.rottenruins.platform.forge.infection.capability.KillCountCapability;

/**
 * 事件处理逻辑 —— 1.21.1 版（AttachCapabilitiesEvent 已整体删除）。
 *
 * <h3>为什么不再有「附加能力」这一步</h3>
 * <p>1.20.1 靠 {@code AttachCapabilitiesEvent<Entity>} + {@code CapabilityProvider} 在运行期给实体挂能力；
 * 1.21.1 的附件是<b>静态注册</b>的：{@code Attachments.ATTACHMENT_TYPES} 在 mod 构造器里注册后，
 * {@code entity.getData(Attachments.KILL_COUNT)} 首次调用就自动创建默认值。
 * 因此 {@code handleAttachCapabilities} 整块删除，{@code InfCoreEventHandler#onAttachCapabilities}
 * 这个 {@code @SubscribeEvent} 也一并删除（{@link AttachCapabilitiesEvent} 类在新版本不存在）。</p>
 *
 * <h3>默认值的语义映射</h3>
 * <p>1.20.1 挂载时用 {@code new KillCountCapability(killCounter.killCounterEnabled())}
 * 把 {@code IKillCounter#killCounterEnabled()} 写进能力的 {@code enabled} 字段；
 * 1.21.1 里没有挂载点，改为：<b>第一次读/写时按实体自身的 {@code killCounterEnabled()} 对齐一次</b>
 * （见 {@link #ensureEnabled(Entity, LivingEntity)}）—— 这是唯一无法静态表达的部分，
 * 因为附件默认值构造器只拿到 holder、拿不到 {@code IKillCounter} 语义。</p>
 */
public final class InfCoreEventHelpers {

    private InfCoreEventHelpers() {}

    // ==================== 默认值对齐（原「能力附加」的替代） ====================

    /**
     * 保证实体身上的击杀计数附件的 {@code enabled} 与其 {@link IKillCounter} 声明一致。
     * <p>等价 1.20.1 挂载时的 {@code new KillCountCapability(killCounter.killCounterEnabled())}。</p>
     */
    public static void ensureEnabled(Entity entity, LivingEntity holder) {
        if (!(entity instanceof IKillCounter killCounter)) return;
        boolean declared = killCounter.killCounterEnabled();
        if (holder.getData(Attachments.KILL_COUNT).enabled() != declared) {
            holder.setData(Attachments.KILL_COUNT,
                    holder.getData(Attachments.KILL_COUNT).withEnabled(declared));
        }
    }

    // ==================== 实体死亡 ====================

    /**
     * 处理实体死亡事件。
     * <p>杀手为 {@link IKillCounter} 时调用 {@code onKilledEntity}；
     * 否则若杀手是 {@link LivingEntity}，按老逻辑给它自己的击杀计数 +1。</p>
     */
    public static void handleLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) return;

        Entity killer = event.getSource().getEntity();

        if (killer instanceof IKillCounter killCounter) {
            killCounter.onKilledEntity(entity);
        } else if (killer instanceof LivingEntity livingKiller) {
            // 老代码：livingKiller.getCapability(KILL_COUNT).ifPresent(kc -> kc.addKillCount(livingKiller, 1))
            // 1.21.1：附件恒存在，等价于「若 enabled 则 +1」，事件时序由 *For 方法内部保持
            KillCountCapability.addKillCountFor(livingKiller, 1);
        }
    }

    // ==================== 实体 Tick ====================

    /**
     * 处理实体 tick 事件。
     * <p>1.20.1 这里只做了「取到能力」的空壳（框架预留：击杀计数被动生成/治疗消耗），
     * 1.21.1 保留同名空壳；<b>不要</b>在这里无谓地 {@code getData}（有副作用：首次会创建并落盘）。</p>
     */
    public static void handleLivingTick(LivingEntity entity) {
        if (entity.level() instanceof ServerLevel) {
            // 框架预留：击杀计数被动生成/治疗消耗可在此实现（需要时用
            // AttachmentHelper.killCount(entity) / KillCountCapability.addKillCountFor(entity, n)）
        }
    }
}
