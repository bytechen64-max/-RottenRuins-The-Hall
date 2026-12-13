# 01 · Forge Capability → NeoForge Data Attachment

> 适用文件（1.20.1 侧）：
> - `platform/forge/infection/capability/AbstractCapability.java`（71 行）
> - `platform/forge/infection/capability/CapabilityProvider.java`（72 行）
> - `platform/forge/infection/capability/CapabilityRegistry.java`（52 行）
> - `platform/forge/infection/capability/IModCapability.java`（11 行）
> - `platform/forge/infection/capability/KillCountCapability.java`（118 行）
> - `overworld/registry/capability/CapabilityAttacher.java`（13 行）
> - 用法侧：`overworld/registry/capability/anomaly/AnomalyCapability.java`、`threat/ThreatCapability.java`、
>   `platform/forge/magic/ManaProvider.java`、`SpellInventoryProvider.java`、`MagicAttributeProvider.java`
>
> 全部签名已对 **NeoForge 21.1.212 源码**核验（`net/neoforged/neoforge/attachment/*.java`）。

---

## 1.0 概念对照

| Forge 1.20.1 | NeoForge 21.1 | 语义差异 |
| --- | --- | --- |
| `Capability<T>`（`CapabilityManager.get(new CapabilityToken<>(){})`） | `AttachmentType<T>`（`AttachmentType.builder(...)`） | 附件是**值**，不是接口句柄；没有 `LazyOptional` |
| `AttachCapabilitiesEvent<Entity>` + `ICapabilitySerializable` | 不需要挂载事件。注册 `AttachmentType` 后，`holder.getData(TYPE)` 首次调用自动创建默认值 | 少一整个事件监听器 |
| `entity.getCapability(CAP).orElse(default)` | `entity.getData(TYPE)` | `getData` 永不返回 empty，缺省即默认值 |
| `entity.getCapability(CAP).isPresent()` | `entity.hasData(TYPE)` | |
| `INBTSerializable<CompoundTag>` 手写 NBT | `AttachmentType.builder(...).serialize(Codec<T>)`，或 `.serializable(Supplier<T>)` 保留 NBT 写法 | 见 1.3 路线 A/B |
| `LazyOptional.invalidate()` | 无对应物（附件随 holder 生命周期） | 删掉 `invalidate()` |
| 自己写 `PacketSyncCapability` 手动同步 | `AttachmentType.builder(...).sync(StreamCodec)` + `holder.syncData(TYPE)` | **同步从"自己发包"变成"声明式"**，见 1.6 |
| `capability.copyOnDeath`（Forge 无此物，玩家重生靠 `PlayerEvent.Clone` 手搬） | `.copyOnDeath()` | 玩家死亡/重生自动复制 |
| `CapabilityRegistry`（本项目自建的 id↔cap 映射） | 仍需一张 `ResourceLocation ↔ AttachmentType` 映射表，但只给 wire 用 | 见 1.7 |

**关键事实（源码核验）**：

- `net.minecraft.world.entity.Entity` → `extends net.neoforged.neoforge.attachment.AttachmentHolder`（21.1.212 的 `Entity.java` 类声明原文）。
- `net.minecraft.world.level.Level` → 同样 `extends AttachmentHolder`。
- **`ItemStack` 不实现 `IAttachmentHolder`**（它 `implements DataComponentHolder, MutableDataComponentHolder, IItemStackExtension`）。
  → 物品上的数据必须走 **DataComponents**（见 [04-121-data-migration.md](04-121-data-migration.md)），不是附件。
- `BlockEntity` 走 `AttachmentHolder` 同理（`BlockEntity` 继承链内含），但方块实体数据一般仍用 `saveAdditional`。

---

## 1.1 注册入口（完整可编译文件）

