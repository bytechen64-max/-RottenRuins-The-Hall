package org.bytechen.rottenruins.platform.forge.badge;

import net.minecraft.server.level.ServerPlayer;
import org.bytechen.rottenruins.overworld.registry.RegisterItem;
import org.bytechen.rottenruins.utils.health.HealthModificationEvent;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * 坍缩彩章的当前被动：装备后每次损失生命固定少 2 点。
 *
 * <p>所有入口最终都汇到 {@link HealthModificationEvent}：包括原版
 * {@code LivingEntity.setHealth}、HealthEngine 的 {@code setHealth}、直接写实体数据，
 * 以及 {@code HealthAccess.writeUsingSetter}。仅在目标血量低于当前读数时把参数提高 2，
 * 最高只回到当前血量，不会把减血变成治疗。</p>
 */
public final class CollapsarBadgePassive {
    public static final float FIXED_REDUCTION = 2.0F;

    private CollapsarBadgePassive() {}

    /** HealthEngine 写血前事件：仅在降低血量时调整 setHealth 的目标参数。 */
    public static void onHealthModification(HealthModificationEvent event) {
        if (!event.isDecrease()) return;
        if (!(event.getEntity() instanceof ServerPlayer player) || !isEquipped(player)) return;
        if (player.isCreative() || player.isSpectator()) return;
        event.reduceDecrease(FIXED_REDUCTION);
    }

    private static boolean isEquipped(ServerPlayer player) {
        return CuriosApi.getCuriosInventory(player).resolve()
                .map(handler -> handler.findFirstCurio(RegisterItem.COLLAPSAR_BADGE.get()).isPresent())
                .orElse(false);
    }
}
