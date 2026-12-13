# 02 · SimpleChannel → CustomPacketPayload

> 适用文件（1.20.1 侧）：
> - `network/NetworkHelper.java`（161 行，SimpleChannel + 13 个 registerMessage + 方向钉死）
> - `network/all/UniversalPacket.java`、`network/all/PacketActionRegistry.java`、`network/all/tools/UniversalPacketData.java`
> - `platform/forge/magic/network/c2s/WheelActionPacket.java`、`s2c/ManaSyncPacket.java`、`s2c/MagicPoolSyncPacket.java`
> - `platform/forge/infection/network/PacketSyncCapability.java`、`PacketSyncWorldData.java`、`PacketSyncDifficulty.java`、`NetworkHelper.java`（感染侧独立频道）
> - 其余 12 个 `network/c2s|s2c/*Packet.java`
>
> 签名已对 **NeoForge 21.1.212 + MC 1.21.1 源码**核验：
> `net/neoforged/neoforge/network/{PacketDistributor,event/RegisterPayloadHandlersEvent,registration/PayloadRegistrar,handling/IPayloadContext}.java`。

---

## 2.0 概念对照

| Forge 1.20.1 | NeoForge 21.1 | 说明 |
| --- | --- | --- |
| `SimpleChannel NETWORK`（`NetworkRegistry.newSimpleChannel`） | **没有 channel 对象**。payload 注册即通道 | 每个 `CustomPacketPayload.Type<T>` 就是一条"通道" |
| `NETWORK.registerMessage(id++, Cls, encode, decode, handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT))` | `registrar.playToClient(TYPE, STREAM_CODEC, handler)` | 方向从 `Optional` 变成**方法名**，编译期强制 |
| 包序号 `packetId++` | **删除**。序号由 `Type` 的 `ResourceLocation` 自动分配 | `PacketActionRegistry` 里"不新增包序号"的注释可以作废 |
| 协议版本 `PROTOCOL_VERSION = "4"` | `event.registrar("1")` 的字符串参数 | 语义相同：两端版本不一致会拒连 |
| `FriendlyByteBuf` + 手写 `encode/decode` | `StreamCodec<? super RegistryFriendlyByteBuf, T>`（`StreamCodec.composite(...)`） | 手写 JSON/NBT 也可以，`ByteBufCodecs.COMPOUND_TAG` |
| `NetworkEvent.Context`：`enqueueWork` / `setPacketHandled` / `getSender` / `getDirection` | `IPayloadContext`：`enqueueWork` / **无 setPacketHandled** / `player()` / `flow()` | 不调 `setPacketHandled(true)` 了，**默认已处理** |
| `NetworkHelper.sendToPlayer(player, msg)` | `PacketDistributor.sendToPlayer(player, payload)` | |
| `NETWORK.send(PacketDistributor.TRACKING_ENTITY.with(() -> e), msg)` | `PacketDistributor.sendToPlayersTrackingEntity(e, payload)` | |
| `TRACKING_ENTITY_AND_SELF` | `PacketDistributor.sendToPlayersTrackingEntityAndSelf(e, payload)` | |
| `PacketDistributor.ALL.noArg()` | `PacketDistributor.sendToAllPlayers(payload)` | |
| `PacketDistributor.NEAR.with(() -> new TargetPoint(x,y,z,r,dim))` | `PacketDistributor.sendToPlayersNear(level, excluded, x, y, z, radius, payload)` | 签名见 2.4 |
| `NETWORK.sendToServer(msg)` | `PacketDistributor.sendToServer(payload)` | |
| `DistExecutor.unsafeRunWhenOn(Dist.CLIENT, ...)` | 删除。改成"服务端/客户端专用 handler 类"+ `context.player()` 侧判 | 见 2.6 |

`PacketDistributor` 全部静态方法（源码逐字）：