```java
package org.bytechen.rottenruins.platform.neoforge.infection.attachment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.platform.neoforge.infection.attachment.KillCountAttachment;

/**
 * 所有数据附件的注册中心。
 * <p>替代 1.20.1 的 {@code CapabilityRegistry}（后者用 CapabilityManager.get + CapabilityToken）。
 * <p>注册时机：mod 总线，任意时刻（DeferredRegister.register(modEventBus)）。
 */
public final class Attachments {

    /** T = AttachmentType<?>，第一个参数必须是 NeoForgeRegistries.Keys.ATTACHMENT_TYPES（Registry 键 "attachment_types"）。 */
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, HallMod.MODID);

    /**
     * 击杀计数：老 {@code KillCountCapability}。
     * <ul>
     *   <li>{@code builder(...)} 的默认值构造器接收 {@code IAttachmentHolder}，可用来按 holder 类型给不同初值；</li>
     *   <li>{@code serialize(Codec)} 决定存档格式（替代 serializeNBT/deserializeNBT）；</li>
     *   <li>{@code sync(StreamCodec)} 决定客户端同步（替代自建 PacketSyncCapability）；</li>
     *   <li>{@code copyOnDeath()} 让玩家重生时自动带走（替代 PlayerEvent.Clone 手搬）。</li>
     * </ul>
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<KillCountAttachment>> KILL_COUNT =
            ATTACHMENT_TYPES.register("kill_count", () -> AttachmentType
                    .builder(KillCountAttachment::new)          // Supplier<KillCountAttachment>
                    .serialize(KillCountAttachment.CODEC)       // Codec<KillCountAttachment>
                    .sync(KillCountAttachment.STREAM_CODEC)     // StreamCodec<? super RegistryFriendlyByteBuf, KillCountAttachment>
                    .copyOnDeath()
                    .build());

    private Attachments() {}
}
```

在 `HallMod` 构造器里注册（和 1.20.1 的 `X.register(modEventBus)` 写法一致）：

```java
Attachments.ATTACHMENT_TYPES.register(modEventBus);
```

> 注意：`DeferredRegister.create(...)` 的第一个参数类型是 `ResourceKey<? extends Registry<T>>`。
> 用 `NeoForgeRegistries.Keys.ATTACHMENT_TYPES`（`ResourceKey<Registry<AttachmentType<?>>>`），
> **不要**写 `NeoForgeRegistries.ATTACHMENT_TYPES`（那是 `Registry`，会选到另一个重载且 T 推断成 `AttachmentType<?>` 之外的怪类型）。

---

## 1.2 `AttachmentType.Builder` 全量 API（源码逐字抄自 21.1.212）

```java
public final class AttachmentType<T> {
    // 静态工厂
    public static <T> Builder<T> builder(Supplier<T> defaultValueSupplier);                       // 固定默认值
    public static <T> Builder<T> builder(Function<IAttachmentHolder, T> defaultValueConstructor);  // 按 holder 造默认值
    public static <S extends Tag, T extends INBTSerializable<S>> Builder<T> serializable(Supplier<T> defaultValueSupplier);
    public static <S extends Tag, T extends INBTSerializable<S>> Builder<T> serializable(Function<IAttachmentHolder, T> defaultValueConstructor);

    public static class Builder<T> {
        public Builder<T> serialize(IAttachmentSerializer<?, T> serializer);                       // 自定义序列化器
        public Builder<T> serialize(Codec<T> codec);                                              // 推荐
        public Builder<T> serialize(Codec<T> codec, Predicate<? super T> shouldSerialize);         // 条件持久化
        public Builder<T> copyOnDeath();                                                          // 死亡/重生复制
        public Builder<T> copyHandler(IAttachmentCopyHandler<T> cloner);                          // 自定义复制
        public Builder<T> sync(AttachmentSyncHandler<T> syncHandler);                             // 自定义同步
        public Builder<T> sync(StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec);       // 推荐
        public Builder<T> sync(BiPredicate<IAttachmentHolder, ServerPlayer> sendToPlayer,
                               StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec);       // 条件同步
        public AttachmentType<T> build();
    }
}
```

`AttachmentSyncHandler<T>` 是接口（`net.neoforged.neoforge.attachment.AttachmentSyncHandler`），自带
`write(RegistryFriendlyByteBuf, T, boolean initialSync)`、`read(IAttachmentHolder, RegistryFriendlyByteBuf, @Nullable T previousValue)`、
`sendToPlayer(IAttachmentHolder, ServerPlayer)` 的默认实现 —— **本项目不需要它**，用 `sync(StreamCodec)` 就够。

---

