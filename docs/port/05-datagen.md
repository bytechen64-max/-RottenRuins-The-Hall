# 05 · 数据生成（GatherDataEvent / RecipeOutput / LootTableProvider / GLM）

> 紧凑版：只给"改哪一行 + 新签名"。签名核验来源：MC 1.21.1 + NeoForge 21.1.212 源码。
> 本项目对应文件：`datagen/DataGenEvent.java` + `datagen/gen/**`。

---

## 5.1 `GatherDataEvent` 入口

```java
// 1.20.1
import net.minecraftforge.data.event.GatherDataEvent;
@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.MOD)
public static void gatherData(GatherDataEvent event) {
    var efh = event.getExistingFileHelper();
    PackOutput out = event.getGenerator().getPackOutput();
    var lp = event.getLookupProvider();          // CompletableFuture<HolderLookup.Provider>
    event.getGenerator().addProvider(event.includeClient(), new BlockStateData(out, efh));
}

// 1.21.1（源码核验：net.neoforged.neoforge.data.event.GatherDataEvent）
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class DataGenEvent {
    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        var efh = event.getExistingFileHelper();
        PackOutput out = event.getGenerator().getPackOutput();
        var lp = event.getLookupProvider();
        event.getGenerator().addProvider(event.includeClient(), new BlockStateData(out, HallMod.MODID, efh));
        event.getGenerator().addProvider(event.includeServer(), new RecipeProviderData(out, lp));
    }
    private DataGenEvent() {}
}
```

`GatherDataEvent` 全部 getter（源码核验）：`getModContainer()`、`getResourceManager(PackType)`、`getInputs()`、`getMods()`、
`getGenerator()`、`getExistingFileHelper()`、`getLookupProvider()`、`includeServer()/includeClient()/includeDev()/includeReports()`、`validate()`。

**模型/blockstate 生成器构造器多了 modid**（源码核验）：

```java
// 1.20.1
new BlockStateData(out, efh)
// 1.21.1
public BlockStateProvider(PackOutput output, String modid, ExistingFileHelper exFileHelper)
new BlockStateData(out, HallMod.MODID, efh)
```

`ItemModelProvider`、`BlockTagsProvider`、`ItemTagsProvider`、`LangProvider`、`SoundDefinitionsProvider` 同类改动（构造器补 modid / 补 `CompletableFuture<HolderLookup.Provider>`）。**逐个按 IDE 报错修，规律是"补 lookups + 补 modid"。**

---

## 5.2 `RecipeProvider`

```java
// 1.20.1
public class RecipeProviderData extends RecipeProvider {
    public RecipeProviderData(PackOutput output) { super(output); }
    @Override protected void buildRecipes(Consumer<FinishedRecipe> consumer) { … }
    // .save(consumer) / .save(consumer, "rotten_ruins:x")
}

// 1.21.1（源码核验）
public RecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries);
protected void buildRecipes(RecipeOutput recipeOutput);            // 单参版本仍在
protected void buildRecipes(RecipeOutput p_recipeOutput, HolderLookup.Provider holderLookup);  // 双参版本，需要 lookup 时覆写这个

public interface RecipeOutput {                                     // net.minecraft.data.recipes.RecipeOutput
    default void accept(ResourceLocation location, Recipe<?> recipe, @Nullable AdvancementHolder advancement);
}

// RecipeBuilder#save 的三个重载（源码核验）
void save(RecipeOutput recipeOutput, ResourceLocation id);
default void save(RecipeOutput recipeOutput);                       // id 由结果物品推导
default void save(RecipeOutput recipeOutput, String id);            // 字符串 id，本项目大量使用，可直接保留
```

改法（本项目 `RecipeProviderData`）：

```java
public class RecipeProviderData extends RecipeProvider {
    public RecipeProviderData(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {          // Consumer<FinishedRecipe> -> RecipeOutput
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, RegisterBlock.SOURCE_WIRE.get())
                .define('S', RegisterItem.SOURCE_CHARGE_SAND.get())
                .pattern(" S ").pattern("S S").pattern(" S ")
                .unlockedBy("has_source_charge_sand", has(RegisterItem.SOURCE_CHARGE_SAND.get()))
                .save(output);

        // 自定义 id：字符串重载还在
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, RegisterItem.DOMERITE_AXE.get())
                …
                .save(output, "rotten_ruins:domerite_axe_left");

        // 原 1.20.1 用 new ResourceLocation(...) 当 id 的地方：
        .save(output, ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "dragon_egg"));

        // 特殊配方
        SpecialRecipeBuilder.special(WandRecipes.WAND_CRAFTING.get()).save(output, HallMod.MODID + ":wand_fire");
    }
}
```

