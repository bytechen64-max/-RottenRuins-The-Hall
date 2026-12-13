# 03 · 事件与注册机制（@Mod / DeferredRegister / 事件总线）

> 适用文件（1.20.1 侧）：
> `HallMod.java`、`overworld/registry/*.java`（RegisterBlock / RegisterItem / RegisterEffect / RegisterParticles /
> RegisterBlockEntities / RegisterFeature / RegisterAttributes / RegisterTab / SourceMenus / SoundEventRegistry /
> EntityTypeRegistry / WandEnchants…）、`platform/forge/**` 下所有 `@Mod.EventBusSubscriber`、`event/impl/*`。
>
> 已核验：`@Mod`、`@EventBusSubscriber` 的注解元素用 `javap` 从 FML loader 4.0.43 读的（NeoForge 21.1 系列捆绑版本）。

---

## 3.1 `@Mod` 主类：`FMLJavaModLoadingContext` 已删除

1.20.1：

```java
@Mod(HallMod.MODID)
public class HallMod {
    public static final String MODID = "rotten_ruins";
    public static final Logger LOGGER = LogUtils.getLogger();

    public HallMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();  // ← 1.21 没有这个类
        RegisterItem.ITEMS.register(modEventBus);
        modEventBus.addListener(this::commonSetup);
        MinecraftForge.EVENT_BUS.register(this);
    }
}
```

1.21.1（构造器注入；`IEventBus` 与可选 `ModContainer` 由 FML 直接喂）：

```java
package org.bytechen.rottenruins;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(HallMod.MODID)
public class HallMod {

    public static final String MODID = "rotten_ruins";
    public static final Logger LOGGER = LogUtils.getLogger();

    /**
     * 1.21.1 的注入点：FML 会把 mod 事件总线当第一个参数传进来。
     * 第二个参数 ModContainer 可选（要读 mod 元数据 / 该 mod 专属配置时才需要）。
     */
    public HallMod(IEventBus modEventBus, ModContainer modContainer) {
        // ── 注册：签名与 1.20.1 一样，还是 register(IEventBus) ──
        RegisterTab.CREATIVE_MODE_TABS.register(modEventBus);
        RegisterBlock.BLOCKS.register(modEventBus);
        RegisterItem.ITEMS.register(modEventBus);
        WandEnchantments.ENCHANTMENTS.register(modEventBus);
        RegisterEffect.EFFECTS.register(modEventBus);
        SoundEventRegistry.SOUND_EVENTS.register(modEventBus);
        EntityTypeRegistry.ENTITY_TYPES.register(modEventBus);
        RegisterParticles.PARTICLE_TYPES.register(modEventBus);
        RegisterBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        SourceMenus.MENUS.register(modEventBus);
        RegisterFeature.FEATURES.register(modEventBus);
        RegisterAttributes.ATTRIBUTES.register(modEventBus);
        RegisterLootModifiers.SERIALIZERS.register(modEventBus);
        Attachments.ATTACHMENT_TYPES.register(modEventBus);   // 见 01

        // ── 生命周期钩子 ──
        modEventBus.addListener(this::commonSetup);

        // ── 游戏总线（原 MinecraftForge.EVENT_BUS）──
        NeoForge.EVENT_BUS.register(this);

        // ── 侧判：FMLEnvironment 没变，但 Dist 的包名变了 ──
        if (FMLEnvironment.dist.isClient()) {            // net.neoforged.fml.loading.FMLEnvironment
            org.bytechen.rottenruins.client.HallClient.init(modEventBus);
        }
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        // net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent（包名从 minecraftforge 换到 neoforged）
        event.enqueueWork(SplendidingSpawnPlacements::register);
        event.enqueueWork(RotAdvancementTriggers::registerAll);
        NetworkHelper.register();          // 1.21 里网络注册改 @EventBusSubscriber（见 02），这里是遗留调用
        ConfigHelper.registry();
        HallDifficulty.registerAll();
        UlceratedConversionRules.register();
        LOGGER.info("Hall common setup complete");
    }
}
```

要点：