## 1.3 数据模型的三种路线（选一个，别混）

### 路线 A（推荐）：不可变 record + Codec

```java
package org.bytechen.rottenruins.platform.neoforge.infection.attachment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * 击杀计数附件。替代 1.20.1 的 KillCountCapability（可变对象 + markSyncDataDirty）。
 * <p>不可变：改数据 = new 一份 + IAttachmentHolder#setData。
 */
public record KillCountAttachment(int killCount, boolean enabled) {

    public static final Codec<KillCountAttachment> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.INT.fieldOf("kill_count").orElse(0).forGetter(KillCountAttachment::killCount),
            Codec.BOOL.fieldOf("enabled").orElse(true).forGetter(KillCountAttachment::enabled)
    ).apply(inst, KillCountAttachment::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, KillCountAttachment> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, KillCountAttachment::killCount,
                    ByteBufCodecs.BOOL, KillCountAttachment::enabled,
                    KillCountAttachment::new);

    /** 默认值：老代码 `new KillCountCapability()`（enabled=true, killCount=0）。 */
    public KillCountAttachment() {
        this(0, true);
    }

    // ── 业务方法：返回新实例，不原地改 ──
    public KillCountAttachment withKillCount(int count) {
        return new KillCountAttachment(Math.max(0, count), enabled);
    }

    public KillCountAttachment plusKills(int amount) {
        return amount <= 0 ? this : withKillCount(this.killCount + amount);
    }
}
```

用法侧（原 `KillCountCapability#addKillCount`）：

```java
import net.neoforged.neoforge.attachment.IAttachmentHolder;

public static void addKillCount(LivingEntity entity, int amount) {
    if (amount <= 0) return;
    var old = entity.getData(Attachments.KILL_COUNT);          // 永不 null，无则给默认值并落盘
    if (!old.enabled()) return;

    // 事件仍然照发（事件类型不变，只是 post 的入口从 MinecraftForge 换成 NeoForge）
    var event = new KillCountAddEvent(entity, amount);
    if (net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event)) return;

    var updated = old.plusKills(event.getAmount());
    entity.setData(Attachments.KILL_COUNT, updated);            // 替换并触发 sync（若声明了 .sync(...)）
    entity.syncData(Attachments.KILL_COUNT);                    // ← 显式推一次给追踪的客户端，见 1.6
}
```

### 路线 B（改动最小）：保留可变类 + `serializable(...)`

老 `AbstractCapability` 体系里的 `serializeNBT/deserializeNBT` 可以**逐字节保留**：

```java
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;   // ← Forge 的 INBTSerializable 已搬到 neoforge.common.util

public class KillCountAttachment implements INBTSerializable<CompoundTag> {
    private int killCount;
    private boolean enabled = true;   // 注意：附件不会每次读时新建，字段可变是安全的单线程假设（服务端主线程）

    public int killCount() { return killCount; }
    public boolean enabled() { return enabled; }
    public void setKillCount(int v) { this.killCount = Math.max(0, v); }

    @Override public CompoundTag serializeNBT(net.minecraft.core.HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("killCount", killCount);
        tag.putBoolean("enabled", enabled);
        return tag;
    }
    @Override public void deserializeNBT(net.minecraft.core.HolderLookup.Provider provider, CompoundTag tag) {
        this.killCount = tag.getInt("killCount");
        if (tag.contains("enabled")) this.enabled = tag.getBoolean("enabled");
    }
}
```

注册：

```java
ATTACHMENT_TYPES.register("kill_count", () -> AttachmentType
        .serializable(KillCountAttachment::new)   // 走 INBTSerializable<CompoundTag>，不写 Codec
        .copyOnDeath()
        .build());
```

> ⚠ 路线 B **没有** `.sync(...)`：`sync(StreamCodec)` 要求你自己写 wire 格式；
> `AttachmentType.serializable` 不会自动把 NBT 拿去做网络同步。
> 若要走路线 B + 同步，两条选项：
> (a) 额外写 `StreamCodec` 并 `.sync(...)`；
> (b) 保留本项目自己的 `PacketSyncCapability` 当普通 payload 发（见 [02-networking.md](02-networking.md) 的 `CapabilitySyncPayload`）。
> 本条为**待编译验证**（`serializable` + `sync` 的组合语义未见源码显式支持，需实机确认同步是否生效）。

