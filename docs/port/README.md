# Rotten Ruins 1.20.1(Forge) → 1.21.1(NeoForge 21.1) 迁移对照手册

## 1.21.1 构建与开发运行

用 IntelliJ IDEA 打开项目根目录，并选择 Java 21 作为 Gradle JVM。
在该目录运行 `.\gradlew.bat build` 打包。客户端任务在 Gradle 面板的
`Tasks → Mod development → runClient` 下，也可从终端运行 `.\gradlew.bat runClient`。
`.\gradlew.bat tasks --all --offline` 可检查任务是否注册。

工程以 NeoForge 21.1.268 构建。Curios 9.6.1 需要 NeoForge 21.1.265 或更新的
21.1 版本。发布包内含 GeckoLib、Cloth Config 和 CommonMark，运行实例须装 Curios。

本机仓库不可达时，可使用项目 `libs/` 中与 `gradle.properties` 版本匹配的模组 JAR，
并按需指定 NeoForge 镜像。首次解析仍需要联网。

```powershell
.\gradlew.bat build -PrrLocalMods '-PrrNeoForgeReleases=https://mirror.zcswo.cn/neoforge/' '-PrrNeoForgeMojangMeta=https://neoforged.forgecdn.net/mojang-meta'
```

下面是移植时用的 API 对照和历史诊断记录，其中部分本机路径和早期阻塞信息仅供参考。


本目录是**施工图**，不是随笔。判断标准只有一条：照着抄能不能编译。

- 目标环境：`neo_version=21.1.268`（`gradle.properties`），Java 21，Mojang official mappings（NeoForge 1.21.1 运行期就是 official 名，不再有 SRG）。
- 参考源（优先级从高到低）：
  1. **本机 NeoForge 21.1.212 官方 sources jar + Minecraft 1.21.1 反编译源码**（已解包，见下）—— 所有签名以它为准；
  2. 本仓库 `RottenRuins1.20.1forge` 的真实待迁移代码；
  3. 本机 `Spore_1.21.1_neoforge-master`（真实 1.21.1 工程，用于 JEI 19.x / mixins.json / neoforge.mods.toml 旁证）；
  4. 官方文档。凡是文档与源码冲突，**信源码**。
- 标 `待编译验证` 的条目：语义已确认、但精确签名未在 21.1.212 源码里逐字核对（多为第三方 mod 的 1.21.1 分支）。别硬抄，先 `./gradlew.bat compileJava`。

## 本地签名核验环境（复核用）

```
<Spore 工程>\build\moddev\artifacts\
  neoforge-21.1.212-sources.jar      ← NeoForge + Minecraft 全部 .java 源码（6315 个文件）
已解包到（临时目录，可重建）：
  %TEMP%\rr-apiref\nf212\
    net\neoforged\...   net\minecraft\...   META-INF\accesstransformer.cfg
```

任何一条拿不准的签名，直接在这里 `Select-String` 一遍，比查文档快。

## 索引

