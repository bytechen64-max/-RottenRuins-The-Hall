# 04 · 1.21 数据化改动（Holder / DataComponents / ArmorMaterial）

> 一屏关键签名 + 本项目真实调用点。所有签名从 **MC 1.21.1 源码**核验（`%TEMP%\rr-apiref\nf212\net\minecraft\**`）。
> 本节按"改一行能编译"组织，不做概念铺陈。

---

## 4.1 `Holder<Attribute>` + `AttributeModifier`

```java
// 1.20.1：Attribute 是裸对象，modifier 用 UUID
new AttributeModifier(UUID, "name", 4.0D, AttributeModifier.Operation.ADDITION);

// 1.21.1：AttributeModifier 是 record，用 ResourceLocation 当 id
public record AttributeModifier(ResourceLocation id, double amount, AttributeModifier.Operation operation) {}
```

```java
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.bytechen.rottenruins.HallMod;

public static final ResourceLocation MANA_BONUS_ID =
        ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "mana_bonus");

AttributeModifier mod = new AttributeModifier(MANA_BONUS_ID, 10.0D, AttributeModifier.Operation.ADD_VALUE);
```

读取属性时属性是 `Holder<Attribute>`：

```java
// 1.20.1
AttributeInstance inst = player.getAttribute(RegisterAttributes.MAX_MANA.get());
// 1.21.1：getAttribute 收 Holder<Attribute>；DeferredHolder 本身就是 Holder
AttributeInstance inst = player.getAttribute(RegisterAttributes.MAX_MANA);
```

把 modifier 挂到物品上（`ItemAttributeModifiers.builder()`，源码核验）：

```java
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.core.component.DataComponents;

public static final ItemAttributeModifiers WAND_MODIFIERS = ItemAttributeModifiers.builder()
        .add(RegisterAttributes.MAX_MANA,                       // Holder<Attribute>
             new AttributeModifier(MANA_BONUS_ID, 20.0D, AttributeModifier.Operation.ADD_VALUE),
             EquipmentSlotGroup.MAINHAND)
        .build();

// 注册物品时：
public static final DeferredItem<WandItem> WAND = ITEMS.register("wand", () -> new WandItem(
        new Item.Properties()
                .stacksTo(1)
                .component(DataComponents.ATTRIBUTE_MODIFIERS, WAND_MODIFIERS)));
```

或覆写（`Item#getDefaultAttributeModifiers()` 返回值也从 `Multimap` 变成 `ItemAttributeModifiers`）：

```java
@Override
public ItemAttributeModifiers getDefaultAttributeModifiers() {
    return WAND_MODIFIERS;
}
```

- `EquipmentSlotGroup`（1.21 新枚举）取值：`MAINHAND / OFFHAND / HAND / FEET / LEGS / CHEST / HEAD / ARMOR / BODY / ANY`。
- 1.20.1 的 `EquipmentSlot.MAINHAND` 在 `add(...)` 里**不能**直接传，要 `EquipmentSlotGroup.MAINHAND`。
- `EntityAttributeModificationEvent` 加属性的写法不变，只是 `getAttributes(...)` 后拿到的集合元素是 `Holder<Attribute>`。

---

## 4.2 `Holder<MobEffect>` 与 `MobEffectInstance`

`MobEffects.POISON` 等常量现在**就是** `Holder<MobEffect>`（源码核验：`public static final Holder<MobEffect> POISON = …`）。

```java
// 1.20.1
new MobEffectInstance(MobEffects.POISON, 200, 1, false, true);
entity.addEffect(new MobEffectInstance(RegisterEffect.APOPTOSIS.get(), 100, 0));

// 1.21.1：构造器全部收 Holder<MobEffect>（6 个重载，源码逐字）
public MobEffectInstance(Holder<MobEffect> effect);
public MobEffectInstance(Holder<MobEffect> effect, int duration);
public MobEffectInstance(Holder<MobEffect> effect, int duration, int amplifier);
public MobEffectInstance(Holder<MobEffect> effect, int duration, int amplifier, boolean ambient, boolean visible);
public MobEffectInstance(Holder<MobEffect> effect, int duration, int amplifier, boolean ambient, boolean visible, boolean showIcon);

// 所以：
entity.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 1, false, true));
entity.addEffect(new MobEffectInstance(RegisterEffect.APOPTOSIS, 100, 0));   // 注意：DeferredHolder 直接传，去掉 .get()
```

