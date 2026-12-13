package org.bytechen.rottenruins.overworld.registry.items;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.block.state.BlockState;
import org.bytechen.rottenruins.utils.DomeriteStatsHelper;

import java.util.Map;

/**
 * 多米勒特斧：接挥砍后走“宽弧、少目标、第三刀更重”的劈砍模板。
 *
 * <p>破盾不需要在这里写：引擎按 {@code ItemStack#canDisableShield} 判定，原版斧类天然通过，
 * 于是挥砍砍掉了 {@code Player#attack} 之后仍然能敲掉对手的盾。</p>
 */
public class DomeriteAxe extends AxeItem implements org.bytechen.rottenruins.api.combat.slash.ISlashWeapon {

    private static final float BASE_DAMAGE = 5.0F; // vanilla axe base before tier bonus

    public DomeriteAxe(Properties properties) {
        super(Tiers.NETHERITE, properties.attributes(net.minecraft.world.item.DiggerItem.createAttributes(Tiers.NETHERITE, BASE_DAMAGE, -3.0f)));
    }

    @Override public org.bytechen.rottenruins.api.combat.slash.SlashSpec slashSpec(Player player, ItemStack stack) {
        return org.bytechen.rottenruins.content.combat.slash.axe.AxeSlash.SPEC;
    }

    @Override public float comboDamageMultiplier(
            org.bytechen.rottenruins.api.combat.slash.SlashContext context, int comboIndex) {
        return org.bytechen.rottenruins.content.combat.slash.axe.AxeSlash.comboMultiplier(comboIndex);
    }

    /** 连招派生：潜行／冲刺改切割平面，其余按连段循环。 */
    @Override public org.bytechen.rottenruins.api.combat.slash.SlashPose selectSlashPose(
            Player player, ItemStack stack, org.bytechen.rottenruins.api.combat.slash.SlashSpec spec, int comboIndex) {
        return org.bytechen.rottenruins.content.combat.slash.axe.AxeSlash.selectPose(player, spec, comboIndex);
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
        float total = BASE_DAMAGE + scaledBonus;

        for (ItemAttributeModifiers.Entry entry : original.modifiers()) {
            Holder<Attribute> attr = entry.attribute();
            AttributeModifier mod = entry.modifier();
            if (attr.is(Attributes.ATTACK_DAMAGE)) {
                builder.add(attr , new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, total, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
            } else if (attr.is(Attributes.ATTACK_SPEED)) {
                builder.add(attr , new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -3.0f, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
            } else {
                builder.add(attr, mod, entry.slot());
            }
        }
        return builder.build();
    }
}
