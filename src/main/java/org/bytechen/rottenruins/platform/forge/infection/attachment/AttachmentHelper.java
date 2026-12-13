package org.bytechen.rottenruins.platform.forge.infection.attachment;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import org.bytechen.rottenruins.core.infection.InfectionIds;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * 附件访问工具 —— 替代 1.20.1 的 {@code CapabilityAttacher}（{@code getCapability/hasCapability}）
 * 与 {@code AbstractCapability} 的 {@code orElse(default)} 习惯。
 *
 * <p>语义对照（源码核验 21.1.212 {@code IAttachmentHolder}）：</p>
 * <ul>
 *   <li>{@code getCapability(cap).orElse(d)} → {@link #get}：{@code getData} 永不返回 null，缺省即默认值；</li>
 *   <li>{@code getCapability(cap).isPresent()} → {@link #has}：{@code hasData} 是纯查询，
 *       <b>不要</b>用 {@code getData(...) != null}（永远不 null，且会写入默认值）；</li>
 *   <li>{@code markSyncDataDirty()} → {@link #update}：替换值 + 推一次同步，没有脏标记。</li>
 * </ul>
 */
public final class AttachmentHelper {

    private AttachmentHelper() {
    }

    /** == 老 {@code entity.getCapability(cap).orElse(defaultValue)} */
    public static <T> T get(IAttachmentHolder holder, Supplier<AttachmentType<T>> type) {
        return holder.getData(type);
    }

    /** == 老 {@code entity.getCapability(cap).isPresent()} */
    public static <T> boolean has(IAttachmentHolder holder, Supplier<AttachmentType<T>> type) {
        return holder.hasData(type);
    }

    /** 不可变附件的「改一处」：替换 + 同步，返回值是新值。 */
    public static <T> T update(IAttachmentHolder holder, AttachmentType<T> type, UnaryOperator<T> op) {
        T next = op.apply(holder.getData(() -> type));
        holder.setData(() -> type, next);
        holder.syncData(type);
        return next;
    }

    // ────────────────────────── 击杀计数便捷入口 ──────────────────────────

    /** 读击杀计数（缺省 0）。 */
    public static int killCount(LivingEntity entity) {
        return entity.getData(Attachments.KILL_COUNT).killCount();
    }

    /** 是否启用击杀计数（缺省 true）。 */
    public static boolean killCountEnabled(LivingEntity entity) {
        return entity.getData(Attachments.KILL_COUNT).enabled();
    }

    /**
     * 写击杀计数：夹下界 + 替换 + 同步。
     * <p>注意：<b>不</b>在这里发 {@code KillCountChangeEvent} —— 事件需要「旧实体/新实体」语义，
     * 由调用侧（{@code InfCoreEventHelpers} 等）按原顺序发，保持 1.20.1 的事件时序。
     */
    public static void setKillCount(LivingEntity entity, int count) {
        entity.setData(Attachments.KILL_COUNT, entity.getData(Attachments.KILL_COUNT).withKillCount(count));
        entity.syncData(Attachments.KILL_COUNT);
    }

    /**
     * 登录 / 重生 / 换维度 / {@code PlayerEvent.Clone} 之后的强制重推。
     * <p>1.20.1 是 {@code MagicSync.pushAll(player)} 里发自定义包；1.21.1 附件侧只需
     * {@code player.syncData(TYPE)}（跨维度/重生后客户端是新 holder，不会自动重推）。
     */
    public static void forceResync(LivingEntity entity) {
        entity.syncData(Attachments.KILL_COUNT);
    }

    // ────────────────────────── wire 用 id ↔ type 映射 ──────────────────────────

    /**
     * 替代 1.20.1 {@code CapabilityRegistry} 的第 2 件事（{@code ResourceLocation ↔ Capability} 双向表）。
     *
     * <p>只有当协议里需要「按 id 传附件数据」时才用得上
     * （{@code PacketSyncCapability} / {@code CapabilityRegistry.toId(type)} / {@code byKey(id)}）。</p>
     *
     * <p><b>调用时机（硬约束）</b>：必须在附件注册完成之后调 {@link #bindAll()}
     * （{@code FMLCommonSetupEvent#enqueueWork}）。静态块或 mod 构造器里读
     * {@code DeferredHolder#get()} 会 NPE —— 那时注册表还没 bound。</p>
     */
    public static final class Ids {

        private static final Map<ResourceLocation, AttachmentType<?>> BY_ID = new HashMap<>();
        private static final Map<AttachmentType<?>, ResourceLocation> BY_TYPE = new HashMap<>();

        /**
         * 在 common setup（{@code enqueueWork}）里调一次。
         * <p><b>必须与 {@link Attachments} 里注册的 AttachmentType 一一对应</b>（当前 5 个）。
         * 漏绑的后果是 {@code byId(...)} 返回 null → 运行期 NPE，编译期完全看不出来。</p>
         */
        public static void bindAll() {
            bind(rl("kill_count"), Attachments.KILL_COUNT.get());
            bind(rl("persistent_nbt"), Attachments.PERSISTENT_NBT.get());
            bind(rl("anomaly"), Attachments.ANOMALY.get());
            bind(rl("threat"), Attachments.THREAT.get());
            bind(rl("custom_effect"), Attachments.CUSTOM_EFFECT.get());
            // 法力 / 法术槽（2026-12 补：重登、跨维度后不再丢失）
            bind(rl("mana"), Attachments.MANA.get());
            bind(rl("spell_inventory"), Attachments.SPELL_INVENTORY.get());
        }

        /** {@code rotten_ruins:<path>}，与 {@link Attachments} 注册时的 id 保持一致。 */
        private static ResourceLocation rl(String path) {
            return ResourceLocation.fromNamespaceAndPath(InfectionIds.NAMESPACE, path);
        }

        public static void bind(ResourceLocation id, AttachmentType<?> type) {
            BY_ID.put(id, type);
            BY_TYPE.put(type, id);
        }

        public static AttachmentType<?> byId(ResourceLocation id) {
            return BY_ID.get(id);
        }

        public static ResourceLocation idOf(AttachmentType<?> type) {
            return BY_TYPE.get(type);
        }

        private Ids() {
        }
    }
}
