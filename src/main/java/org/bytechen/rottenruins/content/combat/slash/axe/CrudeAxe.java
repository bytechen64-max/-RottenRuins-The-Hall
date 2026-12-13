package org.bytechen.rottenruins.content.combat.slash.axe;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import org.bytechen.rottenruins.api.combat.slash.ISlashWeapon;
import org.bytechen.rottenruins.api.combat.slash.SlashContext;
import org.bytechen.rottenruins.api.combat.slash.SlashSpec;

/**
 * 粗制斧：早期工具，与大斧共用同一套劈砍手感，只是范围、目标数与连段倍率更小。
 *
 * <p>放在 content 层的理由和参数一样：材质档位由调用方传入，斧的行为参数集中在
 * {@link AxeSlash}，不在注册表里塞规则。</p>
 */
public final class CrudeAxe extends AxeItem implements ISlashWeapon {
    /**
     * 1.21.1：{@code AxeItem} 只收 {@code (Tier, Item.Properties)}，攻击力/攻速已改为组件
     * （{@code Item.Properties#attributes(...)}，由 {@code DiggerItem.createAttributes} 生成）。
     * 保留旧的 4 参签名只是为了让调用方 {@code CorruptionItems:73} 不用改，
     * <b>attackDamage / attackSpeed 两个数值原样透传，未做任何换算</b>。
     */
    public CrudeAxe(Tier tier, float attackDamage, float attackSpeed, Properties properties) {
        super(tier, properties.attributes(
                net.minecraft.world.item.DiggerItem.createAttributes(tier, attackDamage, attackSpeed)));
    }

    @Override public SlashSpec slashSpec(Player player, ItemStack stack) { return AxeSlash.CRUDE_SPEC; }

    @Override public float comboDamageMultiplier(SlashContext context, int comboIndex) {
        return AxeSlash.comboMultiplier(comboIndex);
    }

    @Override public org.bytechen.rottenruins.api.combat.slash.SlashPose selectSlashPose(
            Player player, ItemStack stack, SlashSpec spec, int comboIndex) {
        return AxeSlash.selectPose(player, spec, comboIndex);
    }
}
