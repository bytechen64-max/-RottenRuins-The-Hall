package org.bytechen.rottenruins.platform.forge.magic.network.c2s;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bytechen.rottenruins.api.magic.CastResult;
import org.bytechen.rottenruins.gameplay.magic.stats.MagicStats;
import org.bytechen.rottenruins.platform.forge.magic.network.MagicSync;
import org.bytechen.rottenruins.platform.forge.magic.network.s2c.WheelFeedbackPacket;
import org.bytechen.rottenruins.gameplay.magic.inventory.SpellInventory;
import org.bytechen.rottenruins.gameplay.magic.casting.MagicHandle;
import org.bytechen.rottenruins.gameplay.magic.casting.CastSession;

/**
 * 客户端 → 服务端：<b>轮盘施法界面</b>的全部操作（配置映射 + 施法手势）。
 *
 * <h3>1.21.1 改动：UniversalPacket → {@link WheelActionPayload}</h3>
 * <p>1.20.1 走 {@code UniversalPacket} + {@code PacketActionRegistry} 的 action 字符串分发；
 * 那个类已被删除，之前的 {@code register()} 只能挂着 TODO —— 结果就是<b>轮盘点了没反应、日志也不报错</b>。
 * 现在：payload 记录 {@link WheelActionPayload} + {@link org.bytechen.rottenruins.platform.forge.network.PlatformPayloads}
 * 里的 {@code playToServer} 注册，服务端入口 {@link #handleRequest(ServerPlayer, CompoundTag)}。</p>
 *
 * <p><b>协议红线</b>：包体仍是同一个 CompoundTag，key 原样
 * —— {@code a}（动作码）、{@code pg}（页）、{@code ix}（扇区）、{@code slots}（int[] 映射）。
 * 变的只有"这个包叫什么"（action 字符串 → payload id）。</p>
 *
 * <p>服务端权威：客户端发的只是申请。轮盘方位指向哪个魔法池槽、能不能放、有没有冷却/蓝，
 * 全部在 {@link #handleRequest} 里重新查一遍；客户端本地那份只是同步镜像。</p>
 *
 * <h3>动作</h3>
 * <ul>
 *   <li>{@link #ACT_CONFIG}：保存一整页"方位 → 池槽位"映射（装载界面保存时发）</li>
 *   <li>{@link #ACT_BEGIN}：开始蓄力 / 开始维持（选中扇区停留阈值后发）</li>
 *   <li>{@link #ACT_CAST}：松手释放 {@code IMMEDIATELY} 法术</li>
 *   <li>{@link #ACT_END}：松手结束蓄力 / 维持</li>
 *   <li>{@link #ACT_CANCEL}：取消（右键 / Esc / 移出扇区）</li>
 * </ul>
 */
public final class WheelActionPacket {

    /** 老 action 名（1.20.1 的 UniversalPacket 分发键）；1.21.1 只作为标识保留。 */
    public static final String ACTION = "rotten_ruins:wheel_action";

    public static final int ACT_CONFIG = 0;
    public static final int ACT_BEGIN = 1;
    public static final int ACT_CAST = 2;
    public static final int ACT_END = 3;
    public static final int ACT_CANCEL = 4;

    private WheelActionPacket() {
    }

    // ══════════════════════════════════════════════════════════════
    //  发送端（客户端）
    // ══════════════════════════════════════════════════════════════

