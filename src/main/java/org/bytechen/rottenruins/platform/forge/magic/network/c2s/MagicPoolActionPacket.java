package org.bytechen.rottenruins.platform.forge.magic.network.c2s;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bytechen.rottenruins.platform.forge.magic.network.MagicSync;
import org.bytechen.rottenruins.gameplay.magic.inventory.SpellInventory;
import org.bytechen.rottenruins.gameplay.magic.casting.MagicHandle;
import org.bytechen.rottenruins.gameplay.magic.stats.MagicStats;

/**
 * 客户端 → 服务端：<b>魔法星图 GUI</b> 的全部槽位操作。
 *
 * <h3>1.21.1 改动：UniversalPacket → {@link MagicPoolActionPayload}</h3>
 * <p>1.20.1 走 {@code UniversalPacket} + {@code PacketActionRegistry} 的 action 字符串分发；
 * 那个类已随 netcore 的 payload 迁移被删除，旧 send/register 只能挂着 TODO
 * —— 结果就是<b>星图界面点了没反应、日志也不报错</b>。现在：
 * 包体记录 {@link MagicPoolActionPayload} + {@code PlatformPayloads} 的 {@code playToServer} 注册，
 * 服务端入口 {@link #handleRequest(ServerPlayer, CompoundTag)}。</p>
 *
 * <p><b>协议红线</b>：包体仍是同一个 CompoundTag、key 原样 —— {@code a}（动作码）、
 * {@code p}（池槽）、{@code i}（背包槽）。</p>
 *
 * <h3>为什么所有操作走同一个包</h3>
 * <p>这些操作（放入 / 取出 / 槽间移动 / 选中槽 / 请求同步）都只改 {@link SpellInventory}
 * 这一份状态，且永远由同一个界面发出。合成一个带 {@code action} 字段的包，比注册五个包少动五次
 * 网络注册表（1.20.1 时代那里是"两端必须严格同序"的唯一一处）。</p>
 *
 * <h3>服务端权威</h3>
 * <p>客户端发来的只是"申请"：槽位下标、背包下标、动作类型。真正能不能移动，
 * 由服务端重新读玩家背包与魔法池再判断 —— 客户端那份只是同步过来的镜像。</p>
 *
 * <h3>为什么不用原版 {@code AbstractContainerMenu}</h3>
 * <p>星图槽位是<b>悬浮在自绘背景上的</b>，不是原版容器网格；用原版菜单反而要为了
 * 9×3 的坐标体系去迁就。这里直接操作池对象，界面完全自绘，反而简单。</p>
 */
public final class MagicPoolActionPacket {

    /** 老 action 名（1.20.1 的 UniversalPacket 分发键）；1.21.1 只作为标识保留。 */
    public static final String ACTION = "rotten_ruins:magic_pool_action";

    /** 打开界面时请求一次全量同步，避免看到旧镜像。 */
    private static final int SYNC = 0;
    /** 选中某个槽位（之后法杖右键放的就是它）。 */
    private static final int SELECT = 1;
    /** 背包 → 魔法槽。 */
    private static final int PLACE = 2;
    /** 魔法槽 → 背包。 */
    private static final int TAKE = 3;
    /** 魔法槽 → 另一个魔法槽。 */
    private static final int MOVE = 4;

    /** 玩家背包主区 + 快捷栏的大小（{@code Inventory.items} 的长度）。 */
    private static final int INVENTORY_SIZE = 36;

    private MagicPoolActionPacket() {
    }

    // ══════════════════════════════════════════════════════════════
    // 发送端（客户端）
    // ══════════════════════════════════════════════════════════════

    /** 打开界面前请求一次全量同步。 */
    public static void sendSyncRequest() {
        send(SYNC, 0, -1);
    }

    public static void sendSelect(int poolSlot) {
        send(SELECT, poolSlot, -1);
    }

    public static void sendPlace(int inventorySlot, int poolSlot) {
        send(PLACE, poolSlot, inventorySlot);
    }

    public static void sendTake(int poolSlot) {
        send(TAKE, poolSlot, -1);
    }

