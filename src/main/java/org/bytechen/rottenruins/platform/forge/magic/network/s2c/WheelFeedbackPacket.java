package org.bytechen.rottenruins.platform.forge.magic.network.s2c;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bytechen.rottenruins.api.magic.CastResult;

/**
 * 服务端 → 客户端：轮盘手势的<b>结果回执</b>（1.21.1 版：包体改为 {@link WheelFeedbackPayload}）。
 *
 * <p>存在的意义：轮盘是"按住 R 的会话"，客户端必须知道服务端到底接受了哪一步
 * （开始蓄力成功？维持起手成功？{@code KEEP} 起手失败是没蓝还是没目标？），
 * 否则界面会在错误的状态里继续转圈。回执只带结果码与少量数字，不带任何状态。</p>
 *
 * <h3>本波改动（恢复"点了有反应"的最后一环）</h3>
 * <ul>
 *   <li>发送端从 {@code NetworkHelper.sendToPlayer(UniversalPacket(...))} 换成
 *       {@code PacketDistributor.sendToPlayer(player, new WheelFeedbackPayload(tag))}
 *       —— {@code UniversalPacket} 类已被 netcore 删除，老写法根本编译不过。</li>
 *   <li>包体 <b>NBT key 一个没动</b>：{@code a / r / pg / ix / held / charge}。</li>
 *   <li>常量 {@code ACTION} 与 {@code ACT_*} 保持原值（客户端仍按这些码解释回执）。</li>
 * </ul>
 *
 * <p>客户端接线见 {@link WheelFeedbackPayload#CLIENT_HANDLER}（在客户端初始化阶段注入一次，
 * 取代已退役的 {@code PacketActionRegistry.register(...)}）。</p>
 */
public final class WheelFeedbackPacket {

    public static final String ACTION = "rotten_ruins:wheel_feedback";

    /** 与 {@code WheelActionPacket} 的动作编号保持一致。 */
    public static final int ACT_CONFIG = 0;
    public static final int ACT_BEGIN = 1;
    public static final int ACT_CAST = 2;
    public static final int ACT_END = 3;
    public static final int ACT_CANCEL = 4;

    private WheelFeedbackPacket() {
    }

    // ══════════════════════════════════════════════════════════════
    //  发送端（服务端）
    // ══════════════════════════════════════════════════════════════

    public static void send(ServerPlayer player, int action, CastResult result,
                            int page, int index, int heldTicks, float chargeRatio) {
        if (player == null || result == null) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.putInt("a", action);
        tag.putString("r", result.name());
        tag.putInt("pg", page);
        tag.putInt("ix", index);
        tag.putInt("held", heldTicks);
        tag.putFloat("charge", chargeRatio);
        PacketDistributor.sendToPlayer(player, new WheelFeedbackPayload(tag));
    }
}
