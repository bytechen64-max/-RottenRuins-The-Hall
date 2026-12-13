package org.bytechen.rottenruins.content.armor;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.bytechen.rottenruins.HallMod;

/** 带额外属性修饰器的盔甲：修饰器只在穿到对应槽位时生效。 */
public class ModArmorItem extends ArmorItem {

    /**
     * 一条额外修饰器。
     *
     * <p>1.21：属性一律以 {@link Holder}{@code <Attribute>} 传递（{@code Attributes.ARMOR} 本身就是 Holder，
     * 自定义属性直接写 {@code RegisterAttributes.X}，<b>不要</b> {@code .get()} / {@code .value()}）——
     * 裸 {@code Attribute} 会丢 registry key，而 {@code ItemAttributeModifiers} 全套都吃 Holder。</p>
     */
    public record Extra(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {}

    private final List<Extra> extras;

    public ModArmorItem(Holder<ArmorMaterial> material, ArmorItem.Type type, Properties properties, Extra... extras) {
        super(material, type, properties);
        this.extras = List.of(extras);
    }

    /**
     * 1.21：{@code Item#getDefaultAttributeModifiers(EquipmentSlot)} 已不存在，改成无参
     * {@code getDefaultAttributeModifiers()} 返回 {@link ItemAttributeModifiers}
     * （nf212 的 ArmorItem 也是覆写无参版本，槽位过滤改由 {@link EquipmentSlotGroup} 承担）。
     *
     * <p><b>绝不"先预填原版修饰符再循环追加"</b>：那样原版条目会翻倍叠加，编译期看不出来、
     * 运行期护甲/武器属性直接翻倍。这里先用 builder 逐条 {@code add} 复制 super 的条目，再追加 extras。</p>
     */
    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers() {
        ItemAttributeModifiers base = super.getDefaultAttributeModifiers();
        if (extras.isEmpty()) {
            return base;
        }
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
        for (ItemAttributeModifiers.Entry entry : base.modifiers()) {
            builder.add(entry.attribute(), entry.modifier(), entry.slot());
        }
        EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(getType().getSlot());
        for (Extra extra : extras) {
            // 名字决定修饰器 id：材质 + 槽位 + 属性名唯一，四件各穿一条不会互相覆盖
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HallMod.MODID,
                    "armor." + ModArmorMaterial.key(getMaterial()) + "." + getType().getName() + "."
                            + extra.attribute().value().getDescriptionId());
            builder.add(extra.attribute(), new AttributeModifier(id, extra.amount(), extra.operation()), group);
        }
        return builder.build();
    }

    /** 四件是否整套同材质。 */
    public static boolean wearingFullSet(LivingEntity entity, Holder<ArmorMaterial> material) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = entity.getItemBySlot(slot);
            // 用 .equals 而不是 ==：NeoForge 给 Holder.Reference / DeferredHolder 补了 key-based equals
            // 双向成立（kind()==REFERENCE 且 ResourceKey 相同即相等），注册表还原后依然正确；
            // == 只在 Holder.direct 场景偶然成立，不可依赖。逻辑保持原样。
            if (!(stack.getItem() instanceof ArmorItem armor) || !armor.getMaterial().equals(material)) {
                return false;
            }
        }
        return true;
    }
}
