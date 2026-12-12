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
    public CrudeAxe(Tier tier, float attackDamage, float attackSpeed, Properties properties) {
        super(tier, attackDamage, attackSpeed, properties);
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