| 文件 | 覆盖主题 | 本项目用量 | 深度 |
| --- | --- | --- | --- |
| [01-attachments.md](01-attachments.md) | Forge Capability → Data Attachment（AttachmentType / IAttachmentHolder / sync / copyOnDeath） | 极高：感染核心全挂在这上面 | **可照抄**（含逐文件改写） |
| [02-networking.md](02-networking.md) | SimpleChannel → CustomPacketPayload（RegisterPayloadHandlersEvent / StreamCodec / PacketDistributor / IPayloadContext） | 极高：20+ 个包 | **可照抄**（含 3 个真实包逐行改写） |
| [03-registries-events.md](03-registries-events.md) | @Mod 构造器注入 / @EventBusSubscriber / DeferredRegister / RegisterEvent / 事件类包名迁移 | 极高：所有注册类 | **可照抄** |
| [03b-registry-generics.md](03b-registry-generics.md) | **`DeferredHolder` 双泛型 287 处批量回填规则**（R/T 怎么填、三种批量手法、逐注册器查表） | 极高：`overworld.registry` 马上要用 | **可照抄**（含 PowerShell） |
| [04-121-data-migration.md](04-121-data-migration.md) | Holder\<Attribute\> / Holder\<MobEffect\> / Enchantment Holder / ArmorMaterial record / DataComponents / ItemStack.save | 高 | 关键签名齐 |
| [05-datagen.md](05-datagen.md) | GatherDataEvent / RecipeOutput / LootTableProvider / GLM Codec 化 / 标签目录单数化 | 中高：datagen 全套 | 关键签名齐 |
| [06-third-party.md](06-third-party.md) | JEI 19.x（**已核验**）/ Curios 9.x / GeckoLib 4.7-4.8 / Jade | 中 | JEI 可照抄；其余骨架 + `待编译验证` |
| [07-mixin-at.md](07-mixin-at.md) | mixins.json（无 refmap）/ neoforge.mods.toml `[[mixins]]` / AT official 名语法 | 中：24 个 mixin | 配置可照抄；mixin 内容归渲染 wave |
| [08-lessons-and-patterns.md](08-lessons-and-patterns.md) | **增补卷**：测量可信性（三种假数字）/ 已验证的正确形态（伤害链·属性·菜单·注册表性质·附件·Holder·可取消性）/ 脚本改 java 的 5 类事故与三连自检 / 已知设计债 | 全体必读 | 每条带 `文件:行` 或可复现命令 |

## 全局硬替换表（先跑这一遍，再逐个文件精修）

| 1.20.1 | 1.21.1 NeoForge 21.1 | 备注 |
| --- | --- | --- |
| `net.minecraftforge.fml.common.Mod` | `net.neoforged.fml.common.Mod` | 不变的是注解名 |
| `net.minecraftforge.eventbus.api.IEventBus` | `net.neoforged.bus.api.IEventBus` | 包名换了 |
| `net.minecraftforge.eventbus.api.SubscribeEvent` | `net.neoforged.bus.api.SubscribeEvent` | |
| `net.minecraftforge.common.MinecraftForge.EVENT_BUS` | `net.neoforged.neoforge.common.NeoForge.EVENT_BUS` | 游戏总线 |
| `FMLJavaModLoadingContext.get().getModEventBus()` | `@Mod` 构造器注入 `IEventBus modEventBus` | 类被移除 |
| `net.minecraftforge.registries.DeferredRegister` | `net.neoforged.neoforge.registries.DeferredRegister` | 泛型语义未变 |
| `net.minecraftforge.registries.ForgeRegistries.*` | `net.minecraft.core.registries.BuiltInRegistries.*` / `Registries.*` | 例：`ForgeRegistries.ITEMS` → `BuiltInRegistries.ITEM` |
| `net.minecraftforge.registries.ForgeRegistries.Keys.X`（mod 注册表） | `net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.X` | 见 05 的 glom |
| `RegistryObject<T>` | `DeferredHolder<R, T>` / `DeferredItem<T>` / `DeferredBlock<T>` | `.get()` 存在，但类型更细 |
| `net.minecraftforge.eventbus.api.EventPriority` | `net.neoforged.bus.api.EventPriority` | |
| `net.minecraftforge.api.distmarker.Dist` | `net.neoforged.api.distmarker.Dist` | |
| `net.minecraftforge.fml.DistExecutor` | 无直接替代：`IPayloadContext.player()` + 客户端专用类 / `FMLEnvironment.dist` | 见 02 |
| `net.minecraftforge.network.*`（SimpleChannel 全套） | `net.neoforged.neoforge.network.*` | 见 02 |
| `net.minecraftforge.common.capabilities.*` | `net.neoforged.neoforge.capabilities.*` + `net.neoforged.neoforge.attachment.*` | 见 01 |
| `net.minecraftforge.common.loot.IGlobalLootModifier` | **同名同包位置改到** `net.neoforged.neoforge.common.loot.IGlobalLootModifier` | 21.1 **没有**改名成 `GlobalLootModifier`，见 05 |
| `net.minecraftforge.items.*` | `net.neoforged.neoforge.items.*` | |
| `net.minecraftforge.common.ForgeConfigSpec` | `net.neoforged.neoforge.common.ModConfigSpec` | `ConfigHelper` 要改 |
| `net.minecraftforge.data.event.GatherDataEvent` | `net.neoforged.neoforge.data.event.GatherDataEvent` | 见 05 |
| `net.minecraftforge.client.event.*` | `net.neoforged.neoforge.client.event.*` | |
| `net.minecraftforge.fluids.*` | `net.neoforged.neoforge.fluids.*` | |
| `ResourceLocation.fromNamespaceAndPath(ns, path)` | 不变 | 1.20.1 已经这么写了，别退回 `new ResourceLocation(String)` |