- `@Mod` 的元素只有两个（javap 核验）：`String value()`、`Dist[] dist()`。
  `@Mod(HallMod.MODID)` 继续可用；`@Mod(value = MODID, dist = Dist.CLIENT)` 表示**只在客户端加载**（专用服务端不加载这个类）。
- **不要**再写 `MinecraftForge.EVENT_BUS.register(this)`；也不要在构造器里 `FMLJavaModLoadingContext.get()`。
- `modContainer` 用不到就别写第二个参数（FML 两种都支持）。

---

## 3.2 `@EventBusSubscriber`：`modid` + `bus`（元素名 javap 核验）

```java
public @interface net.neoforged.fml.common.EventBusSubscriber {
    Dist[] value();      // 默认 {Dist.CLIENT, Dist.DEDICATED_SERVER}
    String modid();      // 默认 ""（= 自动推断，不推荐留空）
    Bus    bus();        // 默认 Bus.GAME
}
public enum Bus { GAME, MOD }
```

| 1.20.1 | 1.21.1 |
| --- | --- |
| `@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.MOD)` | `@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD)` |
| `@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.FORGE)` | `bus = EventBusSubscriber.Bus.GAME`（**FORGE 改名 GAME**） |
| `@Mod.EventBusSubscriber(value = Dist.CLIENT, modid = MODID)` | 同名保留（`value` 是 `Dist[]`，单个自动装箱） |
| 类是 `Mod.EventBusSubscriber` 内部注解 | 顶层注解 `net.neoforged.fml.common.EventBusSubscriber` |

完整改写样例（本项目 `datagen/DataGenEvent.java` 的对应物）：

```java
package org.bytechen.rottenruins.datagen;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import org.bytechen.rottenruins.HallMod;

@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class DataGenEvent {

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        // 见 05-datagen.md 的完整改写
    }

    private DataGenEvent() {}
}
```

游戏总线（原 `Bus.FORGE`）的事件订阅样例：

```java
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class HallGameEvents {
    @SubscribeEvent
    public static void onLivingHurt(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) { … }
}
```

> `SubscribeEvent` 也换了包：`net.neoforged.bus.api.SubscribeEvent`（1.20.1 是 `net.minecraftforge.eventbus.api.SubscribeEvent`）。

---

## 3.3 `DeferredRegister`：本项目用到的每一条注册入口

1.20.1 的写法统一是 `DeferredRegister.create(ForgeRegistries.X, MODID)`，1.21.1 换成 `Registries.X`（`ResourceKey<Registry<T>>`）。
逐条对照（左边是 1.20.1 本项目真实出现的 registry，右边可直接抄）：

```java
// ── 物品 / 方块 ──
// 1.20.1: DeferredRegister.create(ForgeRegistries.ITEMS, MODID)
public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HallMod.MODID);

// 1.20.1: DeferredRegister.create(ForgeRegistries.BLOCKS, MODID)
public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HallMod.MODID);

// 也可以走通用 API（与 1.20.1 形状最像）：
public static final DeferredRegister<Block> BLOCKS_GENERIC =
        DeferredRegister.create(net.minecraft.core.registries.Registries.BLOCK, HallMod.MODID);
```

全量对照表：

