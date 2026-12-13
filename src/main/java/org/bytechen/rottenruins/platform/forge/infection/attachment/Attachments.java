package org.bytechen.rottenruins.platform.forge.infection.attachment;

import com.mojang.serialization.Codec;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.gameplay.magic.inventory.PlayerSpellInventories;
import org.bytechen.rottenruins.gameplay.magic.inventory.SpellInventory;
import org.bytechen.rottenruins.gameplay.magic.state.ManaAccount;
import org.bytechen.rottenruins.overworld.registry.capability.anomaly.AnomalyCapability;
import org.bytechen.rottenruins.overworld.registry.capability.base.AbstractCapability;
import org.bytechen.rottenruins.overworld.registry.capability.threat.ThreatCapability;
import org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffectHolder;
import org.bytechen.rottenruins.platform.minecraft.magic.MagicStorage;

import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 全部数据附件的注册中心 —— 替代 1.20.1 的
 * {@code platform.forge.infection.capability.CapabilityRegistry} 与
 * {@code overworld.registry.CapabilityRegistry}（后者用
 * {@code CapabilityManager.get(new CapabilityToken<>(){})} 拿 {@code Capability} 句柄，
 * 该类在 NeoForge 21.1 已不存在）。
 *
 * <p><b>包名保持 {@code platform.forge}</b>：按覆盖指令跳过
 * {@code platform.forge → platform.neoforge} 的目录改名（会打断 event/client/overworld
 * 等 200+ 处外部 import，留给后续 wave）。语义已完全 NeoForge 化。</p>
 *
 * <h3>注册时机（硬约束）</h3>
 * <p>{@code Attachments.ATTACHMENT_TYPES.register(modEventBus)} 必须在 mod 构造器里调；
 * {@code DeferredHolder#get()} 在注册完成前未 bound，静态块里读会 NPE ——
 * 所以 wire 用的 id↔type 映射表放在 {@link AttachmentHelper.Ids#bindAll()}，
 * 由 {@code FMLCommonSetupEvent#enqueueWork} 调用（HallMod 侧已接）。</p>
 *
 * <h3>附件名字清单（对外契约，跨包引用请以此为准）</h3>
 * <table border="1">
 *   <tr><th>字段</th><th>registry id</th><th>数据类型</th><th>copyOnDeath</th></tr>
 *   <tr><td>{@link #KILL_COUNT}</td><td>{@code rotten_ruins:kill_count}</td><td>{@link KillCountAttachment}</td><td>是</td></tr>
 *   <tr><td>{@link #PERSISTENT_NBT}</td><td>{@code rotten_ruins:persistent_nbt}</td><td>{@link CompoundTag}</td><td>是</td></tr>
 *   <tr><td>{@link #ANOMALY}</td><td>{@code rotten_ruins:anomaly}</td><td>{@link AnomalyCapability}</td><td>是</td></tr>
 *   <tr><td>{@link #THREAT}</td><td>{@code rotten_ruins:threat}</td><td>{@link ThreatCapability}</td><td>是</td></tr>
 *   <tr><td>{@link #CUSTOM_EFFECT}</td><td>{@code rotten_ruins:custom_effect}</td><td>{@link CustomEffectHolder}</td><td>是</td></tr>
 *   <tr><td>{@link #MANA}</td><td>{@code rotten_ruins:mana}</td><td>{@link ManaAccount}</td><td>是</td></tr>
 *   <tr><td>{@link #SPELL_INVENTORY}</td><td>{@code rotten_ruins:spell_inventory}</td><td>{@link SpellInventory}</td><td>是</td></tr>
 * </table>
 *
 * <h3>⚠ 改这块之前先读：附件化最容易制造循环依赖（2026-12 实踩 StackOverflowError）</h3>
 * <p>{@link #MANA} / {@link #SPELL_INVENTORY} 的读取方<b>只能</b>直接
 * {@code player.getData(Attachments.X)}；<b>不得</b>经 {@code MagicHandle.getPool/getMana} 绕一圈
 * —— 那两个方法的实现就是 {@code MagicRuntime.services().inventory/mana(player)}，而服务实现
 * {@code ForgeMagicServices} 正是读这两个附件 →
 * <b>{@code handle → services → attachment → handle} 无限递归，首次取法力/法术槽即 StackOverflowError</b>
 * （编译、静态检查全过，只在运行期炸）。</p>
 */
public final class Attachments {

    /** 第一个参数必须是 {@code NeoForgeRegistries.Keys.ATTACHMENT_TYPES}（ResourceKey，不是 Registry 本身）。 */
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, HallMod.MODID);

    /**
     * 击杀计数（{@link KillCountAttachment}）。
     * <ul>
     *   <li>{@code serialize(CODEC)} 取代 {@code serializeNBT/deserializeNBT}；</li>
     *   <li>{@code sync(STREAM_CODEC)} 取代 {@code PacketSyncCapability} + Provider 自建发包；</li>
     *   <li>{@code copyOnDeath()} 取代 1.20.1 {@code PlayerEvent.Clone} 手搬。</li>
     * </ul>
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<KillCountAttachment>> KILL_COUNT =
            ATTACHMENT_TYPES.register("kill_count", () -> AttachmentType
                    .builder((Supplier<KillCountAttachment>) KillCountAttachment::new)
                    .serialize(KillCountAttachment.CODEC)
                    .sync(KillCountAttachment.STREAM_CODEC)
                    .copyOnDeath()
                    .build());

    /**
     * 通用持久 NBT —— 取代 1.20.1 Forge 的 {@code Entity#getPersistentData()}。
     *
     * <p>1.21.1 的 {@code Entity} 没有这个 API，附件是唯一等价物；{@code copyOnDeath()} 让
     * 跨死亡保留（FirstJoin 延迟、RespawnStory 状态依赖这一点）。统一读取入口见
     * {@link PersistentNbt}。</p>
     *
     * <p><b>序列化方式</b>：{@code AttachmentType.serializable(Supplier)} 的约束是
     * {@code <S extends Tag, T extends INBTSerializable<S>>}，而 1.21.1 的 {@code CompoundTag}
     * <b>只 implements Tag</b>、不实现 {@code INBTSerializable} → 必须走
     * {@code .serialize(CompoundTag.CODEC)}（{@code Codec.PASSTHROUGH…}，任意 NBT 原样往返）。
     * 不声明 {@code .sync(...)}：{@code getPersistentData()} 在 1.20.1 也只有服务端用 → 协议零变化。</p>
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<CompoundTag>> PERSISTENT_NBT =
            ATTACHMENT_TYPES.register("persistent_nbt", () -> AttachmentType
                    .builder((Supplier<CompoundTag>) CompoundTag::new)
                    .serialize(CompoundTag.CODEC)
                    .copyOnDeath()
                    .build());

    /** 异常进度 —— 取代 {@code CapabilityRegistry.ANOMALY_CAP}；NBT 走 {@link #legacyCompound}，零变化。 */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<AnomalyCapability>> ANOMALY =
            ATTACHMENT_TYPES.register("anomaly", () -> AttachmentType
                    .builder((Supplier<AnomalyCapability>) AnomalyCapability::new)
                    .serialize(legacyCompound(AnomalyCapability::new))
                    .copyOnDeath()
                    .build());

    /** 威胁点数 —— 取代 {@code THREAT_CAP}；NBT 字段名仍为 {@code "Threat"}。 */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ThreatCapability>> THREAT =
            ATTACHMENT_TYPES.register("threat", () -> AttachmentType
                    .builder((Supplier<ThreatCapability>) ThreatCapability::new)
                    .serialize(legacyCompound(ThreatCapability::new))
                    .copyOnDeath()
                    .build());

    /** 自定义效果容器 —— 取代 {@code CUSTOM_EFFECT_CAP}；NBT 键仍为 {@code "RottenRuinsCustomEffects"}。 */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<CustomEffectHolder>> CUSTOM_EFFECT =
            ATTACHMENT_TYPES.register("custom_effect", () -> AttachmentType
                    .builder((Supplier<CustomEffectHolder>) CustomEffectHolder::new)
                    .serialize(legacyCompound(CustomEffectHolder::new))
                    .copyOnDeath()
                    .build());

    /**
     * <b>法力</b> —— 取代 1.20.1 {@code CapabilityRegistry.MANA_CAP}
     * （{@code ManaProvider} + {@code ManaAccount}）。
     *
     * <h4>为什么用 {@code IAttachmentSerializer} 而不是 {@code Codec}</h4>
     * <p>{@code ManaAccount}/{@code SpellInventory} 是<b>活的、绑定 owner 的对象</b>
     * （dirty 标记、依赖 {@code owner} 算 {@code getMaxMana()}），且
     * {@code ManaState.View}/{@code SpellInventorySnapshot} 在 1.21.1 里<b>并没有 CODEC</b>。
     * 所以走 {@code serialize(IAttachmentSerializer)}：它的
     * {@code read(IAttachmentHolder, Tag, HolderLookup.Provider)} 能拿到 holder → 在玩家身上重建对象；
     * 写入复用既有存档编码器 {@link MagicStorage#writeMana} —— <b>存档字节与 1.20.1 一致</b>。</p>
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ManaAccount>> MANA =
            ATTACHMENT_TYPES.register("mana", () -> AttachmentType
                    .builder((Function<IAttachmentHolder, ManaAccount>) holder -> new ManaAccount(asPlayer(holder)))
                    .serialize(ownerBound(ManaAccount.class,
                            player -> new ManaAccount(player),
                            (account, registries) -> MagicStorage.writeMana(account.storedState()),
                            (account, tag, registries) -> account.loadState(MagicStorage.readMana(tag, account.getMaxMana()))))
                    .copyOnDeath()
                    .build());

    /**
     * <b>法术槽</b> —— 取代 1.20.1 {@code CapabilityRegistry.MAGIC_POOL_CAP}
     * （{@code SpellInventoryProvider}）。
     *
     * <p><b>⚠ 读取方注意（防递归）</b>：直接 {@code player.getData(Attachments.SPELL_INVENTORY)} /
     * {@code (Attachments.MANA)}；<b>不得</b>经 {@code MagicHandle.getPool/getMana} 绕回自己（见类注释）。</p>
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<SpellInventory>> SPELL_INVENTORY =
            ATTACHMENT_TYPES.register("spell_inventory", () -> AttachmentType
                    .builder((Function<IAttachmentHolder, SpellInventory>) holder -> PlayerSpellInventories.create(asPlayer(holder)))
                    .serialize(ownerBound(SpellInventory.class,
                            PlayerSpellInventories::create,
                            (inventory, registries) -> MagicStorage.writePool(inventory.snapshot(), registries),
                            (inventory, tag, registries) -> inventory.applySnapshot(MagicStorage.readPool(tag, registries))))
                    .copyOnDeath()
                    .build());

    /** 附件只挂在玩家身上：holder 不是 {@link Player} 时立刻暴露（比静默 null 好排查）。 */
    private static Player asPlayer(IAttachmentHolder holder) {
        if (holder instanceof Player player) {
            return player;
        }
        throw new IllegalArgumentException(
                "Mana / spell-inventory attachments are player-only, got: " + holder.getClass().getName());
    }

    /**
     * 把 1.20.1 的「无参 {@code serializeNBT()} / {@code deserializeNBT(CompoundTag)}」包成 {@code Codec<T>}。
     *
     * <p>{@code AnomalyCapability}/{@code ThreatCapability}/{@code CustomEffectHolder} 继承的是
     * {@code overworld.registry.capability.base.AbstractCapability}（抽象
     * {@code CompoundTag serializeNBT()} + {@code void deserializeNBT(CompoundTag)}），
     * <b>不是</b> NeoForge 的 {@code INBTSerializable<CompoundTag>}（后者签名带 Provider），
     * 因此不能用 {@code AttachmentType.serializable(...)}。</p>
     *
     * <p>{@code CompoundTag.CODEC.xmap(...)} 往返：写入 = 老 {@code serializeNBT()}，
     * 读取 = 新建实例后 {@code deserializeNBT(tag)}。<b>存档字节与 1.20.1 完全一致</b>。</p>
     */
    private static <T extends AbstractCapability<T>> Codec<T> legacyCompound(Supplier<T> factory) {
        return CompoundTag.CODEC.xmap(
                tag -> {
                    T value = factory.get();
                    value.deserializeNBT(tag);
                    return value;
                },
                AbstractCapability::serializeNBT);
    }

    /**
     * 造一个「读时按 holder 重建、写时走既有存档编码器」的 {@link IAttachmentSerializer}。
     *
     * <p>签名（源码核验 21.1.212）：{@code T read(IAttachmentHolder holder, S tag, HolderLookup.Provider provider)}、
     * {@code S write(T attachment, HolderLookup.Provider provider)}。接口有两个方法 → 用匿名类，不能 lambda。</p>
     */
    private static <T> IAttachmentSerializer<CompoundTag, T> ownerBound(
            Class<T> type,
            Function<Player, T> create,
            BiFunction<T, HolderLookup.Provider, CompoundTag> write,
            AttachmentReader<T> read) {
        return new IAttachmentSerializer<>() {
            @Override
            public T read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
                T value = create.apply(asPlayer(holder));
                read.read(value, tag, provider);
                return value;
            }

            @Override
            public CompoundTag write(T attachment, HolderLookup.Provider provider) {
                return write.apply(attachment, provider);
            }
        };
    }

    @FunctionalInterface
    private interface AttachmentReader<T> {
        void read(T attachment, CompoundTag tag, HolderLookup.Provider registries);
    }

    private Attachments() {
    }
}