```java
public static void sendToServer(CustomPacketPayload payload, CustomPacketPayload... payloads);
public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload, CustomPacketPayload... payloads);
public static void sendToPlayersInDimension(ServerLevel level, CustomPacketPayload payload, CustomPacketPayload... payloads);
public static void sendToPlayersNear(ServerLevel level, @Nullable ServerPlayer excluded,
                                     double x, double y, double z, double radius,
                                     CustomPacketPayload payload, CustomPacketPayload... payloads);
public static void sendToAllPlayers(CustomPacketPayload payload, CustomPacketPayload... payloads);
public static void sendToPlayersTrackingEntity(Entity entity, CustomPacketPayload payload, CustomPacketPayload... payloads);
public static void sendToPlayersTrackingEntityAndSelf(Entity entity, CustomPacketPayload payload, CustomPacketPayload... payloads);
public static void sendToPlayersTrackingChunk(ServerLevel level, ChunkPos chunkPos, CustomPacketPayload payload, CustomPacketPayload... payloads);
```

---

## 2.1 一个 payload 的最小完整形态（可直接编译）

```java
package org.bytechen.rottenruins.network.all;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.bytechen.rottenruins.HallMod;

/**
 * 替代 1.20.1 的 UniversalPacket（String action + UniversalPacketData）。
 * <p>wire 格式保持不变：先 action 字符串，再 tag。
 */
public record UniversalPayload(String action, net.minecraft.nbt.CompoundTag data) implements CustomPacketPayload {

    /** 1.21 的 "包 id"。必须全局唯一，两端用同一个 ResourceLocation。 */
    public static final CustomPacketPayload.Type<UniversalPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "universal"));

    public static final StreamCodec<RegistryFriendlyByteBuf, UniversalPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, UniversalPayload::action,
                    ByteBufCodecs.COMPOUND_TAG, UniversalPayload::data,
                    UniversalPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;   // 必须返回同一个实例
    }
}
```

三条硬规则（`RegisterPayloadHandlersEvent` 的 javadoc 原文）：

1. **不要在 StreamCodec 里写自己的 id**，框架会写。
2. payload 必须注册后才能发送。
3. payload 只能在它注册时声明的 `ConnectionProtocol`（这里是 PLAY）上发送。

---

## 2.2 注册入口（替代两个 `NetworkHelper.register()`）

```java
package org.bytechen.rottenruins.network;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.network.all.PacketActionRegistry;
import org.bytechen.rottenruins.network.all.UniversalPayload;
import org.bytechen.rottenruins.platform.neoforge.magic.network.s2c.ManaSyncPayload;

/** 替代 1.20.1 的 NetworkHelper.register()（原来在 FMLCommonSetupEvent 里手动调）。 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModNetwork {

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        // "1" == 1.20.1 里的 PROTOCOL_VERSION。改动 wire 格式时 +1。
        final PayloadRegistrar registrar = event.registrar("1");

        // ── C2S：客户端 -> 服务端 ──
        registrar.playToServer(
                UniversalPayload.TYPE,
                UniversalPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() ->
                        PacketActionRegistry.dispatch(payload.action(), payload.data(), ctx)));

        // ── S2C：服务端 -> 客户端（1.20.1 里用 Optional.of(PLAY_TO_CLIENT) 钉死的那批）──
        registrar.playToClient(
                ManaSyncPayload.TYPE,
                ManaSyncPayload.STREAM_CODEC,
                ManaSyncPayload::handle);
    }

    private ModNetwork() {}
}
```

### 与 1.20.1 的一一对应

| 1.20.1 | 1.21.1 |
| --- | --- |
| `NetworkHelper.register()`（`network` 包，13 个包） | `ModNetwork.register` 里 13 个 `registrar.playToXxx` |
| 感染侧独立 `NetworkHelper`（另一个 `SimpleChannel`，3 个包） | **合并进同一个 registrar**。1.21 没有 "channel 名"概念，`Type` 的 `ResourceLocation` 就是唯一标识；保持 `rotten_ruins:main` 那种"频道名"已无意义 |
| `Optional.of(NetworkDirection.PLAY_TO_CLIENT)` | `registrar.playToClient(...)` |
| `Optional.of(NetworkDirection.PLAY_TO_SERVER)` | `registrar.playToServer(...)` |
| 5 参（双向） | `registrar.playBidirectional(...)` |
| `SimpleChannel#registerMessage` 返回序号 | 无返回值 |

