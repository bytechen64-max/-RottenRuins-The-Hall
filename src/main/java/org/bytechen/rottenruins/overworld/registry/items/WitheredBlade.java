package org.bytechen.rottenruins.overworld.registry.items;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.bytechen.rottenruins.api.combat.slash.ISlashWeapon;
import org.bytechen.rottenruins.api.combat.slash.SlashContext;
import org.bytechen.rottenruins.api.combat.slash.SlashSpec;
import org.bytechen.rottenruins.content.combat.slash.withered.WitheredBladeSlash;
import org.bytechen.rottenruins.gameplay.combat.slash.WitheredBladeVolley;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 凋零之刃：钻石剑同级的攻击属性（7 点基础伤害、1.6 攻速），耐久翻倍成 3122。
 *
 * <p>挥砍体系走 {@link ISlashWeapon}：命中走 {@code onSlashHit}，因此凋零效果必须写在
 * 那里 —— 挥砍武器会取消原版 {@code AttackEntityEvent}，{@code hurtEnemy} 不会在扇形结算里被调用。
 * {@code hurtEnemy} 只保留给绕过挥砍、直接调用的第三方路径。</p>
 *
 * <p>每挥砍 5 刀甩一颗蓝色凋零头颅：计数与生成都在玩法层
 * （{@link WitheredBladeVolley}），物品单例只提供间隔常量，不持有任何玩家状态。</p>
 */
public final class WitheredBlade extends SwordItem implements ISlashWeapon {
    /** 钻石剑 1561 点耐久，翻倍。 */
    private static final int DURABILITY = Tiers.DIAMOND.getUses() * 2;

    public WitheredBlade() {
        // 与钻石剑完全一致：基础攻击 3 + 材质 3 → 面板 7，攻速 -2.4。
        super(Tiers.DIAMOND, new Item.Properties().attributes(SwordItem.createAttributes(Tiers.DIAMOND, 3, -2.4F)));
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return DURABILITY;
    }

    @Override
    public SlashSpec slashSpec(Player player, ItemStack stack) {
        return WitheredBladeSlash.SPEC;
    }

    /** 每一刀起手就记一次数；攒满 5 刀立刻朝面向方向甩出凋零头颅。 */
    @Override
    public void onSlashStart(SlashContext context) {
        if (context.player().level().isClientSide) return;
        if (WitheredBladeVolley.registerSwing(context.player(), WitheredBladeSlash.SWINGS_PER_SKULL)) {
            WitheredBladeVolley.launch(context.player(), WitheredBladeSlash.SKULL_POWER);
        }
    }

    /** 每一次真的打中都有 30% 概率挂上凋零。 */
    @Override
    public void onSlashHit(SlashContext context, LivingEntity target, float damage, boolean dealt) {
        if (!dealt || target.level().isClientSide) return;
        applyWither(target, context.player());
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!target.level().isClientSide) applyWither(target, attacker);
        return super.hurtEnemy(stack, target, attacker);
    }

    private static void applyWither(LivingEntity target, LivingEntity attacker) {
        if (target.getRandom().nextFloat() >= WitheredBladeSlash.WITHER_CHANCE) return;
        target.addEffect(new MobEffectInstance(MobEffects.WITHER,
                WitheredBladeSlash.WITHER_TICKS, WitheredBladeSlash.WITHER_AMPLIFIER), attacker);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.rotten_ruins.withered_blade").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.rotten_ruins.withered_blade.skulls").withStyle(ChatFormatting.DARK_AQUA));
    }
}
