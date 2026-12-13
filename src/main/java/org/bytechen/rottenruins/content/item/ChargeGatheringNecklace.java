package org.bytechen.rottenruins.content.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.registry.RegisterAttributes;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

import java.util.List;

/**
 * <b>集荷项链</b> —— 戴在 Curios 项链槽里，让法力恢复速度提升 10%。
 *
 * <p>和 {@link org.bytechen.rottenruins.content.magic.curios.ICuriosBase 魔法流派饰品}不同：
 * 它不属于七系里的任何一系，也不参与"法术流派 == 饰品流派 → 特殊使用"的判定，
 * 只改法力数值。所以这里直接实现 {@link ICurioItem}，不走那个基类。</p>
 *
 * <h3>+10% 是怎么加上的</h3>
 * <p>走 Curios 自带的属性修饰器通道（{@link #getAttributeModifiers}），
 * 和铭刻之钟同一套写法：戴上 / 摘下 / 换槽都由 Curios 结算，物品本身不记任何状态。</p>
 *
 * <p>加在 {@code rotten_ruins:mana_restore} 上而不是 {@code rotten_ruins:mana_regeneration}：</p>
 * <ul>
 *   <li>{@code mana_regeneration} 是"点/秒"的<b>加法</b>属性，默认 0、基础回蓝 1 点/秒。
 *       往它身上 +0.1 只在"完全没有别的回蓝来源"时才刚好等于 10%，
 *       玩家一旦有别的加成就不是 10% 了 —— 那是加法，不是百分比。</li>
 *   <li>{@code mana_restore} 是默认 1.0 的<b>倍率</b>属性，挂一条
 *       {@code multiply_total +0.1} 就是 ×1.1 —— 不管玩家还有没有别的回蓝加成，
 *       这条项链都实打实再乘 10%。它由 {@code MagicAttributeHandlers.onManaRestore}
 *       统一乘在 {@code ManaRestoreEvent} 上，覆盖自然回蓝（{@code REGEN}）、
 *       击杀回蓝（{@code KILL}）与主动加蓝，所以"恢复速度"是按百分比算的。</li>
 * </ul>
 *
 * <h3>外观</h3>
 * <p><b>不改变玩家外观</b>：这里不注册任何渲染层、不挂盔甲模型，
 * 戴上前后的玩家皮肤与模型完全一致，只有饰品栏里的状态与数值变化。</p>
 *
 * <h3>还要做的两步：让玩家有槽、让物品能进槽</h3>
 * <p>Curios 默认<b>不给任何实体分配槽位</b>，所以玩家身上有没有项链槽由数据包声明：
 * {@code data/rotten_ruins/curios/entities/player.json} 给 {@code minecraft:player} 加了
 * {@code necklace}（本物品）与 {@code charm}（铭刻之钟）。</p>
 * <p>物品能不能进这个槽由物品标签决定，本物品登记在
 * {@code data/curios/tags/items/necklace.json}；只实现 {@link ICurioItem} 而没打标签的话，
 * 饰品栏不会接受它。</p>
 */
public class ChargeGatheringNecklace extends Item implements ICurioItem {

    /** 法力恢复速度加成（比例）。0.1 = +10%，对应 {@code rotten_ruins:mana_restore} 上的一条 multiply_total。 */
    public static final double MANA_RECOVERY_BONUS = 0.1D;

    public ChargeGatheringNecklace() {
        super(new Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    }

    /**
     * 1.21.1 Curios（9.6.1）签名 —— 对着 {@code libs/curios-neoforge-9.6.1+1.21.1.jar} 用 javap 核过：
     * {@code Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(SlotContext, ResourceLocation, ItemStack)}。
     * 旧 {@code (SlotContext, UUID, ItemStack)} 版本虽仍存在，但 1.21 的修饰器 id 已是 ResourceLocation，
     * 这里直接覆写新版本，由 Curios 传入每个槽位的唯一 id。
     */
    @Override
    public @NotNull Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(
            @NotNull SlotContext slotContext, @NotNull ResourceLocation id, @NotNull ItemStack stack) {
        ImmutableMultimap.Builder<Holder<Attribute>, AttributeModifier> builder = ImmutableMultimap.builder();
        // 1.21：MULTIPLY_TOTAL 已改名为 ADD_MULTIPLIED_TOTAL（语义不变：把已有总值再乘 +0.1）
        builder.put(RegisterAttributes.MANA_RESTORE,
                new AttributeModifier(id, MANA_RECOVERY_BONUS,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        return builder.build();
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull Item.TooltipContext context,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip." + HallMod.MODID
                                + ".charge_gathering_necklace.mana_recovery",
                        Component.literal("+" + (int) Math.round(MANA_RECOVERY_BONUS * 100.0D) + "%")
                                .withStyle(ChatFormatting.AQUA))
                .withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.translatable("item." + HallMod.MODID
                + ".charge_gathering_necklace.desc").withStyle(ChatFormatting.GRAY));
    }
}
