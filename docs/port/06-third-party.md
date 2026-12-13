# 06 · 第三方 API（Curios / GeckoLib / JEI / Jade）

> 本节是**骨架级**：给出 1.21.1 入口形状 + 已知签名 + 逐个标注可信度。
> **没有** 21.1 版第三方源码可核验（本机只有 1.20.1 的 Curios 5.14.1），凡标 `待编译验证` 的以 IDE 补全为准。
> 唯一有真实 1.21.1 旁证的是 **JEI 19.x**（本机 `Spore_1.21.1_neoforge-master` 用了 19.25.0.323，签名从它的源码抄的）。

---

## 6.1 JEI 19.x（**已核验**，可直接抄）

依赖（`build.gradle`，与 Spore 工程一致）：

```groovy
def jei_version = "19.25.0.323"
compileOnly "mezz.jei:jei-${minecraft_version}-common-api:${jei_version}"
compileOnly "mezz.jei:jei-${minecraft_version}-neoforge-api:${jei_version}"
runtimeOnly "mezz.jei:jei-${minecraft_version}-neoforge:${jei_version}"
```

插件入口（1.20.1 与 1.21.1 同形，只确认泛型）：

```java
package org.bytechen.rottenruins.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.bytechen.rottenruins.HallMod;

@JeiPlugin
public class RottenRuinsJeiPlugin implements IModPlugin {

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "jei_plugin");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(
                new PotentialCraftingJeiCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null) return;
        // 1.21：getAllRecipesFor 返回 List<RecipeHolder<T>>，JEI 19 的 addRecipes 要 List<T>（取 .value()）
        registration.addRecipes(PotentialCraftingJeiCategory.TYPE,
                level.getRecipeManager()
                        .getAllRecipesFor(org.bytechen.rottenruins.overworld.registry.PotentcialCraftingRecipes.TYPE.get())
                        .stream().map(RecipeHolder::value).toList());
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addRecipeClickArea(
                org.bytechen.rottenruins.client.screen.PotentialCraftingScreen.class, 88, 62, 20, 20,
                PotentialCraftingJeiCategory.TYPE);
    }
}
```

分类（`IRecipeCategory<T>` 的 `T` 是**配方类型本身**，不是 `RecipeHolder`）：

```java
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public class PotentialCraftingJeiCategory implements IRecipeCategory<PotentialCraftingRecipe> {

    public static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "potential_crafting");
    public static final RecipeType<PotentialCraftingRecipe> TYPE =
            new RecipeType<>(UID, PotentialCraftingRecipe.class);

    private final IDrawable background;
    private final IDrawable icon;

    public PotentialCraftingJeiCategory(IGuiHelper helper) {
        this.background = helper.createDrawable(TEXTURE, 0, 0, 176, 82);   // 或 drawableBuilder(...).build()
        this.icon = helper.createDrawableItemStack(new ItemStack(RegisterBlock.POTENTIAL_CRAFTING_TABLE.get()));
    }

    @Override public RecipeType<PotentialCraftingRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("block.rotten_ruins.potential_crafting_table"); }
    @Override public int getWidth() { return this.background.getWidth(); }
    @Override public int getHeight() { return this.background.getHeight(); }
    @Override public IDrawable getIcon() { return this.icon; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, PotentialCraftingRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 26, 17)
               .addIngredients(recipe.getIngredients().get(0));
        builder.addSlot(RecipeIngredientRole.OUTPUT, 134, 35)
               .addItemStack(recipe.getResultItem(null));   // ← 1.21：getResultItem(@Nullable HolderLookup.Provider)
    }
}
```

1.20.1 → 1.21.1 差异（JEI 19）：

| 1.20.1（JEI 15） | 1.21.1（JEI 19） |
| --- | --- |
| `IRecipeCategory<T>` 里 `T` = `Recipe`，注册时传 `RecipeHolder` | `T` = 配方类型本身；`registration.addRecipes(TYPE, List<T>)` |
| `recipe.getResultItem()` | `recipe.getResultItem(@Nullable HolderLookup.Provider)` — 传 `null` 也行 |
| `helper.createDrawableIngredient(VanillaTypes.ITEM_STACK, stack)` | 仍可用（Spore 里就是这么写的） |
| `addRecipeCatalyst(ItemStack, RecipeType...)` | `IRecipeCatalystRegistration#addRecipeCatalyst(ItemStackLike, RecipeType<?>...)`（**待编译验证**首参是否为 `ItemStackLike`） |
| `recipe.getIngredients()` | 不变（`List<Ingredient>`） |