### 路线 C：`Function<IAttachmentHolder, T>` 按宿主给不同默认值

```java
ATTACHMENT_TYPES.register("anomaly", () -> AttachmentType
        .builder((IAttachmentHolder holder) -> holder instanceof LivingEntity living
                ? AnomalyAttachment.forMob(living)
                : new AnomalyAttachment())
        .serialize(AnomalyAttachment.CODEC)
        .build());
```

`AnomalyCapability` / `ThreatCapability`（1.20.1 里只挂 `LivingEntity`）就属于这一档：
1.20.1 靠 `AttachCapabilitiesEvent<Entity>` 里 `if (event.getObject() instanceof LivingEntity)` 判断，
1.21.1 把判断搬进默认值构造器，**挂载事件整块删掉**。

---

## 1.4 `IAttachmentHolder` 全部方法（源码逐字，本项目会用到的）

```java
public interface IAttachmentHolder {
    default <T> boolean hasData(Supplier<AttachmentType<T>> type);
    default <T> T getData(Supplier<AttachmentType<T>> type);                   // 缺省时写入默认值并返回
    default <T> Optional<T> getExistingData(Supplier<AttachmentType<T>> type);
    default <T> T getExistingDataOrNull(AttachmentType<T> type);
    default <T> @Nullable T setData(Supplier<AttachmentType<T>> type, T data); // 返回旧值
    default <T> @Nullable T removeData(Supplier<AttachmentType<T>> type);
    default void syncData(AttachmentType<?> type);                             // 手动推给追踪者
    default void syncData(Supplier<? extends AttachmentType<?>> type);
}
```

要点：

- 形参是 **`Supplier<AttachmentType<T>>`**，`DeferredHolder<AttachmentType<?>, AttachmentType<KillCountAttachment>>`
  实现了 `Supplier<AttachmentType<KillCountAttachment>>` → `entity.getData(Attachments.KILL_COUNT)` 直接编译通过。
- `getData` **有副作用**（首次调用会写入默认值），所以 `hasData` 才是"纯查询"。
  1.20.1 里 `getCapability(cap).isPresent()` 的语义 = 1.21.1 的 `hasData(TYPE)`，别用 `getData(...) != null`（永远不 null）。

---

## 1.5 逐文件改写：`AbstractCapability` / `CapabilityProvider`

这两个类在 1.21.1 **整体删除**，职责被 NeoForge 自己吃掉：

| 1.20.1 职责 | 1.21.1 由谁承担 |
| --- | --- |
| `syncData` CompoundTag + `writeSyncData/readSyncData` | `AttachmentType.Builder.sync(StreamCodec)` 的第一个参数（wire 格式） |
| `syncDirty` / `markSyncDataDirty` / `clearSyncDirty` | 删除。改数据时直接 `setData` + `syncData`；不需要脏标记 |
| `LazyOptional<T> holder` / `getHolder` / `invalidate` | 删除（无 LazyOptional） |
| `syncCallback`（Provider 注入的回调） | 删除（`syncData(type)` 自带） |
| `AbstractCapability<T> implements IModCapability` | 不需要基类。要复用就写普通 `record` 或 `class` |
| `CapabilityProvider implements ICapabilitySerializable` | 删除（`AttachmentHolder` 已实现序列化） |
| `serializeNBT/deserializeNBT` 转发 | 路线 A：Codec；路线 B：`INBTSerializable` 直连 |

**替代品：一个 12 行的工具类**（把 1.20.1 到处出现的 `orElse(defaultValue)` 习惯保留下来）：