    /** 保存一页轮盘映射（-1 = 空位）。 */
    public static void sendConfig(int page, int[] wheelSlots) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("a", ACT_CONFIG);
        tag.putInt("pg", page);
        tag.putIntArray("slots", wheelSlots == null ? new int[0] : wheelSlots);
        send(tag);
    }

    public static void sendBegin(int page, int index) {
        sendSimple(ACT_BEGIN, page, index);
    }

    public static void sendCast(int page, int index) {
        sendSimple(ACT_CAST, page, index);
    }

    public static void sendEnd() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("a", ACT_END);
        send(tag);
    }

    public static void sendCancel() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("a", ACT_CANCEL);
        send(tag);
    }

    private static void sendSimple(int action, int page, int index) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("a", action);
        tag.putInt("pg", page);
        tag.putInt("ix", index);
        send(tag);
    }

    private static void send(CompoundTag tag) {
        // 1.20.1: NetworkHelper.sendToServer(new UniversalPacket(ACTION, UniversalPacketData.ofNbt(tag)))
        PacketDistributor.sendToServer(new WheelActionPayload(tag));
    }

    // ══════════════════════════════════════════════════════════════
    //  接收端（服务端）
    // ══════════════════════════════════════════════════════════════

    /**
     * 1.20.1 的 action 处理器登记入口，<b>现已废弃</b>：注册改由
     * {@code PlatformPayloads#register(RegisterPayloadHandlersEvent)} 的
     * {@code playToServer(WheelActionPayload.TYPE, ...)} 承担。
     * 保留空方法只为让老的 {@code NetworkHelper.register()} 调用点编译。
     */
    @Deprecated(forRemoval = true)
    public static void register() {
        // no-op：见 PlatformPayloads
    }

    /** 服务端入口（由 {@link WheelActionPayload#handle} 调用）。 */
    public static void handleRequest(ServerPlayer player, CompoundTag tag) {
        if (player == null || player.isSpectator() || tag == null) {
            return;
        }
        SpellInventory pool = MagicHandle.getPool(player);
        if (pool == null) {
            return;
        }
        int action = tag.getInt("a");
        int page = tag.getInt("pg");
        int index = tag.getInt("ix");

        switch (action) {
            case ACT_CONFIG -> handleConfig(player, pool, page, tag.getIntArray("slots"));
            case ACT_BEGIN -> handleGesture(player, pool, WheelFeedbackPacket.ACT_BEGIN, page, index);
            case ACT_CAST -> handleGesture(player, pool, WheelFeedbackPacket.ACT_CAST, page, index);
            case ACT_END -> {
                CastResult result = MagicHandle.handleWheelEnd(player);
                WheelFeedbackPacket.send(player, WheelFeedbackPacket.ACT_END, result, 0, -1, 0, 0.0F);
            }
            case ACT_CANCEL -> {
                CastResult result = MagicHandle.handleWheelCancel(player);
                WheelFeedbackPacket.send(player, WheelFeedbackPacket.ACT_CANCEL, result, 0, -1, 0, 0.0F);
            }
            default -> {
            }
        }
    }

    private static void handleConfig(ServerPlayer player, SpellInventory pool, int page, int[] slots) {
        if (!SpellInventory.isValidWheelPage(page) || slots == null
                || slots.length != SpellInventory.WHEEL_SLOTS_PER_PAGE) {
            WheelFeedbackPacket.send(player, WheelFeedbackPacket.ACT_CONFIG,
                    CastResult.INVALID_SLOT, page, -1, 0, 0.0F);
            return;
        }
        // Slot eligibility and global binding normalization are owned by the game inventory/core layout.
        pool.setWheelPage(page, slots);
        MagicSync.pushPool(player, true);
        WheelFeedbackPacket.send(player, WheelFeedbackPacket.ACT_CONFIG,
                CastResult.SUCCESS, page, -1, 0, 0.0F);
    }

    private static void handleGesture(ServerPlayer player, SpellInventory pool,
                                      int feedbackAction, int page, int index) {
        if (!SpellInventory.isValidWheelPosition(page, index)) {
            WheelFeedbackPacket.send(player, feedbackAction, CastResult.INVALID_SLOT,
                    page, index, 0, 0.0F);
            return;
        }
        int poolSlot = pool.getWheelSlot(page, index);
        if (poolSlot < 0) {
            WheelFeedbackPacket.send(player, feedbackAction, CastResult.NO_SPELL,
                    page, index, 0, 0.0F);
            return;
        }
        CastResult result = feedbackAction == WheelFeedbackPacket.ACT_BEGIN
                ? MagicHandle.handleWheelBegin(player, poolSlot)
                : MagicHandle.handleWheelCast(player, poolSlot);
        CastSession state = MagicHandle.peekState(player);
        int heldTicks = state != null ? state.getHeldTicks() : 0;
        float charge = 0.0F;
        var stack = pool.getStackInSlot(poolSlot);
        if (!stack.isEmpty() && state != null && state.isCharging()) {
            int total = MagicStats.chargeTicks(player, stack);
            charge = total <= 0 ? 1.0F : Math.min(1.0F, heldTicks / (float) total);
        }
        // 回执带 result 原样（客户端用它决定"蓄力/维持/失败"的界面状态）
        WheelFeedbackPacket.send(player, feedbackAction, result, page, index,
                heldTicks, charge);
        if (result.isSuccess()) {
            MagicSync.pushPool(player, true);
        }
    }
}