> JEI 一键填充功能（本项目 `PotentialCraftFillPacket`）：改的只是网络层（见 02），JEI 侧仍是
> `IRecipeSlotBuilder#addRichTooltipCallback` / `IGlobalGuiHandler` 那套，**不要**跟着 1.21 改 API。

---

## 6.2 Curios 9.x（**已用 javap 实测**：9.6.1+1.21.1；⚠ 行仍需编译确认）

`javap -cp libs/curios-neoforge-9.6.1+1.21.1.jar` 实测结论（**三个"待核对点"有两个已有答案**）：

| 待核对点 | 实测结果 |
| --- | --- |
| `ICurioItem` 是否还存在 | **仍在**：`public interface top.theillusivec4.curios.api.type.capability.ICurioItem`，且带 `defaultInstance` 字段与一套 default 方法（`curioTick` / `onEquip` / `canEquip` …）→ 本项目 `ICuriosBase implements ICurioItem` 的形态**可以保留**，只需改 import |
| `getAttributeModifiers` 签名 | **两版并存**：`Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(SlotContext, UUID)` **和** `(SlotContext, ResourceLocation)` → 1.21 可用 `ResourceLocation` 版（与 `AttributeModifier(ResourceLocation, …)` 一致） |
| `CuriosApi.getCuriosInventory` 返回类型 | **`Optional<ICuriosItemHandler>`**（不是 `LazyOptional`）→ `.resolve()` 不再需要，直接 `.map(...)` / `.orElse(...)` |

仍未核（保持 `待编译验证`）：`curios/slots` 数据包格式、`ICurio` 与 `ICurioItem` 的关系（是否二选一）。

现状（1.20.1，Curios 5.14.1，本机 jar 可查）：`ICurioItem` + `SlotContext` + `CuriosApi.getCuriosInventory(entity)`。

1.21.1 需要核对的三个点：

1. **`ICurioItem` 是否还存在**。Curios 9 起转向 `ICurio`（capability 化）+ `CuriosApi.registerCurio(...)`。
   若 `ICurioItem` 还在，`ICuriosBase` 只需改包名；若不在，按下面的骨架改。
2. **`CuriosApi.getCuriosInventory` 的返回类型**（1.20.1 是 `LazyOptional<ICuriosItemHandler>`，1.21 无 `LazyOptional`，
   大概率变成 `Optional` / 直接返回值）。
3. **槽位数据包路径**：1.20.1 用 `data/<ns>/curios/entities/*.json`（本项目已有），1.21.1 的 slots 定义方式 ⚠。

骨架（先按"最小改动"写，编译报错再按括号里的备选改）：

```java
package org.bytechen.rottenruins.content.magic.curios;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
// ⚠ 1.21.1：以下两个 import 的包/类名以 IDE 为准
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;   // 若已移除 → 改 ICurio

public abstract class ICuriosBase extends Item implements ICurioItem {   // 备选：implements ICurio

    private final MagicType magicType;

    public ICuriosBase(MagicType type) { this(new Properties().stacksTo(1), type); }
    public ICuriosBase(Properties properties, MagicType type) { super(properties); this.magicType = type; }

    // 生命周期钩子名 1.20.1 = curioTick / onEquip / onUnequip / canEquip（1.21.1 若改名，IDE 会直接标红）
    @Override public void curioTick(SlotContext context, ItemStack stack) { onWornTick(context, stack); }
    @Override public void onEquip(SlotContext context, ItemStack newStack, ItemStack previousStack) { onWorn(context, newStack); }
    @Override public void onUnequip(SlotContext context, ItemStack newStack, ItemStack previousStack) { onRemoved(context, newStack); }
    @Override public boolean canEquip(SlotContext context, ItemStack stack) { return true; }

    protected void onWornTick(SlotContext ctx, ItemStack stack) {}
    protected void onWorn(SlotContext ctx, ItemStack stack) {}
    protected void onRemoved(SlotContext ctx, ItemStack stack) {}

    public MagicType getMagicType() { return magicType; }

    public static boolean isSchoolEquipped(Player player, MagicType type) {
        if (player == null) return false;
        // ⚠ 1.21.1：getCuriosInventory 返回值类型变了 —— 可能是 Optional<ICuriosItemHandler> 或直接 handler
        return CuriosApi.getCuriosInventory(player)
                .map(handler -> !handler.findCurios(
                        stack -> stack.getItem() instanceof ICuriosBase c && c.getMagicType() == type).isEmpty())
                .orElse(false);
    }
}
```

