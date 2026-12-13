# 03b · `DeferredHolder` 双泛型批量回填规则（287 处单泛型）

> 给下一个改 `overworld.registry` 的 agent 用。
> 症状：`DeferredHolder<Item>`（1 个泛型）在 21.1 直接编译失败 —— 它的声明是
> `public class DeferredHolder<R, T extends R> implements Holder<R>, Supplier<T>`，**天生两个泛型**。
>
> 目标：把 287 处 `DeferredHolder<X>` 机械改成 `DeferredHolder<R, T>`，且**不引入行为改动**。
> 全程只动类型声明里的尖括号，不动 `register(...)` 的 lambda，不动 `.get()` 调用点。

---

## 3b.1 一条规则定死

> **R = `DeferredRegister<T>` 的 T（注册表元素类型）；T = 传给 `register(name, supplier)` 的 supplier 实际返回类型。**

两者关系：`T extends R`。

```java
DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);

// supplier 返回 WandItem（WandItem extends Item）
public static final DeferredHolder<Item, WandItem> WAND = ITEMS.register("wand", () -> new WandItem(...));
//                              ↑R=Item  ↑T=WandItem
```

`.get()` 的返回类型 = T。**这就是回填时唯一的判断依据**：
看这个常量后面被当成什么用，就填什么 T；拿不准就填 T = R（永远合法、永远够用）。

---

## 3b.2 按注册器选形态（先做这一步，能消掉一大半）

四类注册方式，对应四种声明形态：

| 注册方式（1.21.1） | 常量声明形态 | 说明 |
| --- | --- | --- |
| `DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID)` + `ITEMS.register(...)` | `DeferredItem<X>` | **单泛型！** 不要写 `DeferredHolder` |
| `DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID)` + `BLOCKS.register(...)` | `DeferredBlock<X>` | 同上 |
| `DeferredRegister<T> R = DeferredRegister.create(Registries.X, MODID)` + `R.register(...)` | `DeferredHolder<T, X>` | 双泛型 |
| `DeferredHolder` 作方法参数/返回值 | `DeferredHolder<T, ? extends T>` 或直接用 `Holder<T>` | 见 3b.5 |

`DeferredItem<T extends Item> extends DeferredHolder<Item, T>`，
`DeferredBlock<T extends Block> extends DeferredHolder<Block, T>` —— 所以走 `.Items`/`.Blocks` 时
**本来就只需要一个泛型**，这 287 处里凡是 Item/Block 的，改完是"变短"不是"变长"。

---

## 3b.3 本项目逐注册器的 R（直接查表）

