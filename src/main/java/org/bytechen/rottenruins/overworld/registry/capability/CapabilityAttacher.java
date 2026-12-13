package org.bytechen.rottenruins.overworld.registry.capability;

import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.attachment.AttachmentType;

import java.util.function.Supplier;

/**
 * 附件读写门面 —— 1.20.1 的 {@code CapabilityAttacher}（{@code getCapability/hasCapability}）的 1.21.1 形态。
 *
 * <h3>类型替换（无法 1:1 对齐的点）</h3>
 * <p>1.20.1 签名是 {@code (Entity, Capability<T>, T defaultValue)}；NeoForge 21.1 没有
 * {@code Capability} 这个类型，第二参数改为 {@code Supplier<AttachmentType<T>>}
 * （{@code DeferredHolder} 正好实现它，所以传 {@code Attachments.ANOMALY} 就能直接编译）。</p>
 *
 * <h3>默认值语义变化（重要）</h3>
 * <p>老代码靠调用方传 {@code defaultValue}（常见 {@code null} 或 {@code 0}）；
 * 1.21.1 的默认值由 {@code AttachmentType.Builder.builder(...)} 决定，
 * {@code getData} <b>永不返回 null</b>。因此：</p>
 * <ul>
 *   <li>{@link #getCapability} 的第三个参数保留只为编译兼容，<b>不再使用</b>；
 *       想「没有就是 null」请用 {@link #getOrNull}（内部 {@code getExistingDataOrNull}，纯查询、不落地）；</li>
 *   <li>{@link #hasCapability} 用 {@code hasData}（纯查询），不要用 {@code getData(...) != null}。</li>
 * </ul>
 */
public class CapabilityAttacher {

    /** == 老 {@code getCapability(entity, cap, defaultValue)}；{@code defaultValue} 仅为兼容保留。 */
    public static <T> T getCapability(Entity entity, Supplier<AttachmentType<T>> type, T defaultValue) {
        return entity.getData(type);
    }

    /** 只读缺省值：实体上<b>没有</b>这份附件数据时返回 null（不创建、不落盘）。 */
    public static <T> T getOrNull(Entity entity, AttachmentType<T> type) {
        return entity.getExistingDataOrNull(type);
    }

    /** == 老 {@code hasCapability(entity, cap)} */
    public static <T> boolean hasCapability(Entity entity, Supplier<AttachmentType<T>> type) {
        return entity.hasData(type);
    }

    /** 读值（永不 null，缺省即附件默认值）。 */
    public static <T> T get(Entity entity, Supplier<AttachmentType<T>> type) {
        return entity.getData(type);
    }
}