属性修饰器通道（Curios 的 `getAttributeModifiers`）在 1.21 也要跟着改成 `Holder<Attribute>` + 新 `AttributeModifier`：

```java
// 1.20.1
@Override
public Multimap<Attribute, AttributeModifier> getAttributeModifiers(SlotContext slotContext, UUID uuid, ItemStack stack)

// 1.21.1（⚠ 首个泛型变 Holder<Attribute>，AttributeModifier 的 id 用 ResourceLocation）
@Override
public Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(
        SlotContext slotContext, ItemStack stack) {                    // ⚠ 是否还有 UUID 参数，编译确认
    return ImmutableMultimap.of(RegisterAttributes.MAX_MANA,
            new AttributeModifier(MANA_ID, 10.0D, AttributeModifier.Operation.ADD_VALUE));
}
```

数据包（1.20.1 已存在，1.21.1 只需确认路径）：

```json
// data/rotten_ruins/curios/entities/player.json（1.20.1 写法）
{ "entities": ["player"], "slots": ["charm", "ring", "necklace", "belt"] }
// data/curios/tags/item/charm.json（目录 items -> item，见 05.5）
{ "replace": false, "values": ["rotten_ruins:fire_charm"] }
```

> 换了 Curios 大版本后，**槽位 JSON 的 `replace`/`values` 结构**是最容易静默失效的地方：
> 编译能过、进游戏饰品栏是空的。第一轮实机验收必须专门检查一次饰品栏。

---

## 6.3 GeckoLib 4.7/4.8（**已用 javap 实测**：4.8.4+1.21.1）

`javap -cp libs/geckolib-neoforge-1.21.1-4.8.4.jar` 实测结论（**推翻本节旧稿的三条"待编译验证"**）：

| 旧稿说法 | 实测 |
| --- | --- |
| `GeoItem#createGeoRenderer(...)` 存在、只是参数变了 | **`GeoItem` 上根本没有 `createGeoRenderer`**。`GeoItem` 是 `extends SingletonGeoAnimatable` 的接口，方法只有：`registerSyncedAnimatable`(static)、`getId`(static)、`getOrAssignId`(static)、`getTick(Object)`(default)、`isPerspectiveAware`(default)、`animatableCacheOverride`(default) |
| 渲染器注册搬到 `RegisterRenderers`/`RegisterClientExtensionsEvent` | 未核（本次只 javap 了 `GeoItem` / `DefaultedItemGeoModel`） |
| `GeoArmorRenderer` 的 provider 接口改名 | 未核 |

`GeoAnimatable` 的两个抽象方法（必须实现，实测）：
```java
void registerControllers(software.bernie.geckolib.animation.AnimatableManager$ControllerRegistrar);
software.bernie.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache();
```

`DefaultedItemGeoModel` 实测：
```java
public class DefaultedItemGeoModel<T extends GeoAnimatable> extends DefaultedGeoModel<T> {
    public DefaultedItemGeoModel(ResourceLocation assetSubpath);   // 单参
}
```

> 结论：**渲染钩子到底挂在哪，必须再 javap 一次真实类**（候选：`GeoRenderProvider`、`GeoItemRenderer`、`RegisterRenderers`）。
> 上次凭"印象"推测 `createGeoRenderer` 存在，结果方法压根不在 `GeoItem` 上 —— 这正是 §6.4 开头那条教训的第二个实例。

1.20.1（本项目现状）：`GeoItem` / `GeoEntity` / `GeoAnimatable` + `createGeoRenderer(...)` + `DefaultedItemGeoModel`。

骨架：

```java
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

public class BaseGlowingGeoItem extends Item implements GeoItem {

    private final AnimatableInstanceCache cache =
            software.bernie.geckolib.util.GeckoLibUtil.createInstanceCache(this);

    public BaseGlowingGeoItem(Properties properties) { super(properties); }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) { }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return this.cache; }
}
```

客户端渲染注册（1.21 走客户端 mod 总线事件，而不是 1.20 的 `ItemBlockRenderTypes` / `BakedModel` 补丁）：

```java
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientRenderers {
    @SubscribeEvent
    public static void onRegisterRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        // 实体渲染器（GeckoLib 4.x 的 GeoEntityRenderer 注册形状与 1.20 相同）
        event.registerEntityRenderer(EntityTypeRegistry.PURSUER.get(), PursuerRenderer::new);
    }
}
```