| 注册器 | R | 本项目典型 T | 回填示例 |
| --- | --- | --- | --- |
| `DeferredRegister<Item>` | `Item` | `Item` / `BlockItem` / `WandItem` / `ArmorItem` | `DeferredHolder<Item, WandItem>` |
| `DeferredRegister<Block>` | `Block` | `Block` / `SpreadBlock` / `HallBaseBlock` | `DeferredHolder<Block, SpreadBlock>` |
| `DeferredRegister<BlockEntityType<?>>` | `BlockEntityType<?>` | `BlockEntityType<DeathCoreBlockEntity>` | `DeferredHolder<BlockEntityType<?>, BlockEntityType<DeathCoreBlockEntity>>` |
| `DeferredRegister<EntityType<?>>` | `EntityType<?>` | `EntityType<PursuerEntity>` | `DeferredHolder<EntityType<?>, EntityType<PursuerEntity>>` |
| `DeferredRegister<MobEffect>` | `MobEffect` | `ApoptosisEffect` / `CustomEffectBase` | `DeferredHolder<MobEffect, ApoptosisEffect>` |
| `DeferredRegister<Attribute>` | `Attribute` | `RangedAttribute` | `DeferredHolder<Attribute, RangedAttribute>` |
| `DeferredRegister<SoundEvent>` | `SoundEvent` | `SoundEvent` | `DeferredHolder<SoundEvent, SoundEvent>` |
| `DeferredRegister<ParticleType<?>>` | `ParticleType<?>` | `SimpleParticleType` | `DeferredHolder<ParticleType<?>, SimpleParticleType>` |
| `DeferredRegister<MenuType<?>>` | `MenuType<?>` | `MenuType<PotentialCraftingMenu>` | `DeferredHolder<MenuType<?>, MenuType<PotentialCraftingMenu>>` |
| `DeferredRegister<RecipeType<?>>` | `RecipeType<?>` | `RecipeType<PotentialCraftingRecipe>` | `DeferredHolder<RecipeType<?>, RecipeType<PotentialCraftingRecipe>>` |
| `DeferredRegister<RecipeSerializer<?>>` | `RecipeSerializer<?>` | `PotentcialCraftingRecipeSerializer` | `DeferredHolder<RecipeSerializer<?>, PotentcialCraftingRecipeSerializer>` |
| `DeferredRegister<Feature<?>>` | `Feature<?>` | `HallTreeFeature` | `DeferredHolder<Feature<?>, HallTreeFeature>` |
| `DeferredRegister<CreativeModeTab>` | `CreativeModeTab` | `CreativeModeTab` | `DeferredHolder<CreativeModeTab, CreativeModeTab>` |
| `DeferredRegister<Codec<? extends IGlobalLootModifier>>` | `Codec<? extends IGlobalLootModifier>` | `Codec<VoidShardLootModifier>` | `DeferredHolder<Codec<? extends IGlobalLootModifier>, Codec<VoidShardLootModifier>>` |
| `DeferredRegister<Codec<? extends BiomeModifier>>` | `Codec<? extends BiomeModifier>` | — | 同上形状 |
| `DeferredRegister<AttachmentType<?>>` | `AttachmentType<?>` | `AttachmentType<KillCountAttachment>` | `DeferredHolder<AttachmentType<?>, AttachmentType<KillCountAttachment>>` |

> **带 `<?>` 的 R 是重灾区**：`DeferredRegister<BlockEntityType<?>>` 注册出来必须是
> `DeferredHolder<BlockEntityType<?>, BlockEntityType<X>>`。写成
> `DeferredHolder<BlockEntityType<X>, BlockEntityType<X>>` 也能编译（R 允许窄化），
> 但**声明类型不一致会导致后续把整批常量当 `Holder<BlockEntityType<?>>` 用时出现通配符冲突**。
> 统一按"照抄注册器泛型"最省事。

---

## 3b.4 三种批量回填手法（按文件规模选）

### 手法 A：机械替换（Item/Block，改完更短）

```powershell
# 前提：该文件已经改用 DeferredRegister.Items / .Blocks
# DeferredHolder<Item> -> DeferredItem<Item> …
Get-ChildItem -Recurse -Filter *.java src\main\java\org\bytechen\rottenruins\overworld\registry |
ForEach-Object {
    $p = $_.FullName; $t = Get-Content $p -Raw
    $t = $t -replace 'DeferredHolder<Item>',        'DeferredItem<Item>'
    $t = $t -replace 'DeferredHolder<Block>',       'DeferredBlock<Block>'
    $t = $t -replace 'DeferredHolder<BlockItem>',   'DeferredItem<BlockItem>'
    $t = $t -replace 'DeferredHolder<(WandItem|ArmorItem|SwordItem|PickaxeItem|AxeItem|ShovelItem|HoeItem|BoomerangItem)>', 'DeferredItem<$1>'
    Set-Content $p $t -NoNewline
}
```
（先用 `git diff --stat` 看命中数，确认没有误伤方法签名里的泛型。）

### 手法 B：按 `register(...)` 推导（手工，最稳）

对每个常量，看同一行/上一行的 `XXX.register("name", () -> new YyyItem(...))`，把 `DeferredHolder<Z>` 改成：

```java
DeferredHolder<Z, YyyItem>          // 若 supplier 是 new YyyItem(...)
DeferredHolder<Z, Z>                // 若 supplier 是简单 new Block(props) / Items.X 之类
DeferredHolder<Z, ? extends Z>      // 只在"把这个常量当字段传给别人"时才用
```