| 1.20.1 `ForgeRegistries.*` | 1.21.1 第一个参数 | 本项目用它的类 |
| --- | --- | --- |
| `ForgeRegistries.ITEMS` | `Registries.ITEM` 或 `DeferredRegister.createItems(MODID)` | `RegisterItem` |
| `ForgeRegistries.BLOCKS` | `Registries.BLOCK` 或 `DeferredRegister.createBlocks(MODID)` | `RegisterBlock` |
| `ForgeRegistries.BLOCK_ENTITY_TYPES` | `Registries.BLOCK_ENTITY_TYPE` | `RegisterBlockEntities` |
| `ForgeRegistries.ENTITY_TYPES` | `Registries.ENTITY_TYPE` | `EntityTypeRegistry`、`CorruptionEntityTypes` |
| `ForgeRegistries.MOB_EFFECTS` | `Registries.MOB_EFFECT` | `RegisterEffect` |
| `ForgeRegistries.SOUND_EVENTS` | `Registries.SOUND_EVENT` | `SoundEventRegistry` |
| `ForgeRegistries.PARTICLE_TYPES` | `Registries.PARTICLE_TYPE` | `RegisterParticles` |
| `ForgeRegistries.MENU_TYPES` | `Registries.MENU` | `SourceMenus` |
| `ForgeRegistries.FEATURES` | `Registries.FEATURE` | `RegisterFeature` |
| `ForgeRegistries.RECIPE_TYPES` | `Registries.RECIPE_TYPE` | `PotentiialCraftingRecipes` |
| `ForgeRegistries.RECIPE_SERIALIZERS` | `Registries.RECIPE_SERIALIZER` | `WandRecipes`、`PotentcialCraftingRecipes` |
| `ForgeRegistries.ATTRIBUTES` | `Registries.ATTRIBUTE` | `RegisterAttributes`、`MagicAttributeProvider` |
| `ForgeRegistries.ENCHANTMENTS` | `Registries.ENCHANTMENT`（注意：附魔现在是 **data-driven 注册表**，见 04） | `WandEnchantments` |
| `ForgeRegistries.CREATIVE_MODE_TABS` | `Registries.CREATIVE_MODE_TAB` | `RegisterTab` |
| `ForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS` | `NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS` | `HallMod.BIOME_MODIFIER_SERIALIZERS`、`SurrealWorldgen` |
| `ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS` | `NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS` | `RegisterLootModifiers`（见 05） |
| （Forge 无） | `NeoForgeRegistries.Keys.ATTACHMENT_TYPES` | 新增（见 01） |

注册类改造样例（`RegisterAttributes` 片段）：

```java
package org.bytechen.rottenruins.overworld.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.bytechen.rottenruins.HallMod;

public final class RegisterAttributes {

    public static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(Registries.ATTRIBUTE, HallMod.MODID);

    /** 注意泛型：DeferredHolder<注册表元素类型 R, 实际类型 T>；这里 R = T = Attribute。 */
    public static final DeferredHolder<Attribute, Attribute> MAX_MANA =
            ATTRIBUTES.register("max_mana", () -> new RangedAttribute(
                    "attribute.rotten_ruins.max_mana", 100.0D, 0.0D, 10_000.0D).setSyncable(true));

    private RegisterAttributes() {}
}
```

---

## 3.4 `DeferredHolder` / `DeferredItem` / `DeferredBlock`：`.get()` 的返回类型差异

`RegistryObject<T>` 已不存在。源码核验（21.1.212）：

```java
public class DeferredHolder<R, T extends R> implements Holder<R>, Supplier<T> {
    public T value();
    public T get();                       // 等价 value()
    public Optional<T> asOptional();
    public ResourceLocation getId();
    public ResourceKey<R> getKey();
    public boolean isBound();
    public boolean is(ResourceLocation id);
    public boolean is(TagKey<R> tag);
    …
}

public class DeferredItem<T extends Item> extends DeferredHolder<Item, T> implements ItemLike {
    public ItemStack toStack();
    public ItemStack toStack(int count);
    public Item asItem();
}

public class DeferredBlock<T extends Block> extends DeferredHolder<Block, T> implements ItemLike {
    public ItemStack toStack();
    public ItemStack toStack(int count);
    public Item asItem();
}
```

因此下面这些 1.20.1 代码**语义完全不变**，只是类型声明变了：

```java
// 1.20.1
public static final RegistryObject<Item> WAND = ITEMS.register("wand", () -> new WandItem(...));
Item item = RegisterItem.WAND.get();

// 1.21.1（createItems 返回 DeferredRegister.Items，register 直接给 DeferredItem）
public static final DeferredItem<WandItem> WAND = ITEMS.register("wand", () -> new WandItem(new Item.Properties()));
WandItem item = RegisterItem.WAND.get();          // ← 泛型保留，不再需要强转/取 .asItem()
ItemStack stack = RegisterItem.WAND.toStack();    // ← 新增便利方法

// 方块
public static final DeferredBlock<Block> HALL_LOG = BLOCKS.register("hall_log", () -> new Block(props));
Block block = RegisterBlock.HALL_LOG.get();
Item asItem = RegisterBlock.HALL_LOG.get().asItem();   // 与 1.20.1 相同
```