```java
// PayloadRegistrar 全部方向方法（源码逐字）
public <T extends CustomPacketPayload> PayloadRegistrar playToClient (Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> reader, IPayloadHandler<T> handler);
public <T extends CustomPacketPayload> PayloadRegistrar playToServer (Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> reader, IPayloadHandler<T> handler);
public <T extends CustomPacketPayload> PayloadRegistrar playBidirectional(Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> reader, IPayloadHandler<T> handler);
// 配置阶段（本项目不用）
public <T extends CustomPacketPayload> PayloadRegistrar configurationToClient/configurationToServer/configurationBidirectional(Type<T> type, StreamCodec<? super FriendlyByteBuf, T> reader, IPayloadHandler<T> handler);
// 双协议（PLAY + CONFIGURATION）
public <T extends CustomPacketPayload> PayloadRegistrar commonToClient/commonToServer/commonBidirectional(...);
// 修饰器
public PayloadRegistrar executesOn(HandlerThread thread);
public PayloadRegistrar versioned(String version);   // 只在这段区间生效
public PayloadRegistrar optional();                   // 对端没装本 mod 时不拒连
```

> `optional()` 很重要：本项目若想让"客户端没装 mod 也能进服务器"（例如只装服务端），把非必要包用
> `registrar.optional().playToClient(...)`。1.20.1 里是通过 `NetworkRegistry.newSimpleChannel` 的
> `s -> true` 谓词实现的，1.21 换成这个开关。

---

## 2.3 三个真实包的改写

### (A) `WheelActionPacket`（C2S，走 UniversalPacket action 分发）

1.20.1 的结构是「一个 `UniversalPacket` + `PacketActionRegistry` 按 action 字符串分发」，发送端只构造 tag。
**这个结构在 1.21.1 完全保留**，只改三处：发送 API、ctx 类型、注册入口。

```java
package org.bytechen.rottenruins.platform.neoforge.magic.network.c2s;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bytechen.rottenruins.network.all.UniversalPayload;
import org.bytechen.rottenruins.network.all.PacketActionRegistry;

/** 客户端 -> 服务端：轮盘施法界面操作（配置映射 + 施法手势）。 */
public final class WheelActionPacket {

    public static final String ACTION = "rotten_ruins:wheel_action";

    public static final int ACT_CONFIG = 0;
    public static final int ACT_BEGIN = 1;
    public static final int ACT_CAST = 2;
    public static final int ACT_END = 3;
    public static final int ACT_CANCEL = 4;

    private WheelActionPacket() {}

    // ════════ 发送端（客户端） ════════

    public static void sendConfig(int page, int[] wheelSlots) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("a", ACT_CONFIG);
        tag.putInt("pg", page);
        tag.putIntArray("slots", wheelSlots == null ? new int[0] : wheelSlots);
        send(tag);
    }

    public static void sendBegin(int page, int index)  { sendSimple(ACT_BEGIN, page, index); }
    public static void sendCast(int page, int index)   { sendSimple(ACT_CAST, page, index); }

    public static void sendEnd() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("a", ACT_END);
        send(tag);
    }

    public static void sendCancel() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("a", ACT_CANCEL);
        send(tag);
    }

    private static void sendSimple(int action, int page, int index) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("a", action);
        tag.putInt("pg", page);
        tag.putInt("ix", index);
        send(tag);
    }

    private static void send(CompoundTag tag) {
        // 1.20.1: NetworkHelper.sendToServer(new UniversalPacket(ACTION, UniversalPacketData.ofNbt(tag)));
        PacketDistributor.sendToServer(new UniversalPayload(ACTION, tag));
    }

    // ════════ 接收端（服务端） ════════

    /** 在 ModNetwork.register 里（或任意 mod 总线订阅处）调用一次。 */
    public static void register() {
        PacketActionRegistry.register(ACTION, (data, ctx) -> {
            // 1.20.1: ctx 是 NetworkEvent.Context，用 ctx.getSender()
            // 1.21.1: ctx 是 IPayloadContext，用 ctx.player()（返回 Player）
            if (!(ctx.player() instanceof ServerPlayer sender)) return;
            handle(sender, data);
        });
    }

    private static void handle(ServerPlayer player, CompoundTag tag) {
        if (player.isSpectator()) return;
        // …业务逻辑与 1.20.1 逐行相同，此处省略…
    }
}
```

`PacketActionRegistry` 的签名改动只有 ctx 类型（建议直接用 `IPayloadContext` 而不是自定义 ctx）：

