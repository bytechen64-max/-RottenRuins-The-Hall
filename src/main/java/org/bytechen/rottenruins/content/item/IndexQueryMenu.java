package org.bytechen.rottenruins.content.item;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.bytechen.rottenruins.overworld.registry.SourceMenus;

/**
 * 索引查询阵列的界面容器。
 *
 * <p>现在没有槽位，也没有需要同步的数据 —— 挂一个菜单只是为了借原版的界面生命周期：
 * 打开 / ESC 关闭、切维度或死亡时自动关、双端一致。查询条目接上数据源之后，
 * 在这里补 {@code addDataSlots}（或自建同步字段），界面侧读同一个来源即可。</p>
 */
public final class IndexQueryMenu extends AbstractContainerMenu {

    /** 界面标题，同时给菜单构建和无障碍朗读用。 */
    public static final String TITLE_KEY = "gui.rotten_ruins.index_query.title";

    public IndexQueryMenu(int id, Inventory playerInventory) {
        super(SourceMenus.INDEX_QUERY.get(), id);
    }

    /** 客户端反序列化用：界面没有自定义字段，读到缓冲区时直接忽略。 */
    public IndexQueryMenu(int id, Inventory playerInventory, FriendlyByteBuf data) {
        this(id, playerInventory);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    /** 不是方块容器：走到哪儿界面都跟着人，不需要距离校验。 */
    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