三个坑：

1. **`DeferredHolder` 同时是 `Holder<R>`**。所以能直接当 `Holder<Item>`/`Holder<Attribute>`/`Holder<MobEffect>` 用
   （1.21 大量 API 要 `Holder<X>`，见 04）。这是 1.21 迁移里最省事的一点：
   `player.getAttribute(RegisterAttributes.MAX_MANA)` 直接编译通过。
2. **`get()` 在注册完成前会抛 NPE**。1.20.1 的 `RegistryObject#get()` 也这样，但 1.21 更多地方会踩到
   （例如静态块里、`AttachmentIds.bind(...)` 里）。用 `isBound()` 判，或把这些逻辑挪到 `FMLCommonSetupEvent`。
3. 泛型别写太窄：`DeferredRegister<Item>` 注册 `WandItem` 得到 `DeferredHolder<Item, WandItem>`；
   若你声明成 `DeferredHolder<Item, Item>`，就拿不到 `WandItem` 的特有方法。

---

## 3.5 `RegisterEvent`：需要手写注册时

```java
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ManualRegistry {

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        // 单条
        event.register(Registries.ATTRIBUTE,
                ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "temp_attr"),
                () -> new RangedAttribute("attribute.rotten_ruins.temp", 0, 0, 100));

        // 批量
        event.register(Registries.ITEM, helper -> {
            helper.register(ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "x"), () -> new Item(new Item.Properties()));
        });
    }

    private ManualRegistry() {}
}
```

`RegisterEvent` 的公开 API（源码核验）：`<T> void register(ResourceKey<? extends Registry<T>>, ResourceLocation, Supplier<T>)`、
`<T> void register(ResourceKey<? extends Registry<T>>, Consumer<RegisterHelper<T>>)`、`getRegistryKey()`、`getRegistry()`、`getRegistry(ResourceKey<T>)`。

> 本项目**不需要**它：`DeferredRegister` 全部够用。列在这里是为了 `LootModifier` / `AttachmentType` 这类
> "注册表在 `NeoForgeRegistries` 而不是 `Registries`"的场合有退路。

---

## 3.6 `FMLCommonSetupEvent` 与其它生命周期事件

包路径统一从 `net.minecraftforge.fml.event.lifecycle.*` → `net.neoforged.fml.event.lifecycle.*`：

| 事件 | 1.21.1 全名 | 本项目的用途 |
| --- | --- | --- |
| `FMLCommonSetupEvent` | `net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent` | `NetworkHelper.register()`、`SplendidingSpawnPlacements`、`RotAdvancementTriggers`、`ConfigHelper.registry()`、`HallDifficulty.registerAll()`、`UlceratedConversionRules.register()` |
| `FMLClientSetupEvent` | `net.neoforged.fml.event.lifecycle.FMLClientSetupEvent` | 客户端注册（菜单界面、渲染） |
| `FMLLoadCompleteEvent` | 同名新包 | 少用 |
| `RegisterClientCommandsEvent` | `net.neoforged.neoforge.client.event.RegisterClientCommandsEvent` | `MarkdownClientCommands` |
| `RegisterKeyMappingsEvent` | `net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent` | 轮盘按键 |
| `RegisterGuiLayersEvent` | `net.neoforged.neoforge.client.event.RegisterGuiLayersEvent` | HUD（法力条、异常适应） |
| `EntityAttributeModificationEvent` | `net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent` | 把自定义属性挂到玩家（`RegisterAttributes` 末尾那段） |

`enqueueWork` 仍存在且仍然必要（commonSetup 是并行的）：

```java
private void commonSetup(final FMLCommonSetupEvent event) {
    event.enqueueWork(() -> {
        SplendidingSpawnPlacements.register();   // 改 SpawnPlacements 静态表 -> 必须主线程
        RotAdvancementTriggers.registerAll();    // 改 CriteriaTriggers 静态表
    });
}
```

---

## 3.7 游戏总线事件类的包名迁移（本项目用到的）