    public static void sendMove(int fromPoolSlot, int toPoolSlot) {
        send(MOVE, toPoolSlot, fromPoolSlot);
    }

    private static void send(int action, int poolSlot, int inventorySlot) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("a", action);
        tag.putInt("p", poolSlot);
        tag.putInt("i", inventorySlot);
        // 1.20.1: NetworkHelper.sendToServer(new UniversalPacket(ACTION, UniversalPacketData.ofNbt(tag)))
        PacketDistributor.sendToServer(new MagicPoolActionPayload(tag));
    }

    // ══════════════════════════════════════════════════════════════
    // 接收端（服务端）
    // ══════════════════════════════════════════════════════════════

    /**
     * 1.20.1 的 action 处理器登记入口，<b>现已废弃</b>：注册改由
     * {@code PlatformPayloads#register(RegisterPayloadHandlersEvent)} 的
     * {@code playToServer(MagicPoolActionPayload.TYPE, ...)} 承担。
     * 保留空方法只为让老的 {@code NetworkHelper.register()} 调用点编译。
     */
    @Deprecated(forRemoval = true)
    public static void register() {
        // no-op：见 PlatformPayloads
    }

    /** 服务端入口（由 {@link MagicPoolActionPayload#handle} 调用）。<b>所有判断都在这里做</b>。 */
    public static void handleRequest(ServerPlayer player, CompoundTag tag) {
        if (player == null || player.isSpectator() || tag == null) {
            return;
        }
        SpellInventory pool = MagicHandle.getPool(player);
        if (pool == null) {
            return;
        }

        switch (tag.getInt("a")) {
            case SYNC -> MagicSync.pushAll(player);
            case SELECT -> handleSelect(player, pool, tag.getInt("p"));
            case PLACE -> handlePlace(player, pool, tag.getInt("i"), tag.getInt("p"));
            case TAKE -> handleTake(player, pool, tag.getInt("p"));
            case MOVE -> handleMove(player, pool, tag.getInt("i"), tag.getInt("p"));
            default -> {
                // 未知动作忽略，不发任何东西
            }
        }
    }

    private static void handleSelect(ServerPlayer player, SpellInventory pool, int poolSlot) {
        if (!pool.isValidSlot(poolSlot)) {
            return;
        }
        pool.setSelectedSlot(poolSlot);
        MagicSync.pushPool(player, true);
    }

    private static void handlePlace(ServerPlayer player, SpellInventory pool,
                                    int inventorySlot, int poolSlot) {
        if (inventorySlot < 0 || inventorySlot >= INVENTORY_SIZE) {
            return;
        }
        if (!pool.isValidSlot(poolSlot) || !pool.getStackInSlot(poolSlot).isEmpty()) {
            return;
        }

        ItemStack stack = player.getInventory().getItem(inventorySlot);
        if (stack.isEmpty() || !MagicStats.isSpell(stack) || !pool.isItemValid(poolSlot, stack)) {
            return;
        }

        // insertItem 只吃掉 1 个并返回剩余；法术都是 stacksTo(1)，正常情况剩余为空。
        ItemStack remainder = pool.insertItem(poolSlot, stack.copy(), false);
        player.getInventory().setItem(inventorySlot, remainder);
        MagicSync.pushPool(player, true);
    }

    private static void handleTake(ServerPlayer player, SpellInventory pool, int poolSlot) {
        if (!pool.isValidSlot(poolSlot)) {
            return;
        }
        ItemStack taken = pool.extractItem(poolSlot, 1, false);
        if (taken.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(taken)) {
            // 背包塞不下就掉在脚下 —— 和 SpellInventory 缩容时的处理一致
            player.drop(taken, false);
        }
        MagicSync.pushPool(player, true);
    }

    private static void handleMove(ServerPlayer player, SpellInventory pool,
                                   int fromPoolSlot, int toPoolSlot) {
        if (pool.moveSpell(fromPoolSlot, toPoolSlot)) MagicSync.pushPool(player, true);
    }
}
