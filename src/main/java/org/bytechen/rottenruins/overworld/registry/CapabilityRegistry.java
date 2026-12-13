package org.bytechen.rottenruins.overworld.registry;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.bytechen.rottenruins.overworld.registry.capability.anomaly.AnomalyCapability;
import org.bytechen.rottenruins.overworld.registry.capability.threat.ThreatCapability;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffectHolder;
import org.bytechen.rottenruins.platform.forge.infection.attachment.AttachmentHelper;
import org.bytechen.rottenruins.platform.forge.infection.attachment.Attachments;

/**
 * 附件入口 + wire 用 id↔type 映射表 —— 1.20.1 {@code CapabilityRegistry} 的 1.21.1 形态。
 *
 * <h3>本波改动（NeoForge 21.1 硬约束）</h3>
 * <ul>
 *   <li>删 {@code net.neoforged.neoforge.common.capabilities.Capability / CapabilityManager /
 *       CapabilityToken} —— 21.1 里这三个类<b>不存在</b>，老字段 {@code *_CAP} 是
 *       {@code CapabilityToken} 的产物，无法保留。</li>
 *   <li>{@code *_CAP} 常量<b>保留同名</b>，类型换成
 *       {@code DeferredHolder<AttachmentType<?>, AttachmentType<T>>}（即
 *       {@code Supplier<AttachmentType<T>>}），所以
 *       {@code CapabilityAttacher.getCapability(entity, CapabilityRegistry.ANOMALY_CAP, null)}
 *       这类调用点<b>不用改</b>，语义自动变成 {@code entity.getData(...)}。</li>
 *   <li>静态块 {@code static { register(...) } } 删除：{@code DeferredHolder#get()} 在注册完成前
 *       未 bound，会 NPE。映射表改由
 *       {@code FMLCommonSetupEvent#enqueueWork(AttachmentHelper.Ids::bindAll)} 一次绑满 5 个
 *       （由 eventer 在 {@code HallMod} 侧接上，顺序：构造器 register → commonSetup enqueueWork）。</li>
 * </ul>
 *
 * <h3>为什么不再有 {@code MAGIC_POOL_CAP} / {@code MANA_CAP}</h3>
 * <p>法力 / 法术槽的附件化被 {@code ManaState.View.CODEC} 与
 * {@code SpellInventorySnapshot.CODEC} 卡住（属 gameplay 写作用域，见
 * {@code Attachments} 的 TODO 块）。唯一的使用点 {@code ForgeMagicServices} 已改为走
 * {@code MagicHandle.getPool/getMana}，本类不再导出这两个常量。
 * 等 Codec 就绪、{@code Attachments.MANA/SPELL_INVENTORY} 登记之后，在这里补两行常量即可。</p>
 */
public final class CapabilityRegistry {

    /** 自定义效果容器。老：{@code Capability<CustomEffectHolder>}。 */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<CustomEffectHolder>> CUSTOM_EFFECT_CAP =
            Attachments.CUSTOM_EFFECT;

    /** 异常进度。老：{@code Capability<AnomalyCapability>}。 */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<AnomalyCapability>> ANOMALY_CAP =
            Attachments.ANOMALY;

    /** 威胁点数。老：{@code Capability<ThreatCapability>}。 */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ThreatCapability>> THREAT_CAP =
            Attachments.THREAT;

    /** 击杀计数。老：{@code Capability<KillCountCapability>}（在 platform 侧也有同名入口）。 */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<
            org.bytechen.rottenruins.platform.forge.infection.attachment.KillCountAttachment>> KILL_COUNT_CAP =
            Attachments.KILL_COUNT;

    private CapabilityRegistry() {}

    /**
     * 类型 → wire id。1.20.1 的 {@code getId(Capability)} 的等价物。
     * <p>返回 {@code null} 表示该类型没在 {@code AttachmentHelper.Ids.bindAll()} 里登记。</p>
     */
    public static ResourceLocation toId(AttachmentType<?> type) {
        return AttachmentHelper.Ids.idOf(type);
    }

    /** wire id → 类型。1.20.1 {@code getById(ResourceLocation)} 的等价物；未登记返回 {@code null}。 */
    public static AttachmentType<?> byKey(ResourceLocation id) {
        return AttachmentHelper.Ids.byId(id);
    }

    /** 兼容老名字：{@code getId(Capability)} → {@link #toId}。 */
    public static ResourceLocation getId(AttachmentType<?> type) {
        return toId(type);
    }

    /** 兼容老名字：{@code getById(id)} → {@link #byKey}。 */
    public static AttachmentType<?> getById(ResourceLocation id) {
        return byKey(id);
    }

    /**
     * 兼容老名字（编译垫片）：1.21.1 里「注册附件」在
     * {@code Attachments.ATTACHMENT_TYPES}，这里只补登 wire 表。
     */
    @Deprecated(forRemoval = true)
    public static void register(ResourceLocation key, AttachmentType<?> type) {
        AttachmentHelper.Ids.bind(key, type);
    }
}