批量 grep 出所有待改行（按本仓实际情况取目录）：

```powershell
Select-String -Path (Get-ChildItem -Recurse -Filter *.java src\main\java).FullName `
             -Pattern 'DeferredHolder<[^,>]+>\s+\w+\s*=' |
  ForEach-Object { "$($_.Filename):$($_.LineNumber): $($_.Line.Trim())" }
```
把这份清单按 3b.3 的表逐条填 R，T 取 `register` 的 `new` 类型。

### 手法 C：一刀切 T = R（最快，代价是丢具体类型）

把所有 `DeferredHolder<X>` 直接改成 `DeferredHolder<X, X>`：

- **优点**：100% 能编译，`.get()` 返回 `X`，绝大多数用法（`.get().asItem()`、`Holder<X>` 传参）都不受影响。
- **代价**：`DeferredItem`/`DeferredBlock` 的 `.toStack()`、`DeferredHolder<Item, WandItem>.get()` 的特有方法没了。
  本项目里 `RegisterItem.WAND.get()` 若被当 `WandItem` 用（非常可能，`WandItem` 有 `cast`/`mana` 方法），
  一刀切会引出"cannot find symbol"的第二轮修复。
- **建议**：Item/Block 走手法 A，其余（`BlockEntityType<?>`、`EntityType<?>`、`MobEffect`、`Attribute`、
  `Codec<...>`、`MenuType<?>`）走手法 C 一刀切 `DeferredHolder<X, X>`，因为它们的 `X` 已足够精确。

---

## 3b.5 方法签名里的 `DeferredHolder`（别一律写死泛型）

1.20.1 常见写法：

```java
private static void register(RegistryObject<? extends Item> item) { … }   // 老
```

1.21.1 三种替代，按"你到底要什么"选：

```java
// (1) 只要 Holder（绝大多数：加属性、挂效果、做 Holder<X> 参数）
private static void register(Holder<? extends Item> item) { … }
//     DeferredItem<X> / DeferredHolder<Item, X> 都能传进来

// (2) 只要 Supplier / 值
private static void register(Supplier<? extends Item> item) { … }

// (3) 真要 DeferredHolder 类型（要 getId()/getKey() 时）
private static void register(DeferredHolder<? extends Item, ?> item) { … }
```

> `DeferredHolder` 同时实现 `Holder<R>` 与 `Supplier<T>`，所以**优先用 `Holder<R>`**：
> 语义最宽、泛型最不容易打架。本项目 `MagicAttributeProvider`、`HallDifficultyAttributes`
> 这类"遍历注册表取属性"的地方直接收 `Holder<Attribute>`。

---

## 3b.6 回填后的三条自检

```powershell
# 在本仓库的根目录运行
./gradlew.bat compileJava --offline --console=plain        # 编译（离线，依赖已在本机缓存时可行）
```

- [ ] `Select-String -Pattern 'DeferredHolder<\w+>'` 命中数 = 0（单泛型清零）
- [ ] `Select-String -Pattern 'RegistryObject'` 命中数 = 0
- [ ] `Select-String -Pattern 'ForgeRegistries'` 命中数 = 0
- [ ] 报 `incompatible types: X cannot be converted to Holder<Y>` 的地方，**改的是调用点（用 `Holder` 收），不是常量声明**

---

## 3b.7 本节"待编译验证"

- 手法 C 一刀切后若出现 `type argument X is not within bounds of type-variable R`
  （例如 `DeferredHolder<ParticleType<?>, SimpleParticleType>` 写成 `<SimpleParticleType, SimpleParticleType>` 会因
  `SimpleParticleType implements ParticleType<SimpleParticleType>` 而**通过**，但 `R` 的语义被窄化），
  按 3b.3 的表改回"照抄注册器泛型"即可。
- 上述 PowerShell 片段只做字符串替换，**不做语法校验**；跑完必须 `git diff` 逐文件看一遍（尤其确认没改到
  `Holder<Item>` 这类无关泛型）。
