package org.bytechen.rottenruins.content.armor;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.bytechen.rottenruins.HallMod;

/**
 * 本模组的盔甲材质。
 *
 * <p>护甲/韧性/耐久照抄原版：粗制活体 = 下界合金，如梦 = 钻石。名字同时是贴图路径
 * （{@code textures/models/armor/<name>_layer_1.png} / {@code _layer_2.png}）。
 * 现有的两张层图是按原版 UV 画的占位图（alpha 取原版 diamond/netherite 的并集，
 * 64x32 标准 humanoid 展开），可直接在原图上重绘，不必改文件名或布局。</p>
 */
public record ModArmorMaterial(String name, int durabilityMultiplier, int[] defense,
                               float toughness, float knockbackResistance, int enchantmentValue,
                               SoundEvent equipSound, Supplier<Ingredient> repairIngredient)
        implements ArmorMaterial {

    /** 下界合金数值。 */
    public static final ModArmorMaterial CRUDE_LIVING = new ModArmorMaterial(
            "crude_living", 37, new int[]{3, 6, 8, 3}, 3.0F, 0.1F, 15,
            SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(Items.NETHERITE_INGOT));

    /** 钻石数值。 */
    public static final ModArmorMaterial DREAMLIKE = new ModArmorMaterial(
            "dreamlike", 33, new int[]{3, 6, 8, 3}, 2.0F, 0.0F, 10,
            SoundEvents.ARMOR_EQUIP_DIAMOND, () -> Ingredient.of(Items.DIAMOND));

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        int perSlot = switch (type) {
            case HELMET -> 11;
            case CHESTPLATE -> 16;
            case LEGGINGS -> 15;
            case BOOTS -> 13;
        };
        return perSlot * durabilityMultiplier;
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return switch (type) {
            case BOOTS -> defense[0];
            case LEGGINGS -> defense[1];
            case CHESTPLATE -> defense[2];
            case HELMET -> defense[3];
        };
    }

    /**
     * 盔甲层贴图的定位键。
     *
     * <p>{@code HumanoidArmorLayer} 会用 {@code String.format("%s:textures/models/armor/%s_layer_%d.png",
     * domain, texture, ...)} 拼路径：名字里没有冒号时 domain 默认取 {@code minecraft}，
     * 于是 {@code dreamlike_layer_1.png} 会被找成 {@code minecraft:textures/models/armor/...}
     * —— 找不到就是紫黑格。这里必须带上模组命名空间。</p>
     */
    @Override
    public String getName() {
        return HallMod.MODID + ":" + name.toLowerCase(Locale.ROOT);
    }

    /** 不含命名空间的纯材质名，供翻译键 / 属性修饰符标识使用。 */
    public String shortName() {
        return name.toLowerCase(Locale.ROOT);
    }

    /**
     * 取材质短名的统一入口：{@link #getName()} 带命名空间，不能直接拼进翻译键或 UUID 字符串。
     */
    public static String key(ArmorMaterial material) {
        return material instanceof ModArmorMaterial mod ? mod.shortName() : material.getName();
    }

    @Override
    public float getToughness() {
        return toughness;
    }

    @Override
    public float getKnockbackResistance() {
        return knockbackResistance;
    }

    @Override
    public int getEnchantmentValue() {
        return enchantmentValue;
    }

    @Override
    public SoundEvent getEquipSound() {
        return equipSound;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return repairIngredient.get();
    }
}