本项目待改点：`EntityBuffUtils`、`ApoptosisEffect`、`AcidAnomalyAdaptationEffect`、`VerdictEffect`、
`CustomEffectBase`（自定义效果系统里凡是 `MobEffectInstance` 构造 + `hasEffect(MobEffects.X)` 的地方）。

```java
// hasEffect / removeEffect 也收 Holder：
if (entity.hasEffect(MobEffects.POISON)) { … }
entity.removeEffect(RegisterEffect.APOPTOSIS);   // 原来 .get()
```

---

## 4.3 Enchantment 变 `Holder`，`Enchantments.X` 变 `ResourceKey`

```java
// 1.20.1
stack.enchant(Enchantments.SHARPNESS, 1);
int lvl = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SHARPNESS, stack);
new EnchantmentPredicate(Enchantments.SILK_TOUCH, MinMaxBounds.Ints.atLeast(1));

// 1.21.1
public static int getItemEnchantmentLevel(Holder<Enchantment> enchantment, ItemStack stack);
public static ItemEnchantments updateEnchantments(ItemStack stack, Consumer<ItemEnchantments.Mutable> updater);
```

`Enchantments.SHARPNESS` 现在是 `ResourceKey<Enchantment>`，**必须先解析成 Holder**：

```java
// 在游戏里（有 level / registryAccess）
Holder<Enchantment> sharpness = level.registryAccess()
        .lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
        .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS);

stack.enchant(sharpness, 1);                                  // 1.21 的 ItemStack#enchant 收 Holder<Enchantment>
int lvl = EnchantmentHelper.getItemEnchantmentLevel(sharpness, stack);
```

datagen 里（`HolderLookup.Provider` 已在手上）：

```java
Holder<Enchantment> silkTouch = registries.lookupOrThrow(Registries.ENCHANTMENT)
        .getOrThrow(Enchantments.SILK_TOUCH);
new EnchantmentPredicate(silkTouch, MinMaxBounds.Ints.atLeast(1));
```

> 本项目 `SlashCombatGameTests` 里的 `stack.enchant(Enchantments.SHARPNESS, 1)` 三处、
> `GlobalLootModifierData` 里的 `EnchantmentPredicate` 一处，都按上面改。
> `WandEnchantments`（自定义附魔注册）在 1.21 需要改为**数据驱动**（`data/<ns>/enchantment/*.json` + Codec），
> 这是本轮最大的一块单点工作量，**另开 wave**。

---

## 4.4 `ArmorMaterial` 是 record；`ArmorItem` 收 `Holder<ArmorMaterial>`

```java
// 源码逐字（MC 1.21.1）
public record ArmorMaterial(
        Map<ArmorItem.Type, Integer> defense,
        int enchantmentValue,
        Holder<SoundEvent> equipSound,
        Supplier<Ingredient> repairIngredient,
        List<ArmorMaterial.Layer> layers,
        float toughness,
        float knockbackResistance
) {}

public ArmorItem(Holder<ArmorMaterial> material, ArmorItem.Type type, Item.Properties properties) {}
public static final class Layer { public Layer(ResourceLocation assetName, String suffix, boolean dyeable); public Layer(ResourceLocation assetName); }
```

改造 `ModArmorMaterial` / `ModArmorItem`：