```java
package org.bytechen.rottenruins.network.all;

import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;

public final class PacketActionRegistry {

    @FunctionalInterface
    public interface ActionHandler {
        void handle(CompoundTag data, IPayloadContext ctx);   // ← 唯一改动
    }

    private static final Map<String, ActionHandler> HANDLERS = new HashMap<>();

    public static void register(String action, ActionHandler handler) {
        HANDLERS.put(action, handler);
    }

    public static void dispatch(String action, CompoundTag data, IPayloadContext ctx) {
        ActionHandler handler = HANDLERS.get(action);
        if (handler != null) handler.handle(data, ctx);
    }

    private PacketActionRegistry() {}
}
```

> ⚠ **C2S 侧守卫**：1.20.1 靠 `NetworkDirection.PLAY_TO_SERVER` 保证方向。1.21 的 `playToServer`
> 同样两端强制，但客户端如果被别的 mod 塞了一个伪造 payload，`ctx.player()` 在客户端会返回
> `LocalPlayer`。`instanceof ServerPlayer` 判空是必须的（上面已写）。

### (B) `ManaSyncPacket`（S2C，方向钉死 + 侧守卫）

```java
package org.bytechen.rottenruins.platform.neoforge.magic.network.s2c;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.core.magic.state.ManaState;

/**
 * 法力同步（S2C）。
 * <p>1.20.1 是 entityId + MagicNetworkCodec.writeMana(buf, state)；
 * 1.21.1 直接扁平成 3 个 varint（wire 语义不变，字段顺序不变）。
 */
public record ManaSyncPayload(int entityId, int mana, int maximum) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ManaSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "mana_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ManaSyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ManaSyncPayload::entityId,
                    ByteBufCodecs.VAR_INT, ManaSyncPayload::mana,
                    ByteBufCodecs.VAR_INT, ManaSyncPayload::maximum,
                    ManaSyncPayload::new);

    /** 兼容 1.20.1 调用点：MagicSync.pushMana 传的是 ManaState.View。 */
    public static ManaSyncPayload of(int entityId, ManaState.View view) {
        return new ManaSyncPayload(entityId, view.mana(), view.maximum());
    }

    public ManaState.View view() {
        return new ManaState.View(mana, maximum);
    }

    /** handler：只会在客户端被调用（playToClient 注册保证）。 */
    public static void handle(ManaSyncPayload payload, IPayloadContext ctx) {
        // Registrar 默认把 handler 包到主线程，所以这里不再需要 enqueueWork。
        // 仍保留一次 enqueueWork 也不会错，但没必要。
        org.bytechen.rottenruins.client.magic.MagicPacketHandlers
                .applyMana(payload.entityId(), payload.view());
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
```

**关键变化：`DistExecutor.unsafeRunWhenOn(Dist.CLIENT, ...)` 怎么处理**

1.20.1 写这个是因为 handler 类在专用服务端会 `NoClassDefFoundError`。
1.21.1 的正确姿势：

1. `playToClient` 注册的 handler **只会在客户端执行**（`PayloadRegistrar` 内部按方向分派），
   所以 handler 方法里可以直接引用 `org.bytechen.rottenruins.client.**`。
   —— **但**这个 payload 类本身会被两端类加载；如果 handler 逻辑写在 payload 类的 `static void handle` 里，
   服务端加载 `ManaSyncPayload` 时**不会**加载 `MagicPacketHandlers`（方法体惰性解析），所以安全。
2. 如果仍然不放心（例如 handler 是字段初始化就引用客户端类），把 handler 拆到客户端专用类：

```java
// 服务端永远不加载 ClientPayloadHandlers
public final class ClientPayloadHandlers {
    public static void onMana(ManaSyncPayload p, IPayloadContext ctx) { … }
}
// 注册端：
registrar.playToClient(ManaSyncPayload.TYPE, ManaSyncPayload.STREAM_CODEC, ClientPayloadHandlers::onMana);
```
3. 需要"这段代码只准在客户端跑"的断言时：`ctx.flow() == PacketFlow.CLIENTBOUND`。

### (C) `PacketSyncCapability`（S2C，capability id + NBT）

附件自带同步（[01](01-attachments.md) 1.6）后这个包可以**直接删**。若因协议兼容必须保留：

