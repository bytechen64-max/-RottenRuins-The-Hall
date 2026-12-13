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
import org.bytechen.rottenruins.overworld.registry.RegisterAttributes;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

import java.util.List;

/**
 * 铭刻之钟：戴在饰品栏里就给 {@value #COOLDOWN_REDUCTION} 点冷却缩减。
 *
 * <p>走 Curios 自带的属性修饰器通道（{@link #getAttributeModifiers}），
 * 所以戴上 / 摘下 / 换槽都由 Curios 负责结算，不用自己记状态。</p>
 */
public class InscribedBell extends Item implements ICurioItem {

    /** 冷却缩减点数（属性单位是"百分比点数"，所以 10 = 10%）。 */
    public static final double COOLDOWN_REDUCTION = 10.0D;

    public InscribedBell() {
        super(new Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    }

    /**
     * 1.21.1 Curios（9.6.1）签名 —— 对着 {@code libs/curios-neoforge-9.6.1+1.21.1.jar} 用 javap 核过：
     * {@code Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(SlotContext, ResourceLocation, ItemStack)}。
     * 1.21 的修饰器 id 是 ResourceLocation，{@code Operation.ADDITION} 已改名为 {@code ADD_VALUE}（语义不变）。
     */
    @Override
    public @NotNull Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(
            @NotNull SlotContext slotContext, @NotNull ResourceLocation id, @NotNull ItemStack stack) {
        ImmutableMultimap.Builder<Holder<Attribute>, AttributeModifier> builder = ImmutableMultimap.builder();
        builder.put(RegisterAttributes.COOLDOWN_REDUCTION,
                new AttributeModifier(id, COOLDOWN_REDUCTION,
                        AttributeModifier.Operation.ADD_VALUE));
        return builder.build();
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull Item.TooltipContext context,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip." + org.bytechen.rottenruins.HallMod.MODID
                                + ".inscribed_bell.cooldown",
                        Component.literal("+" + (int) COOLDOWN_REDUCTION).withStyle(ChatFormatting.GOLD))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("item." + org.bytechen.rottenruins.HallMod.MODID
                + ".inscribed_bell.desc").withStyle(ChatFormatting.GRAY));
    }
}