```java
public final class ModArmorMaterial {

    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(net.minecraft.core.registries.Registries.ARMOR_MATERIAL, HallMod.MODID);

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> DOMERITE =
            ARMOR_MATERIALS.register("domerite", () -> new ArmorMaterial(
                    Map.of(                                     // 顺序无关，用 Map.of 覆盖四种 Type
                            ArmorItem.Type.HELMET, 3,
                            ArmorItem.Type.CHESTPLATE, 8,
                            ArmorItem.Type.LEGGINGS, 6,
                            ArmorItem.Type.BOOTS, 3,
                            ArmorItem.Type.BODY, 11),           // BODY = 狼铠
                    15,
                    net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_IRON,   // 已是 Holder<SoundEvent>
                    () -> Ingredient.of(RegisterItem.DOMERITE_INGOT.get()),
                    List.of(new ArmorMaterial.Layer(
                            ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "domerite"))),
                    2.0F,
                    0.0F));
}

// 物品注册
public static final DeferredItem<ArmorItem> DOMERITE_HELMET = ITEMS.register("domerite_helmet",
        () -> new ArmorItem(ModArmorMaterial.DOMERITE, ArmorItem.Type.HELMET, new Item.Properties().stacksTo(1)));
```

- `ArmorItem.Type` 的枚举值在 1.21 是 `HELMET/CHESTPLATE/LEGGINGS/BOOTS/BODY`（**没有** 1.20.1 的 `ArmorItem.Type.CHESTPLATE` 之外差异；
  注意 `ArmorItem.Type.BODY` 对应 1.20.5+ 的狼铠）。
- `ModArmorItem`（本项目自定义 `ArmorItem` 子类）构造器签名跟着改成 `(Holder<ArmorMaterial>, ArmorItem.Type, Properties)`。
- 盔甲贴图路径不变（`textures/models/armor/<assetName>_layer_1.png`），`Layer(assetName)` 单参构造器会自动取 `_layer_1/_layer_2`。

---

## 4.5 `DataComponents` / `CustomData` 取代 `getOrCreateTag()`

这是本项目**命中最多**的一条（`WandItem`、`SoulDrink`、`SimpleFieldMeterItem`、`VerdictCooldown` 等）。

```java
// 1.20.1
stack.getOrCreateTag().putInt(MANA_TAG, amount);
int v = stack.getOrCreateTag().getInt(MANA_TAG);
int hits = stack.getTag().getInt("count");          // NPE 风险版

// 1.21.1（三种写法，按场景选）
```

### 写法 1：`CustomData`（改动最小，NBT 原样保留）

```java
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;

// 读
CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
int mana = tag.getInt("mana");

// 写（就地更新，源码核验）
CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putInt("mana", amount));

// 整份替换
CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);

// 判定
boolean has = stack.has(DataComponents.CUSTOM_DATA);
```

### 写法 2：自定义 `DataComponentType`（新数据，推荐）

```java
public final class DataComponents2 {

    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(HallMod.MODID);   // 源码核验：有这个静态工厂

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MANA =
            DATA_COMPONENTS.registerComponentType("mana", b -> b
                    .persistent(Codec.INT)                                    // 存档
                    .networkSynchronized(ByteBufCodecs.VAR_INT));             // 同步

    private DataComponents2() {}
}

// 用
int mana = stack.getOrDefault(DataComponents2.MANA, 0);
stack.set(DataComponents2.MANA, amount);
stack.remove(DataComponents2.MANA);
```

`DataComponentType.Builder` 全部方法（源码核验）：`persistent(Codec<T>)`、`networkSynchronized(StreamCodec<? super RegistryFriendlyByteBuf, T>)`、`cacheEncoding()`、`build()`。

### 写法 3：原版已有组件优先

| 需求 | 用现成组件 |
| --- | --- |
| 耐久 | `DataComponents.DAMAGE` / `MAX_DAMAGE` |
| 名称 | `CUSTOM_NAME` / `ITEM_NAME` |
| 附魔 | `ENCHANTMENTS` / `STORED_ENCHANTMENTS` |
| 属性 | `ATTRIBUTE_MODIFIERS` |
| 冷却 | `DataComponents.USE_COOLDOWN`（1.21 新，能替掉本项目 `VerdictCooldown` 的一部分手写逻辑） |

