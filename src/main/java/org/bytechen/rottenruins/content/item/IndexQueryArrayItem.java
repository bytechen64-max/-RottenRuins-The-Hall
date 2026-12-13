package org.bytechen.rottenruins.content.item;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 索引查询阵列 —— 右键打开「缄默索引系统」。
 *
 * <p>这里只负责让<b>服务端</b>开菜单：开机校验动画、进度条、查询列表都在
 * {@code client/gui/IndexQueryScreen}，客户端不会自己弹窗，打开时机始终以服务端为准。
 * 菜单目前是空的（{@link IndexQueryMenu}），等查询条目接上数据源再往里面补同步字段。</p>
 */
public final class IndexQueryArrayItem extends Item {

    public IndexQueryArrayItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer server) {
            server.openMenu(new SimpleMenuProvider(
                    (id, inventory, ignored) -> new IndexQueryMenu(id, inventory),
                    Component.translatable(IndexQueryMenu.TITLE_KEY)));
        }
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.rotten_ruins.index_query_array.use")
                .withStyle(ChatFormatting.GRAY));
    }
}
