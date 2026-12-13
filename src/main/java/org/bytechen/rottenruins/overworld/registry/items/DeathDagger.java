package org.bytechen.rottenruins.overworld.registry.items;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.bytechen.rottenruins.api.combat.slash.ISlashWeapon;
import org.bytechen.rottenruins.api.combat.slash.SlashContext;
import org.bytechen.rottenruins.api.combat.slash.SlashSpec;
import org.bytechen.rottenruins.overworld.registry.RegisterEffect;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 死亡匕首：接挥砍后走直线突刺（{@code SlashShape.THRUST}）而不是扇形。
 *
 * <p>凋亡效果搬进了 {@link #onSlashHit}：范围攻击默认不调用 {@code hurtEnemy}，
 * 只保留原来的写法会让这把匕首的核心特性静默失效。{@code hurtEnemy} 保留给绕过事件的调用方。</p>
 */
public final class DeathDagger extends SwordItem implements ISlashWeapon {
    public DeathDagger() {
        super(Tiers.IRON, new Properties().attributes(SwordItem.createAttributes(Tiers.IRON, 1, -1.6F)));
    }

    @Override public SlashSpec slashSpec(net.minecraft.world.entity.player.Player player, ItemStack stack) {
        return org.bytechen.rottenruins.content.combat.slash.dagger.DaggerSlash.SPEC;
    }

    @Override public float comboDamageMultiplier(SlashContext context, int comboIndex) {
        return org.bytechen.rottenruins.content.combat.slash.dagger.DaggerSlash.comboMultiplier(comboIndex);
    }

    /** 连招派生：潜行／冲刺换突刺方向，其余按连段循环。 */
    @Override public org.bytechen.rottenruins.api.combat.slash.SlashPose selectSlashPose(
            net.minecraft.world.entity.player.Player player, ItemStack stack, SlashSpec spec, int comboIndex) {
        return org.bytechen.rottenruins.content.combat.slash.dagger.DaggerSlash.selectPose(player, spec, comboIndex);
    }

    /** 突刺命中才掷凋亡；概率与效果时长沿用原来的 25% / 160 tick。 */
    @Override public void onSlashHit(SlashContext context, LivingEntity target, float damage, boolean dealt) {
        if (!dealt || target.level().isClientSide) return;
        applyApoptosis(target, context.player());
    }

    private static void applyApoptosis(LivingEntity target, LivingEntity attacker) {
        if (target.getRandom().nextFloat() < 0.25F) {
            target.addEffect(new MobEffectInstance(RegisterEffect.APOPTOSIS, 160, 0), attacker);
        }
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!target.level().isClientSide) applyApoptosis(target, attacker);
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.rotten_ruins.death_dagger").withStyle(ChatFormatting.GRAY));
    }
}