---

## 4.6 `ItemStack` 存盘/读盘：`HolderLookup.Provider` 必须传

```java
// 1.20.1
CompoundTag tag = stack.save(new CompoundTag());
ItemStack s = ItemStack.of(tag);

// 1.21.1（源码核验）
public Tag save(HolderLookup.Provider levelRegistryAccess);
public Tag save(HolderLookup.Provider levelRegistryAccess, Tag outputTag);
public static ItemStack parseOptional(HolderLookup.Provider lookupProvider, CompoundTag tag);   // 空栈给 ItemStack.EMPTY
public static Optional<ItemStack> parse(HolderLookup.Provider lookupProvider, Tag tag);
```

```java
// 在 BlockEntity / Entity 里：直接用已有的 registries
Tag t = stack.save(level.registryAccess());
ItemStack back = ItemStack.parseOptional(level.registryAccess(), (CompoundTag) t);
```

`HolderLookup.Provider` 从哪来：

| 场景 | 取法 |
| --- | --- |
| `Level` / `ServerLevel` | `level.registryAccess()` |
| `BlockEntity` | 保存时传进来的 `HolderLookup.Provider registries`（`saveAdditional(CompoundTag, HolderLookup.Provider)`） |
| datagen | `GatherDataEvent#getLookupProvider()`（`CompletableFuture<HolderLookup.Provider>`） |
| 无上下文（静态工具） | 传参，别去 `Minecraft.getInstance()` 兜底 |

---

## 4.7 `appendHoverText` 签名变了

```java
// 1.20.1
public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag)

// 1.21.1（源码核验）
public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag)
```

```java
@Override
public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
    super.appendHoverText(stack, context, tooltip, flag);
    tooltip.add(MagicTooltips.typeLine(this.magicType));
}
```

需要 `Level` 时：`context.level()`（`Item.TooltipContext` 有 `level()`，`@Nullable`）；只有 registry 时 `Item.TooltipContext.of(registries)`。

本项目待改点：`ICuriosBase#appendHoverText`、`BlockBarTooltip`、`ArmorTooltipSections`、`SimpleFieldMeterItem`、`WandItem`。

---

## 4.8 检查清单

- [ ] `new AttributeModifier(UUID, String, double, Operation)` → `new AttributeModifier(ResourceLocation, double, Operation)`
- [ ] 所有 `addAttributeModifier(...)` 的物品改用 `DataComponents.ATTRIBUTE_MODIFIERS` / 覆写 `getDefaultAttributeModifiers()`
- [ ] `EquipmentSlot` → `EquipmentSlotGroup`（在 `ItemAttributeModifiers.add` 里）
- [ ] `MobEffects.X` 直接当 `Holder<MobEffect>` 用；`RegisterEffect.X.get()` 去掉 `.get()`
- [ ] `Enchantments.X` 一律走 `lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(...)`
- [ ] `stack.getOrCreateTag()` → `CustomData.update/getOrDefault` 或自定义 `DataComponentType`
- [ ] `stack.save(tag)` / `ItemStack.of(tag)` → 带 `HolderLookup.Provider` 的新签名
- [ ] `appendHoverText` 第二参 → `Item.TooltipContext`
- [ ] `WandEnchantments` 附魔注册 → 数据驱动（**另开 wave**）

---

## 4.9 本节"待编译验证"

1. `DeferredRegister.DataComponents#registerComponentType(String, UnaryOperator<DataComponentType.Builder<T>>)` 的**精确方法名**
   （源码只有 `createDataComponents(...)` 工厂已核验；`registerComponentType` 是按 21.1 惯例写的，需编译确认）。
2. `ItemStack#getOrDefault(DataComponentType<T>, T)` 是否在 1.21.1 存在（`DataComponentHolder` 接口提供 `getOrDefault`，语义已确认，名字需编译核对）。
3. `DataComponents.USE_COOLDOWN` 的字段名与 `UseCooldown` 记录结构（1.21 新增，未逐字核验）。