```java
package org.bytechen.rottenruins.platform.neoforge.infection.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;

public record CapabilitySyncPayload(int entityId, ResourceLocation attachmentId, CompoundTag data)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<CapabilitySyncPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "capability_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CapabilitySyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, CapabilitySyncPayload::entityId,
                    ResourceLocation.STREAM_CODEC, CapabilitySyncPayload::attachmentId,
                    ByteBufCodecs.COMPOUND_TAG, CapabilitySyncPayload::data,
                    CapabilitySyncPayload::new);

    public static void handle(CapabilitySyncPayload payload, IPayloadContext ctx) {
        // 1.20.1: CLIENT_HANDLER 静态字段注入；1.21 直接用客户端专用类
        org.bytechen.rottenruins.client.infection.ClientAttachmentSync
                .apply(payload.entityId(), payload.attachmentId(), payload.data());
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
```

> `ResourceLocation.STREAM_CODEC` 是 1.21 的标准写法（等价于 1.20.1 的 `buf.writeResourceLocation`）。

---

## 2.4 `NetworkHelper` 三件套 + near/tracking 的 1.21.1 形态

```java
package org.bytechen.rottenruins.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** 替代 1.20.1 的 network/NetworkHelper（SimpleChannel 那层壳）。 */
public final class NetworkHelper {

    private NetworkHelper() {}

    /** 发给指定玩家 == 老 sendToPlayer */
    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    /** 发给所有人 == 老 sendToAllClients / sendToALLClient */
    public static void sendToAllClients(CustomPacketPayload payload) {
        PacketDistributor.sendToAllPlayers(payload);
    }

    /** 发给追踪该实体的客户端（不含实体自己）== 老 sendToClient */
    public static void sendToClient(Entity entity, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersTrackingEntity(entity, payload);
    }

    /** 追踪者 + 自己 == 老 sendToTrackingAndSelf（自定义效果 HUD 必须走这个） */
    public static void sendToTrackingAndSelf(Entity entity, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    /** 按坐标投影 == 老 sendToNear（感染转化后实体已 discard 的场合） */
    public static void sendToNear(ServerLevel level, double x, double y, double z, double radius,
                                  CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersNear(level, null, x, y, z, radius, payload);
    }

    /** 发给服务端 == 老 sendToServer */
    public static void sendToServer(CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
    }
}
```

注意 `sendToPlayersNear` 多了 **第二个参数 `@Nullable ServerPlayer excluded`**（1.20.1 的 `TargetPoint` 没有"排除者"）：

```java
// 1.20.1
NETWORK.send(PacketDistributor.NEAR.with(() ->
        new PacketDistributor.TargetPoint(x, y, z, radius, level.dimension())), msg);

// 1.21.1
PacketDistributor.sendToPlayersNear(level, null /*excluded*/, x, y, z, radius, payload);
```

---

## 2.5 wire 格式：`UniversalPacketData` 怎么办

1.20.1 的 `UniversalPacketData<?>` 支持多种类型（NBT / String / int 数组…）。1.21.1 有两条路：

**路 1（推荐，改动最小）**：wire 上只传 NBT。`UniversalPayload(String action, CompoundTag data)` 已在上文给出，
`UniversalPacketData.ofNbt(tag)` 的调用点改成直接传 tag，`UniversalPacketData` 类删除。

**路 2（保留多类型）**：用 `ByteBufCodecs.either` / 自己写 `StreamCodec`：

```java
public enum PayloadKind { NBT, UTF, INT_ARRAY }

public record UniversalPayload(String action, PayloadKind kind, CompoundTag nbt, String utf, int[] ints)
        implements CustomPacketPayload {

    public static final StreamCodec<RegistryFriendlyByteBuf, UniversalPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public UniversalPayload decode(RegistryFriendlyByteBuf buf) {
                    String action = buf.readUtf();
                    PayloadKind kind = PayloadKind.values()[buf.readVarInt()];
                    return switch (kind) {
                        case NBT -> new UniversalPayload(action, kind, buf.readNbt(), "", new int[0]);
                        case UTF -> new UniversalPayload(action, kind, null, buf.readUtf(), new int[0]);
                        case INT_ARRAY -> new UniversalPayload(action, kind, null, "", buf.readVarIntArray());
                    };
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, UniversalPayload p) {
                    buf.writeUtf(p.action());
                    buf.writeVarInt(p.kind().ordinal());
                    switch (p.kind()) {
                        case NBT -> buf.writeNbt(p.nbt());
                        case UTF -> buf.writeUtf(p.utf());
                        case INT_ARRAY -> buf.writeVarIntArray(p.ints());
                    }
                }
            };
    // …type() 省略
}
```