批量机械替换（本项目 60+ 个 `.save(consumer…)`）：

```powershell
$f='src\main\java\org\bytechen\rottenruins\datagen\gen\RecipeProviderData.java'
(Get-Content $f -Raw) -replace 'Consumer<FinishedRecipe>','RecipeOutput' `
                      -replace '\.save\(consumer','.save(output' -replace '\.save\(recipeOutput','.save(output' |
  Set-Content $f -NoNewline
```
（先把方法参数名 `consumer` 统一改成 `output`，再替换，比逐个改省事。）

---

## 5.3 `LootTableProvider`

```java
// 1.20.1
new LootTableProvider(out, Set.of(), List.of(new LootTableProvider.SubProviderEntry(X::new, LootContextParamSets.BLOCK)))

// 1.21.1（源码核验，4 参）
public LootTableProvider(
        PackOutput output,
        Set<ResourceKey<LootTable>> requiredTables,                      // ← 从 Set<ResourceLocation> 变 ResourceKey
        List<LootTableProvider.SubProviderEntry> subProviders,
        CompletableFuture<HolderLookup.Provider> registries);
```

```java
public class LootTableData extends LootTableProvider {
    public LootTableData(PackOutput out, CompletableFuture<HolderLookup.Provider> registries) {
        super(out, Set.of(), List.of(
                new SubProviderEntry(HallBlockLoot::new, LootContextParamSets.BLOCK),
                new SubProviderEntry(HallEntityLoot::new, LootContextParamSets.ENTITY)),
                registries);
    }
}
```

`SubProviderEntry` 不变：

```java
public static record SubProviderEntry(Function<HolderLookup.Provider, LootTableSubProvider> provider,
                                      LootContextParamSet paramSet) {}
```

---

## 5.4 `IGlobalLootModifier`（**没有**改名，只是 Codec 化了）

> ⚠ 任务描述里的"1.21.1 把 `IGlobalLootModifier` 改名成 `GlobalLootModifier`"**不成立**。
> 21.1.212 源码里接口仍叫 `net.neoforged.neoforge.common.loot.IGlobalLootModifier`（只是包名从 `minecraftforge` 换到 `neoforged.neoforge`）。
> 真正的变化是 **`codec()` 的返回类型从 `Codec<...>` 变成 `MapCodec<? extends IGlobalLootModifier>`**，
> 且**注册表的元素类型变成 `MapCodec<...>`**。

```java
// 源码逐字
public interface IGlobalLootModifier {
    ObjectArrayList<ItemStack> apply(ObjectArrayList<ItemStack> generatedLoot, LootContext context);
    MapCodec<? extends IGlobalLootModifier> codec();          // ← 注意 MapCodec
}

public abstract class LootModifier implements IGlobalLootModifier {
    protected final LootItemCondition[] conditions;
    protected static <T extends LootModifier> Products.P1<RecordCodecBuilder.Mu<T>, LootItemCondition[]> codecStart(RecordCodecBuilder.Instance<T> instance);
    protected LootModifier(LootItemCondition[] conditionsIn);
    public final ObjectArrayList<ItemStack> apply(ObjectArrayList<ItemStack> generatedLoot, LootContext context);  // final，别覆写
    protected abstract ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context);
}
```

本项目 `VoidShardLootModifier` 的改写（逐行）：

```java
// 1.20.1
public final class VoidShardLootModifier extends LootModifier {
    public static final Codec<VoidShardLootModifier> CODEC = RecordCodecBuilder.create(
            instance -> codecStart(instance).apply(instance, VoidShardLootModifier::new));
    @Override protected @NotNull ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) { … }
    @Override public Codec<? extends IGlobalLootModifier> codec() { return CODEC; }
}

// 1.21.1
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

