package org.bytechen.rottenruins.overworld.registry.items;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.block.state.BlockState;
import org.bytechen.rottenruins.utils.DomeriteStatsHelper;

import java.util.Map;

public class DomeriteHoe extends HoeItem {

    /** Netherite hoe uses -4 to cancel the 4.0 tier bonus → 0 net attack. */
    private static final float BASE_OFFSET = -4.0F;

    public DomeriteHoe(Properties properties) {
        super(Tiers.NETHERITE, properties.attributes(net.minecraft.world.item.DiggerItem.createAttributes(Tiers.NETHERITE, (int) BASE_OFFSET, 0.0f)));
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return DomeriteStatsHelper.getScaledDurability(stack);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        float baseSpeed = super.getDestroySpeed(stack, state);
        if (baseSpeed <= 0) return baseSpeed;
        return DomeriteStatsHelper.getScaledSpeed(stack);
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        ItemAttributeModifiers original = super.getDefaultAttributeModifiers(stack);
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
        float scaledBonus = DomeriteStatsHelper.getScaledAttackBonus(stack);
        float total = Math.max(0.0F, BASE_OFFSET + scaledBonus);

        for (ItemAttributeModifiers.Entry entry : original.modifiers()) {
            Holder<Attribute> attr = entry.attribute();
            AttributeModifier mod = entry.modifier();
            if (attr.is(Attributes.ATTACK_DAMAGE)) {
                builder.add(attr , new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, total, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
            } else if (attr.is(Attributes.ATTACK_SPEED)) {
                builder.add(attr , new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, 0.0f, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
            } else {
                builder.add(attr, mod, entry.slot());
            }
        }
        return builder.build();
    }
}
