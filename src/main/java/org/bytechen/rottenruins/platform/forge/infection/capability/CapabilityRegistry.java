package org.bytechen.rottenruins.platform.forge.infection.capability;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.bytechen.rottenruins.core.infection.InfectionIds;
import org.bytechen.rottenruins.platform.forge.infection.attachment.AttachmentHelper;
import org.bytechen.rottenruins.platform.forge.infection.attachment.Attachments;
import org.bytechen.rottenruins.platform.forge.infection.attachment.KillCountAttachment;

/**
 * 击杀计数附件的访问入口 —— 替代 1.20.1 的 {@code CapabilityRegistry}
 * （{@code CapabilityManager.get(new CapabilityToken<>(){})} + {@code ResourceLocation ↔ Capability} 双表）。
 *
 * <h3>语义搬迁</h3>
 * <ol>
 *   <li>{@code KILL_COUNT} 的类型由 {@code Capability<KillCountCapability>} 变为
 *       {@code DeferredHolder<AttachmentType<?>, AttachmentType<KillCountAttachment>>}。
 *       NeoForge 21.1 不存在 {@code Capability} 类 —— <b>无法 1:1 对齐</b>：
 *       所有 {@code getCapability(CapabilityRegistry.KILL_COUNT)} 调用点须改成
 *       {@code getData(CapabilityRegistry.KILL_COUNT)}（外部清单见 port-notes）。</li>
 *   <li>{@code register(ResourceLocation, Capability)} 双表 → {@link AttachmentHelper.Ids}。</li>
 *   <li>静态块 {@code static { register(...) }} → 删除。{@code DeferredHolder#get()} 注册完成前 NPE，
 *       映射表改由 {@code FMLCommonSetupEvent#enqueueWork} 调 {@link AttachmentHelper.Ids#bindAll()}。</li>
 * </ol>
 */
public final class CapabilityRegistry {

    /** 击杀计数附件。老代码的 {@code CapabilityRegistry.KILL_COUNT}（Capability 句柄）。 */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<KillCountAttachment>> KILL_COUNT =
            Attachments.KILL_COUNT;

    /**
     * 老签名保留（编译垫片）：1.21.1 没有「注册 Capability」这回事，
     * 真正的注册在 {@link Attachments#ATTACHMENT_TYPES}。这里只登记 wire 用 id↔type 映射。
     */
    @Deprecated(forRemoval = true)
    public static void register(ResourceLocation key, AttachmentType<?> type) {
        AttachmentHelper.Ids.bind(key, type);
    }

    /** == 老 {@code CapabilityRegistry.getId(cap)}；null 表示未登记 wire id。 */
    public static ResourceLocation getId(AttachmentType<?> type) {
        return AttachmentHelper.Ids.idOf(type);
    }

    /** == 老 {@code CapabilityRegistry.getById(id)}。 */
    public static AttachmentType<?> getById(ResourceLocation id) {
        return AttachmentHelper.Ids.byId(id);
    }

    /** 老代码里的 {@code new ResourceLocation(InfectionIds.NAMESPACE, "kill_count")}。 */
    public static final ResourceLocation KILL_COUNT_ID =
            ResourceLocation.fromNamespaceAndPath(InfectionIds.NAMESPACE, "kill_count");

    private CapabilityRegistry() {
    }
}
