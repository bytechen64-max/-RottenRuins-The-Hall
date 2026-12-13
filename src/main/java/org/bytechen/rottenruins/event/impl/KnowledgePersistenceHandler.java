package org.bytechen.rottenruins.event.impl;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.content.item.KnowledgeTome;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * 学识加成（+1 法强 / +1 法术槽）的补结算。
 *
 * <p>玩家死亡重生或换维度时会换一个新的 {@link ServerPlayer} 实体，属性修饰器不一定
 * 一起搬过去，表现就是「学识给的加成突然没了」。使用次数存在玩家持久化数据里，
 * 所以这里按次数重放一遍即可；{@link KnowledgeTome#reapply} 自带去重，不会叠。</p>
 *
 * <p>死亡的时序里新玩家身上的持久化数据可能还没搬运完（直接读自己会读到 0），
 * 因此 {@code Clone} 优先从旧玩家 {@code getOriginal()} 取次数；另外每 100 tick
 * 做一次"缺了才补"的兜底，任何时序差异都能自愈。</p>
 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class KnowledgePersistenceHandler {

    /** 兜底检查间隔（tick）。 */
    private static final int VERIFY_INTERVAL = 100;

    private KnowledgePersistenceHandler() {
    }

    @SubscribeEvent
    public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            KnowledgeTome.reapply(player);
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        Player original = event.getOriginal();
        if (event.getEntity() instanceof ServerPlayer player) {
            KnowledgeTome.reapply(player, original);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            KnowledgeTome.reapply(player);
        }
    }

    /** 复活后的第二次保险：有的版本 Clone 之后属性才最终定型。 */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            KnowledgeTome.reapply(player);
        }
    }

    /** 周期自愈：只在该有的修饰器真的丢了时才补，正常情况下开销可以忽略。 */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
                if (event.getEntity().tickCount % VERIFY_INTERVAL != 0) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player && KnowledgeTome.bonusMissing(player)) {
            KnowledgeTome.reapply(player);
        }
    }
}