public final class VoidShardLootModifier extends LootModifier {
    public static final MapCodec<VoidShardLootModifier> CODEC = RecordCodecBuilder.mapCodec(   // create -> mapCodec
            instance -> codecStart(instance).apply(instance, VoidShardLootModifier::new));

    public VoidShardLootModifier(LootItemCondition[] conditions) { super(conditions); }

    @Override
    protected @NotNull ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        generatedLoot.add(new ItemStack(RegisterItem.VOID_SHARD.get()));
        return generatedLoot;
    }

    @Override public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
```

注册（`RegisterLootModifiers`）：

```java
// 1.20.1
public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> SERIALIZERS =
        DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, HallMod.MODID);
public static final RegistryObject<Codec<VoidShardLootModifier>> VOID_SHARD =
        SERIALIZERS.register("void_shard", () -> VoidShardLootModifier.CODEC);

// 1.21.1
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> SERIALIZERS =
        DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, HallMod.MODID);

public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<VoidShardLootModifier>> VOID_SHARD =
        SERIALIZERS.register("void_shard", () -> VoidShardLootModifier.CODEC);
```

datagen 侧（`GlobalLootModifierData`）生成 JSON 时把 `codec` 字段名保持 `"type": "rotten_ruins:void_shard"`，
用 `MapCodec` 编码（`DataResult` 的处理与 1.20.1 相同：`codec.encodeStart(ops, modifier)`；1.21 需要 `JsonOps.INSTANCE` + `registries`）。

---

## 5.5 标签目录在 1.21 变成**单数**

`data/<ns>/tags/items/` → `data/<ns>/tags/item/`；`blocks` → `block`；`entity_types` → `entity_type`。
datagen 出来的路径会自动正确（vanilla provider 用注册表名当目录），但**手写 json 必须手动搬**。本项目现存：

| 1.20.1 路径 | 1.21.1 路径 |
| --- | --- |
| `data/rotten_ruins/tags/items/*.json` | `data/rotten_ruins/tags/item/*.json` |
| `data/curios/tags/items/*.json` | `data/curios/tags/item/*.json`（Curios 9.x 保持 `curios` 命名空间） |
| `data/forge/tags/entity_types/*.json` | `data/c/tags/entity_type/*.json`（**命名空间 `forge` → `c`**） |

```powershell
# 只搬目录，不改内容
git mv src/main/resources/data/rotten_ruins/tags/items src/main/resources/data/rotten_ruins/tags/item
git mv src/main/resources/data/curios/tags/items       src/main/resources/data/curios/tags/item
```

---

## 5.6 检查清单

- [ ] `GatherDataEvent` 换包 + `@EventBusSubscriber` 顶层注解
- [ ] 各 Provider 构造器补 `CompletableFuture<HolderLookup.Provider>` / `String modid`
- [ ] `Consumer<FinishedRecipe>` → `RecipeOutput`（全 `datagen/gen/**`）
- [ ] `new ResourceLocation(...)` 在 datagen 里清零
- [ ] `LootTableProvider` 4 参构造 + `Set<ResourceKey<LootTable>>`
- [ ] GLM：`Codec` → `MapCodec`，`RecordCodecBuilder.create` → `mapCodec`，注册表元素类型 `MapCodec<...>`
- [ ] GLM 的 `IGlobalLootModifier` 只换包名（`net.neoforged.neoforge.common.loot`）
- [ ] 标签目录 `items/blocks/entity_types` → 单数；`forge:` 命名空间 → `c:`
- [ ] `build.gradle` 的 `data` run 参数 `--all --output src/generated/resources/` 保持（已正确）

---

## 5.7 本节"待编译验证"

1. `MapCodec` 在 datagen 里编码进 JSON 的正确调用（`codec.encodeStart(JsonOps.INSTANCE, modifier)` 需要 `ConditionalOps` 包装时另说）。
2. GLM 的 JSON 路径：1.21.1 是否仍为 `data/<ns>/loot_modifiers/xxx.json` + `data/neoforge/loot_modifiers/global_loot_modifiers.json`（生成端用 NeoForge 的 `LootModifierManager` 辅助类最稳）。
3. `ItemTagsProvider` 的 1.21.1 构造器参数顺序（`PackOutput, CompletableFuture<HolderLookup.Provider>, CompletableFuture<TagLookup<Block>>, ...`）—— 以 IDE 签名提示为准。