| 1.20.1 | 1.21.1 |
| --- | --- |
| `net.minecraftforge.event.entity.living.LivingHurtEvent` | `net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre` / `.Post`（**注意拆分**） |
| `net.minecraftforge.event.entity.living.LivingDeathEvent` | `net.neoforged.neoforge.event.entity.living.LivingDeathEvent`（同名新包） |
| `net.minecraftforge.event.TickEvent.PlayerTickEvent` | `net.neoforged.neoforge.event.tick.PlayerTickEvent`（**升为顶层类**，`.Pre`/`.Post` 内部类） |
| `net.minecraftforge.event.TickEvent.LevelTickEvent` | `net.neoforged.neoforge.event.tick.LevelTickEvent` |
| `net.minecraftforge.event.entity.player.PlayerEvent.Clone` | `net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone` |
| `net.minecraftforge.event.AttachCapabilitiesEvent` | `net.neoforged.neoforge.event.AttachCapabilitiesEvent`（仍在，但本项目按 01 改附件后不需要） |
| `net.minecraftforge.event.AddReloadListenerEvent` | `net.neoforged.neoforge.event.AddReloadListenerEvent` |
| `net.minecraftforge.client.event.RenderGuiOverlayEvent` | `net.neoforged.neoforge.client.event.RenderGuiLayerEvent` |

> `TickEvent` 的拆分是 1.21 的**行为级**改动：`TickEvent.PlayerTickEvent` 的 `phase` 字段不存在了，
> 需要的事件类型直接选 `PlayerTickEvent.Pre` / `PlayerTickEvent.Post`。
> 本项目 `HealthTickHandler`、`MagicSync.tick`、`HallSpreadEventHandler` 都会踩到。

---

## 3.8 侧专用入口（原 `@Mod.EventBusSubscriber(value = Dist.CLIENT, ...)`）

```java
// 只在客户端注册（专用服务端不会加载这个类）
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) { … }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) { … }
}
```

`Dist` 的包名：`net.neoforged.api.distmarker.Dist`（`net.minecraftforge.api.distmarker.Dist` 已不存在）。

---

## 3.9 迁移检查清单

- [ ] `HallMod` 构造器：删 `FMLJavaModLoadingContext`，改注入 `(IEventBus modEventBus)` 或 `(IEventBus, ModContainer)`
- [ ] `@Mod.EventBusSubscriber` → `@EventBusSubscriber`（顶层注解），`Bus.FORGE` → `Bus.GAME`
- [ ] 所有 `net.minecraftforge.eventbus.api.*` → `net.neoforged.bus.api.*`
- [ ] `MinecraftForge.EVENT_BUS` → `NeoForge.EVENT_BUS`
- [ ] `ForgeRegistries.X` → `Registries.X` / `BuiltInRegistries.X`（用表 3.3 逐条对）
- [ ] `ForgeRegistries.Keys.X`（mod 注册表）→ `NeoForgeRegistries.Keys.X`
- [ ] `RegistryObject<T>` → `DeferredHolder<R, T>` / `DeferredItem<T>` / `DeferredBlock<T>`
- [ ] `TickEvent.PlayerTickEvent` → `PlayerTickEvent.Pre/Post`（`event.phase` 编译报错就是这里）
- [ ] `LivingHurtEvent` → `LivingDamageEvent.Pre/Post`
- [ ] `net.minecraftforge.api.distmarker.Dist` → `net.neoforged.api.distmarker.Dist`

---

## 3.10 本节"待编译验证"

1. `FMLJavaModLoadingContext` 是否真的在 21.1.268 里彻底移除（`javap` 只在 loader 4.0.43 里查到 `Mod`/`EventBusSubscriber`；
   `FMLJavaModLoadingContext` 在 `net.neoforged.fml.javafmlmod` 包，loader jar 里已无该类 → 判为移除）。
2. `@Mod` 构造器同时注入 `IEventBus` 与 `ModContainer` 的**参数顺序**：FML 按类型注入，不按位置；但推荐
   `(IEventBus, ModContainer)`。
3. `RegisterGuiLayersEvent` 的精确类名与注册方法（1.21 新增，未在本项目 1.20.1 代码里出现，等渲染 wave 再核）。