> `RegistryFriendlyByteBuf` 继承 `FriendlyByteBuf`，所以 `readUtf()/readNbt()/writeVarIntArray()` 等
> **全部老方法都还能用**。想少头痛就手写 `StreamCodec`，别硬塞 `composite`。
> 唯一变化：`StreamCodec` 的第一个泛型参数必须是 `RegistryFriendlyByteBuf`（PLAY 阶段框架给的就是它）。

---

## 2.6 `IPayloadContext` 速查（源码逐字）

```java
public interface IPayloadContext {
    ICommonPacketListener listener();
    default Connection connection();
    Player player();                                  // 服务端=发送者 ServerPlayer；客户端=LocalPlayer；CONFIG 阶段抛异常
    default void reply(CustomPacketPayload payload);   // 回给发送方
    default void disconnect(Component reason);
    CompletableFuture<Void> enqueueWork(Runnable task);
    <T> CompletableFuture<T> enqueueWork(Supplier<T> task);
    PacketFlow flow();                                 // SERVERBOUND / CLIENTBOUND
    default ConnectionProtocol protocol();             // PLAY / CONFIGURATION
    default void handle(Packet<?> packet);
    void handle(CustomPacketPayload payload);
    void finishCurrentTask(ConfigurationTask.Type type);
    default ChannelHandlerContext channelHandlerContext();
}
```

1.20.1 → 1.21.1 对照：

| 1.20.1 `NetworkEvent.Context` | 1.21.1 `IPayloadContext` |
| --- | --- |
| `ctx.getSender()` | `ctx.player()`（转 `ServerPlayer` 用 `instanceof`） |
| `ctx.getDirection().getReceptionSide().isClient()` | `ctx.flow() == PacketFlow.CLIENTBOUND` |
| `ctx.enqueueWork(...)` | `ctx.enqueueWork(...)`（同签名，返回值变成了 `CompletableFuture`） |
| `ctx.setPacketHandled(true)` | **删除** |

---

## 2.7 迁移检查清单

- [ ] `NetworkHelper`（两份）里的 `NetworkRegistry.newSimpleChannel` / `SimpleChannel` 字段全部删除
- [ ] `packetId` / `PROTOCOL_VERSION` 常量删除，版本改到 `event.registrar("1")`
- [ ] 每个 `xxxPacket` 类：加 `implements CustomPacketPayload` + `type()` + `TYPE` + `STREAM_CODEC`
- [ ] `encode/decode` 搬进 `STREAM_CODEC`；`handle(Supplier<NetworkEvent.Context>)` 改成 `handle(T, IPayloadContext)`
- [ ] 所有 `NetworkHelper.sendToXxx` 调用点换成 2.4 的壳（或直接 `PacketDistributor`）
- [ ] `DistExecutor` 调用点：改成客户端专用 handler 类（2.3 B）
- [ ] `PacketActionRegistry` 的 ctx 参数换成 `IPayloadContext`
- [ ] `MagicSync` / `SlashNetwork` / `StoryPacketCodec` 等"只调发送方"的类：逻辑不变，只换 API
- [ ] `network/c2s/IKeyframeHandler`、`PacketSyncKeyframe` 之类带自定义回调的：确认回调参数里没有 `NetworkEvent.Context`

---

## 2.8 本节"待编译验证"

1. `registrar.optional().playToClient(...)` 在**只装服务端**的服务器 + 装 mod 的客户端组合下的实际行为（是否仍需在
   `Config`/握手阶段额外处理）。源码里 `optional()` 只改注册表标记，握手逻辑在 `NetworkRegistry`/`NegotiationHandler`。
2. `ByteBufCodecs.STRING_UTF8` 是否有长度上限差异（1.20.1 `buf.readUtf()` 默认 32767；`STRING_UTF8` 上限 32767，一致，但 `writeUtf(String)` 走 `STRING_UTF8` 的编码器）。
3. 协议版本字符串从 `"4"` 改 `"1"` 是**语义重置**：老版本客户端不该连新服务器。若要保留"版本 4"的连续性，
   直接 `event.registrar("4")` 即可（不影响任何编译）。