## 三条最容易踩的坑（本项目实测风险最高）

1. **`ResourceLocation` 构造器没了**：`new ResourceLocation("a:b")` 在 1.21 已移除，`tryParse` / `fromNamespaceAndPath` / `parse` 三选一。本项目已大量用 `fromNamespaceAndPath`，但仍要扫 `new ResourceLocation(`。
2. **Capability ≠ Attachment 的挂载语义**：`AttachCapabilitiesEvent` 在 1.21 里仍然存在，但本项目的「每实体一份感染/魔法状态」应当走 **Attachment**，因为附件（a）默认值惰性创建、（b）自带 NBT/Codec 序列化、（c）自带 `copyOnDeath` 与 `sync(StreamCodec)`。照 01 的模板改，别在 `AttachCapabilitiesEvent` 里手工建 provider。
3. **注册顺序/注册入口没变，但 `DeferredRegister.create` 的第一个参数类型变了**：现在要传 `ResourceKey<? extends Registry<T>>`（例如 `Registries.ITEM`），不是 `Registry<T>` 之外的 `ResourceLocation`。`DeferredRegister.create(BuiltInRegistries.ITEM, MODID)` 依然能编译（有 `create(Registry<T>, String)` 重载），但推荐用 `Registries.X` 常量。

## 待编译验证清单（汇总，逐项也在各文件末尾）

- **01**：`AttachmentType.serializable(...)` + `.sync(StreamCodec)` 组合语义；`Entity#syncData` 对玩家自身是否发送。
- **04**：`DeferredRegister.DataComponents#registerComponentType(...)` 精确方法名；`ItemStack#getOrDefault(...)` 方法名；`DataComponents.USE_COOLDOWN` 结构。
- **05**：GLM 的 `MapCodec` 写 JSON 的调用；GLM 的 JSON 目录；`ItemTagsProvider` 1.21 构造器参数顺序。
- **06**：Curios 9.x 的 `ICurioItem`/`ICurio`、`getCuriosInventory` 返回类型、`getAttributeModifiers` 的 UUID 参数、`curios/slots` 数据包格式；
  GeckoLib 4.7+ 的 `createGeoRenderer` 与 `GeoArmorRenderer` provider；Jade 是否仍需 `@WailaPlugin`、`addRecipeCatalyst` 首参类型。
- **07**：无 refmap 时 `minVersion` 是否仍必需；mixin 真验收必须靠 `runClient`（编译通过 ≠ mixin 生效）。

> **环境注意**：本机 `web_fetch` 不可用（`raw.githubusercontent.com` DNS 失败、`docs.neoforged.net` fetch failed），
> `maven.neoforged.net` 亦超时。全部签名改从本机 `neoforge-21.1.212-sources.jar` 核验，未见源码的一律标 `待编译验证`。
- `gradle.properties` 里 `parchment_minecraft_version=1.21.11`（应为 `1.21.1`）+ `parchment_mappings_version=2025.12.21-nightly-SNAPSHOT`：这是 1.21.11 的 parchment 组合，1.21.1 工程用它会解析失败或参数名错乱。**不属于本 agent 写作用域，已报给 lead。**

---

作者：apiref（迁移对照手册 agent）。写作用域仅 `docs/port/`，未改动任何 java / build.gradle。