> GeckoLib 的物品/护甲渲染 provider 这一段，**建议单独开一个 wave**：本项目 `GeoItemRenderManager`、`IAutoRenderableItem`、
> `IGeoLayerProvider`、`CrimsonVowBackplateRig` 都深度耦合了 1.20 的渲染即插即用点（`ItemRendererMixin`、`BakedGeoModel`），
> 属于"渲染 wave"的核心，不走机械改名。

---

## 6.4 Jade 1.21.1（**已用 javap 实测**，版本 15.10.6+neoforge）

> ⚠ **本节曾在 2026-12-08 之前写成"客户端入口是 `register(IWailaClientRegistration)`"，那是错的。**
> netcore 按旧手册改，实测报错、改回；随后用 `javap` 对 `libs/jade-15.10.6+neoforge.jar` 实测确认如下。
> **手册本身是错误源，这是最贵的一类错误**（后面所有人都照着错）。

`javap -cp libs/jade-15.10.6+neoforge.jar snownee.jade.api.IWailaPlugin` 的真实输出：

```java
public interface snownee.jade.api.IWailaPlugin {
  public default void register(snownee.jade.api.IWailaCommonRegistration);       // ← 服务端/公共数据
  public default void registerClient(snownee.jade.api.IWailaClientRegistration); // ← 客户端入口，名字带 Client
}
```

**两个入口不同名**：公共侧 `register(...)`、客户端侧 `registerClient(...)`。写成同名会直接编译失败。

1.20.1 结构（本项目 `compat/jade/JadePlugin.java`）：`IWailaPlugin` + `@WailaPlugin` + 注册
`IBlockComponentProvider` / `IEntityComponentProvider`。

1.21.1 正确形态：

```java
public class JadePlugin implements snownee.jade.api.IWailaPlugin {   // 包名 snownee.jade.api 未变
    @Override
    public void registerClient(snownee.jade.api.IWailaClientRegistration registration) {   // ← registerClient
        registration.registerBlockComponent(HallMachineComponent.INSTANCE, SourceMachineBlock.class);
    }
    @Override
    public void register(snownee.jade.api.IWailaCommonRegistration registration) {          // ← register
        registration.registerBlockDataProvider(HallMachineComponent.INSTANCE, SourceMachineBlockEntity.class);
    }

    static final class HallMachineComponent implements snownee.jade.api.IBlockComponentProvider {
        static final HallMachineComponent INSTANCE = new HallMachineComponent();
        @Override public void appendTooltip(snownee.jade.api.ITooltip tooltip,
                                            snownee.jade.api.BlockAccessor accessor,
                                            snownee.jade.api.IPluginConfig config) {
            tooltip.add(net.minecraft.network.chat.Component.literal("…"));
        }
        @Override public net.minecraft.resources.ResourceLocation getUid() { return UID; }
    }
}
```

**版本相关**：以上结论由 `15.10.6+neoforge` 的 `javap` 实测得出。
**换任何 Jade 版本都必须重核一遍**：

```powershell
javap -cp libs/jade-<version>.jar snownee.jade.api.IWailaPlugin
```

仍未核（保持 `待编译验证`）：
- `ITooltip#add(Component)` 是否存在（本次只核了 `IWailaPlugin`）；
- `IPluginConfig#getBoolean(ResourceLocation)`；
- `@WailaPlugin` 注解是否仍需。


---

## 6.5 检查清单

- [ ] JEI：`IRecipeCategory<T>` 的 T 换成配方类型；`registration.addRecipes(TYPE, List<T>)`；`getResultItem(null)`
- [ ] JEI：`jei-neoforge-api`（不再是 `jei-forge-api`）
- [ ] Curios：`ICurioItem` vs `ICurio`、`getCuriosInventory` 返回类型、`getAttributeModifiers` 的 `Holder<Attribute>`
- [ ] Curios：`data/**/curios/**` 与 `data/curios/tags/item/*` 路径/结构核验
- [ ] GeckoLib：`createGeoRenderer` 与护甲 provider（**渲染 wave**）
- [ ] Jade：`IWailaPlugin#register(IWailaClientRegistration)` 是否仍需 `@WailaPlugin` 注解
- [ ] 所有第三方 `javax.annotation.Nullable` → `org.jetbrains.annotations.Nullable`（1.20.1 已经这样就不用改）
