package org.bytechen.rottenruins.platform.forge.infection.attachment;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * {@code Entity#getPersistentData()} 的 1.21.1 等价物 —— 统一走附件 {@link Attachments#PERSISTENT_NBT}。
 *
 * <h3>为什么需要这层</h3>
 * <p>1.20.1 Forge 在 {@code Entity} 上塞了一个「随实体 NBT 落盘的通用 tag」，业务代码到处
 * {@code entity.getPersistentData().getCompound(...)}（story 4 处、bell 3 处、event/impl 5 处）。
 * NeoForge 21.1 没有这个 API，唯一等价物是附件；而附件只能注册在 platform 层，
 * 所以这里提供唯一的取值口，避免每个调用点各自 {@code getData} 并各自处理「根 tag 是否为空」。</p>
 *
 * <h3>存档布局（刻意保持）</h3>
 * <ul>
 *   <li>老：{@code entity.getPersistentData()} → 根（Forge 的 {@code NeoForgeData}）→ 业务自建子 key；</li>
 *   <li>新：{@code Attachments.PERSISTENT_NBT} → 根（同一份内容）→ 业务自建子 key。</li>
 * </ul>
 * <p>业务层写进根里的 key（{@code "rotten_ruins.silent_bell"}、{@code Player.PERSISTED_NBT_TAG}
 * = {@code "PlayerPersisted"}、{@code "rotten_ruins:story_state"} 等）<b>一个都不变</b>，
 * 所以 1.20.1 存档里的这些 key 在迁移后仍在同一层级可读。</p>
 *
 * <p><b>死亡/重生</b>：附件声明了 {@code copyOnDeath()}，等价老 {@code getPersistentData} 的
 * 「死亡后仍然跟着玩家走」；{@code PlayerEvent.Clone} 里手搬 tag 的那段（{@code StoryMemoryStore#copy}）
 * 因此变成「同 key 幂等复制」，保留以防 1.20.1 存档迁移场景。</p>
 */
public final class PersistentNbt {

    private PersistentNbt() {
    }

    /**
     * 取持久 tag（<b>可变对象，就地改即可</b>，无需 {@code setData}）。
     * <p>附件默认值就是 {@code new CompoundTag()}，所以永远不为 null、不需要判空建子 tag。</p>
     */
    public static CompoundTag of(Entity entity) {
        return entity.getData(Attachments.PERSISTENT_NBT);
    }

    /** {@code Player} 版本（玩家是最主要的使用者；签名区分只是为了让调用点读起来更像老代码）。 */
    public static CompoundTag of(Player player) {
        return player.getData(Attachments.PERSISTENT_NBT);
    }

    /** 只读探针：没有数据时返回 null（不创建、不落盘）。 */
    @Nullable
    public static CompoundTag peek(Entity entity) {
        return entity.getExistingDataOrNull(Attachments.PERSISTENT_NBT);
    }
}
