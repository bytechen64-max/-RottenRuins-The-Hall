package org.bytechen.rottenruins.overworld.registry.items;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import org.bytechen.rottenruins.utils.DomeriteStatsHelper;

import java.util.Map;

public class DomeriteSword extends SwordItem implements org.bytechen.rottenruins.api.combat.slash.ISlashWeapon {
    @Override
    public org.bytechen.rottenruins.api.combat.slash.SlashSpec slashSpec(net.minecraft.world.entity.player.Player player, ItemStack stack) {
        return org.bytechen.rottenruins.content.combat.slash.domerite.DomeriteSlash.SPEC;
    }

    private static final float BASE_DAMAGE = 3.0F; // vanilla sword base before tier bonus

    public DomeriteSword(Properties properties) {
        super(Tiers.NETHERITE, properties.attributes(SwordItem.createAttributes(Tiers.NETHERITE, (int) BASE_DAMAGE, -2.4f)));
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return DomeriteStatsHelper.getScaledDurability(stack);
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        ItemAttributeModifiers original = super.getDefaultAttributeModifiers(stack);
        ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder();
        float scaledBonus = DomeriteStatsHelper.getScaledAttackBonus(stack);
        float total = BASE_DAMAGE + scaledBonus;

        for (ItemAttributeModifiers.Entry entry : original.modifiers()) {
            Holder<Attribute> attr = entry.attribute();
            AttributeModifier mod = entry.modifier();
            if (attr.is(Attributes.ATTACK_DAMAGE)) {
                builder.add(attr , new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, total, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
            } else if (attr.is(Attributes.ATTACK_SPEED)) {
                builder.add(attr , new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.4f, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
            } else {
                builder.add(attr, mod, entry.slot());
            }
        }
        return builder.build();
    }
}