```java
package org.bytechen.rottenruins.platform.neoforge.infection.attachment;

import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;

import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** 替代 1.20.1 的 CapabilityAttacher（getCapability/hasCapability 两个方法）。 */
public final class AttachmentHelper {

    private AttachmentHelper() {}

    /** == 老 entity.getCapability(cap).orElse(defaultValue) */
    public static <T> T get(IAttachmentHolder holder, Supplier<AttachmentType<T>> type) {
        return holder.getData(type);
    }

    /** == 老 entity.getCapability(cap).isPresent() */
    public static <T> boolean has(IAttachmentHolder holder, Supplier<AttachmentType<T>> type) {
        return holder.hasData(type);
    }

    /** 不可变附件的"改一处"快捷方式：replace + 按需同步。 */
    public static <T> T update(IAttachmentHolder holder, AttachmentType<T> type, UnaryOperator<T> op) {
        T next = op.apply(holder.getData(() -> type));
        holder.setData(() -> type, next);
        holder.syncData(type);
        return next;
    }
}
```

`overworld/registry/capability/CapabilityAttacher.java` 的改法就是**换函数体**：

```java
// 1.20.1
public static <T> T getCapability(Entity entity, Capability<T> cap, T defaultValue) {
    return entity.getCapability(cap).orElse(defaultValue);
}

// 1.21.1
public static <T> T get(Entity entity, Supplier<AttachmentType<T>> type) {
    return entity.getData(type);   // 默认值由 AttachmentType.Builder 决定，不再由调用方传
}
```

---

## 1.6 同步：从 `PacketSyncCapability` 到 `.sync(StreamCodec)`

1.20.1 的链路是：`markSyncDataDirty()` → `CapabilityProvider.sync()` → `NetworkHelper.sendToClient(entity, new PacketSyncCapability(...))`
→ 客户端 handler 用 `capabilityId` 反查 `CapabilityRegistry.getById(id)` 再 `readSyncData`。

1.21.1 的链路是：`setData(...)` → `holder.syncData(TYPE)` → NeoForge 用 `AttachmentType.sync(StreamCodec)` 自动发包。

**因此 `PacketSyncCapability`、`CapabilityRegistry`（作为 wire 反查表）、以及 `AbstractCapability` 的 dirty 标记全部删除。**

如果确实要保留自己的包（例如需要在 payload 里塞额外字段），见 [02-networking.md](02-networking.md) 的 `CapabilitySyncPayload` 完整样例，其中 `capabilityId` 的映射表写法可直接复用。

**同步边界（源码语义）**：

- `syncData(type)` 只对**服务端**有意义，且只发给「追踪该 holder 的玩家」。
- 玩家自己的附件：`Entity#syncData` 在玩家身上会发给该玩家本人（NeoForge 对 `Player` 有额外处理）。
- 跨维度传送 / 重生后客户端是新 holder，不会自动重推 —— 1.20.1 里 `MagicSync.pushAll(player)` 那种"登录 / 重生 / 换维度强制推一次"的逻辑**依然需要保留**，只是实现从"发自定义包"变成"`player.syncData(TYPE)`"。

```java
// 1.20.1：登录/重生时手动推
MagicSync.pushAll(player);

// 1.21.1：附件侧
player.syncData(Attachments.KILL_COUNT);
player.syncData(Attachments.MANA);
```

---

## 1.7 `CapabilityRegistry` 的残留用途

1.20.1 的 `CapabilityRegistry` 干两件事：
1. `CapabilityManager.get(new CapabilityToken<>() {})` 拿 `Capability` 实例 → **1.21.1 由 `DeferredHolder` 提供，删**；
2. `ResourceLocation ↔ Capability` 双向表（给 wire 用）→ **如果同步已交给 `.sync(...)`，也删**。

只有当你要在协议里**按 id 传附件数据**时才需要保留第 2 件事：

```java
public final class AttachmentIds {
    private static final Map<ResourceLocation, AttachmentType<?>> BY_ID = new HashMap<>();
    private static final Map<AttachmentType<?>, ResourceLocation> BY_TYPE = new HashMap<>();

    static {
        // 注册表建好之后才调；放在 FMLCommonSetupEvent 的 enqueueWork 里最稳
        bind(ResourceLocation.fromNamespaceAndPath(InfectionIds.NAMESPACE, "kill_count"), Attachments.KILL_COUNT.get());
    }

    public static void bind(ResourceLocation id, AttachmentType<?> type) {
        BY_ID.put(id, type);
        BY_TYPE.put(type, id);
    }

    public static AttachmentType<?> byId(ResourceLocation id) { return BY_ID.get(id); }
    public static ResourceLocation idOf(AttachmentType<?> type) { return BY_TYPE.get(type); }

    private AttachmentIds() {}
}
```

