package org.bytechen.rottenruins.content.armor;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.bytechen.rottenruins.HallMod;

/**
 * 本模组的盔甲材质。
 *
 * <p>1.21 里 {@link ArmorMaterial} 已从 interface 变成 <b>record</b>：
 * {@code (Map<ArmorItem.Type,Integer> defense, int enchantmentValue, Holder<SoundEvent> equipSound,
 * Supplier<Ingredient> repairIngredient, List<ArmorMaterial.Layer> layers, float toughness,
 * float knockbackResistance)}。所以不能再写 {@code implements ArmorMaterial} 覆写方法，
 * 改为「构造 record 实例 + 用 {@link Holder#direct} 包一层」给 {@link ArmorItem} 用。</p>
 *
 * <p>护甲/耐久照抄原版：粗制活体 = 下界合金，如梦 = 钻石。
 * <b>贴图路径保持不变</b>：{@code ArmorMaterial.Layer(ResourceLocation)} 解析出的正是
 * {@code <ns>:textures/models/armor/<path>_layer_1.png} / {@code _layer_2.png}，
 * 与 1.20.1 用 {@code "rotten_ruins:crude_living"} 拼出来的路径逐字节一致。</p>
 */
public final class ModArmorMaterial {

    /**
     * 盔甲材质注册表（NeoForge 21.1）。
     *
     * <p><b>为什么这里可以走代码注册</b>（与 1.21 附魔相反）：nf212 里
     * {@code BuiltInRegistries.ARMOR_MATERIAL = registerSimple(Registries.ARMOR_MATERIAL, ArmorMaterials::bootstrap)}
     * 是<b>普通内置注册表</b>，且 {@code RegistryDataLoader.WORLDGEN_REGISTRIES} 里没有它 ——
     * 不是 data-pack registry，代码注册真实生效（附魔是 data-pack，所以那边只能走 JSON）。</p>
     *
     * <p><b>⚠️ 必须由主类挂上总线</b>：{@code ModArmorMaterial.ARMOR_MATERIALS.register(modEventBus)}
     * 要写在 {@code HallMod} 构造器里，否则 DeferredHolder 永不绑定、运行期取不到材质。</p>
     */
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(BuiltInRegistries.ARMOR_MATERIAL, HallMod.MODID);


    /** record 里没有 name / 耐久倍率，靠侧表按实例找回（armor 材质是单例常量，安全）。 */
    private static final Map<ArmorMaterial, String> SHORT_NAMES = new IdentityHashMap<>();
    private static final Map<ArmorMaterial, Integer> DURABILITY_MULTIPLIERS = new IdentityHashMap<>();

    /** 下界合金数值。 */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> CRUDE_LIVING = build(
            "crude_living", 37, new int[]{3, 6, 8, 3}, 3.0F, 0.1F, 15,
            SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(Items.NETHERITE_INGOT));

    /** 钻石数值。 */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> DREAMLIKE = build(
            "dreamlike", 33, new int[]{3, 6, 8, 3}, 2.0F, 0.0F, 10,
            SoundEvents.ARMOR_EQUIP_DIAMOND, () -> Ingredient.of(Items.DIAMOND));

    private ModArmorMaterial() {}

    private static DeferredHolder<ArmorMaterial, ArmorMaterial> build(String name, int durabilityMultiplier, int[] defense,
                                               float toughness, float knockbackResistance, int enchantmentValue,
                                               Holder<SoundEvent> equipSound, Supplier<Ingredient> repairIngredient) {
        String shortName = name.toLowerCase(Locale.ROOT);
        Map<ArmorItem.Type, Integer> byType = Map.of(
                ArmorItem.Type.BOOTS, defense[0],
                ArmorItem.Type.LEGGINGS, defense[1],
                ArmorItem.Type.CHESTPLATE, defense[2],
                ArmorItem.Type.HELMET, defense[3]);
        ArmorMaterial material = new ArmorMaterial(byType, enchantmentValue, equipSound, repairIngredient,
                List.of(new ArmorMaterial.Layer(
                        ResourceLocation.fromNamespaceAndPath(HallMod.MODID, shortName))),
                toughness, knockbackResistance);
        SHORT_NAMES.put(material, shortName);
        DURABILITY_MULTIPLIERS.put(material, durabilityMultiplier);
        // 先建 record 实例再交给注册表：保证 SHORT_NAMES / DURABILITY_MULTIPLIERS 这两张 IdentityHashMap
        // 在类初始化时就填好（且与注册进去的是同一个实例），不依赖注册时机。
        return ARMOR_MATERIALS.register(shortName, () -> material);
    }

    /** 不含命名空间的纯材质名，供翻译键 / 修饰器 id 使用。 */
    public static String shortName(ArmorMaterial material) {
        return SHORT_NAMES.getOrDefault(material, "unknown");
    }

    public static String shortName(Holder<ArmorMaterial> holder) {
        return shortName(holder.value());
    }

    /** 材质短名的统一入口（旧代码里的 {@code getName()} 语义）。 */
    public static String key(ArmorMaterial material) {
        return shortName(material);
    }

    public static String key(Holder<ArmorMaterial> holder) {
        return shortName(holder.value());
    }

    public static int durabilityMultiplier(ArmorMaterial material) {
        return DURABILITY_MULTIPLIERS.getOrDefault(material, 1);
    }

    /**
     * 按槽位倍率算耐久（原版基准 11/16/15/13，与 {@code ArmorItem.Type} 内建值一致）。
     * 1.21 的 record 不再自带耐久倍率，需要设置 {@code Item.Properties#durability(...)} 时用它。
     */
    public static int durabilityForType(ArmorMaterial material, ArmorItem.Type type) {
        int perSlot = switch (type) {
            case HELMET -> 11;
            case CHESTPLATE -> 16;
            case LEGGINGS -> 15;
            case BOOTS -> 13;
            case BODY -> 16;
        };
        return perSlot * durabilityMultiplier(material);
    }

    public static int durabilityForType(Holder<ArmorMaterial> holder, ArmorItem.Type type) {
        return durabilityForType(holder.value(), type);
    }
}
