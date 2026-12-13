package org.bytechen.rottenruins.overworld.registry.capability.threat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.bytechen.rottenruins.overworld.registry.entities.base.AbstractRottenEntity;
import org.bytechen.rottenruins.overworld.registry.entities.base.RottenFaction;
import org.bytechen.rottenruins.platform.forge.infection.attachment.Attachments;

/**
 * 威胁点数的读写入口。
 * <p>
 * 所有读写都走这里，避免各处散落 {@code getCapability(...).orElse(...)}。
 *
 * <h3>1.21.1 改动</h3>
 * <p>数据落在附件 {@link Attachments#THREAT}（{@code AttachmentType<ThreatCapability>}，
 * {@code copyOnDeath()}，存档字节与 1.20.1 一致：仍是 {@code "Threat"} 一个 int）。
 * {@code getData} 永不返回 null，所以老的「无能力 → 0 / 静默忽略」语义改为：
 * 读 → 附件缺省值就是 0；写 → 直接写附件（首次写会自动创建），语义等价。</p>
 *
 * <p>注意：附件是<b>可变对象</b>（{@code ThreatCapability} 就地改字段），没有 sync，
 * 所以写完后不需要 {@code setData} 替换；若将来给它加 {@code .sync(...)}，
 * 必须改成 {@code entity.setData(...)} 再 {@code entity.syncData(...)} 才会推给客户端。</p>
 */
public final class ThreatHelper {

    /** 王庭生物主动索敌玩家所需的威胁点数阈值（低于该值不会被主动锁定）。 */
    public static final int TARGET_THREAT_THRESHOLD = 5;

    /** 击杀一个王庭生物得到的威胁点数 = 其最大生命值 / 该系数。 */
    public static final int KILL_THREAT_DIVISOR = 5;

    private ThreatHelper() {
    }

    /** 读取威胁点数；无数据 → 0。 */
    public static int getThreat(Entity entity) {
        if (entity == null) return 0;
        return entity.getData(Attachments.THREAT).getThreatPoints();
    }

    /** 写入威胁点数；该实体不支持附件时静默忽略。 */
    public static void setThreat(Entity entity, int value) {
        if (entity == null) return;
        entity.getData(Attachments.THREAT).setThreatPoints(value);
    }

    /** 增加威胁点数，返回增加后的值。 */
    public static int addThreat(Entity entity, int amount) {
        if (entity == null) return 0;
        return entity.getData(Attachments.THREAT).addThreatPoints(amount);
    }

    /** 清空威胁点数（玩家死亡时调用）。 */
    public static void resetThreat(Entity entity) {
        if (entity == null) return;
        entity.getData(Attachments.THREAT).reset();
    }

    /**
     * 击杀一个王庭生物应得的威胁点数：{@code 被击杀者最大生命值 / 5}（向下取整，至少 1）。
     */
    public static int threatFromKill(LivingEntity victim) {
        return Math.max(1, (int) (victim.getMaxHealth() / KILL_THREAT_DIVISOR));
    }

    /**
     * 该实体是否属于王庭阵营。腐化 / 死亡生物也继承 AbstractRottenEntity，不能仅凭基类判断。
     */
    public static boolean isHallCreature(Entity entity) {
        return entity instanceof AbstractRottenEntity rotten
                && rotten.getFaction() == RottenFaction.HALL;
    }
}