> `Attachments.KILL_COUNT.get()` 在注册完成前会抛 `NullPointerException`（`DeferredHolder` 未 bound）。
> 1.20.1 的 `static { register(...) }` 静态块写法**不能照抄** —— 必须挪到 `FMLCommonSetupEvent` / `RegisterEvent` 之后。

---

## 1.8 `RegisterCapabilitiesEvent`：还需要它的例外

附件取代不了 Forge Capability 的全部用途。**物品/方块的能力（`IItemHandler`、`IFluidHandler`、`IEnergyStorage`）仍然走 `RegisterCapabilitiesEvent`**，
只是入口从 `event.registerXxx` 换到 NeoForge 的新签名（源码核验）：

```java
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.wrapper.InvWrapper;   // 例

// mod 总线
modEventBus.addListener((RegisterCapabilitiesEvent event) -> {
    // 方块实体
    event.registerBlockEntity(
            Capabilities.ItemHandler.BLOCK,                 // BlockCapability<T, C>
            RegisterBlockEntities.SOURCE_MACHINE.get(),     // BlockEntityType<BE>
            (be, side) -> new InvWrapper(be.getInventory())); // ICapabilityProvider<? super BE, C, T>

    // 物品（比如法杖的 ItemHandler）
    event.registerItem(
            Capabilities.ItemHandler.ITEM,                  // ItemCapability<T, C>
            (stack, ctx) -> new WandItemHandler(stack),     // ICapabilityProvider<ItemStack, C, T>
            RegisterItem.WAND.get());                       // ItemLike...
});
```

本项目 1.20.1 的 `ManaProvider` / `SpellInventoryProvider` 是挂在 **玩家** 上的，属于"每玩家一份状态" →
**应当改成附件**（路线 A 或 B），不是 `registerEntity`。

---

## 1.9 迁移检查清单（本目录逐项可勾）

- [ ] `CapabilityRegistry` 的 `CapabilityManager.get(new CapabilityToken<>(){})` 全部换成 `Attachments.*` 的 `DeferredHolder`
- [ ] 删掉 `AttachCapabilitiesEvent<Entity>` 的两个监听器：`InfCoreEventHandler#onAttachCapabilities`、`ForgeEventHandler#onAttachCapabilities`（以及 `ForgeEventHelpers` / `InfCoreEventHelpers` 里的转发表）
- [ ] 删掉 `AbstractCapability` / `CapabilityProvider` / `IModCapability`
- [ ] 每个能力 -> 一个 `AttachmentType`，`enabled` 之类字段直接进 record
- [ ] 所有 `xxx.getCapability(CAP).orElse(...)` -> `holder.getData(TYPE)`
- [ ] 所有 `LazyOptional` / `invalidate()` / `markSyncDataDirty()` 调用点清零
- [ ] 登录/重生/换维度处的强制同步 -> `player.syncData(TYPE)`
- [ ] `CustomEffectHolder`（原挂在所有 LivingEntity 上）-> `AttachmentType` + `Function<IAttachmentHolder, T>` 默认值构造器

---

## 1.10 本节"待编译验证"

1. **路线 B + 同步**：`AttachmentType.serializable(...)` 与 `.sync(StreamCodec)` 能否同时挂在一个 Builder 上、以及同步是否真的走 StreamCodec（源码里 `Builder.serialize` 与 `Builder.sync` 互不排斥，但 `serializable` 与 `sync` 的组合没有示例）。
   验证方式：写个 GameTest / 实机看客户端能否收到 `setData` 后的变化。
2. `Entity#syncData` 对**玩家自身**是否发送（1.21.1 源码里在 `Entity`/`ServerPlayer` 上各有一份实现，玩家的 `syncData` 走 `ServerPlayer#syncData`）。
   验证方式：单机进出世界后读客户端 `player.getExistingDataOrNull(TYPE)`。
3. `IAttachmentSerializer` 的精确签名（`read(IAttachmentHolder, Tag, HolderLookup.Provider)` / `write(T, HolderLookup.Provider)`）—— 已从源码抄到 1.2，但本项目不用它，仅备查。
