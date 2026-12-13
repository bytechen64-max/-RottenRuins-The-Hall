package org.bytechen.rottenruins.platform.forge.magic;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.api.magic.MagicDamageEvent;
import org.bytechen.rottenruins.api.magic.ManaRestoreEvent;
import org.bytechen.rottenruins.gameplay.magic.stats.MagicStats;
import org.bytechen.rottenruins.overworld.registry.RegisterAttributes;

/**
 * 把<b>属性修饰器</b>接进两个魔法事件的监听器。
 *
 * <p>这是"用属性修饰器改魔法数值"真正生效的地方 —— 两个倍率属性都在这里应用：</p>
 * <ul>
 *   <li>{@link MagicDamageEvent} ← {@code hall:spell_power}（法术伤害 ×它）</li>
 *   <li>{@link ManaRestoreEvent} ← {@code hall:mana_restore}（一切法力回复 ×它）</li>
 * </ul>
 *
 * <p>另外三个属性（{@code max_mana} / {@code mana_regeneration} / {@code magic_slots}）
 * 是"每次求值现算"的量，走 {@code MagicAttributeProvider} → {@code MagicStats} 那条路，不在这里。</p>
 *
 * <h3>怎么在游戏里验证（无需写任何物品）</h3>
 * <pre>
 *   /attribute &#64;s                                  # 确认属性挂上了
 *   /attribute &#64;s hall:spell_power modifier add hall:test_sp 1.0 multiply_total
 *   /attribute &#64;s hall:mana_restore modifier add hall:test_mr 2.0 multiply_total
 *   /attribute &#64;s hall:max_mana modifier add hall:test_mm 500 add
 *   /attribute &#64;s hall:spell_power modifier remove hall:test_sp
 * </pre>
 *
 * <h3>为什么乘在事件上而不是写在物品里</h3>
 * <p>因为属性可以来自任意地方（装备、药水、别的模组的修饰器），而且只在"这一下真的打出去"
 * 的时候才有意义。放在事件上时序也确定：先算法术自己的基值，再乘这里的属性倍率，
 * 别的模组/你的 buff 监听器再叠在更靠后的优先级上。</p>
 *
 * <h3>1.21.1 迁移点</h3>
 * <ul>
 *   <li>事件订阅已切换到 NeoForge。
 *       {@code @Mod.EventBusSubscriber} → {@code @EventBusSubscriber}。</li>
 *   <li><b>注解必须写全限定</b>：{@code bus = EventBusSubscriber.Bus.GAME}
 *       （只写 {@code Bus.GAME} 会报「enum annotation value must be an enum constant」——
 *       批量正则吃掉前缀踩过这个坑，这里按 {@code MagicEventHandlers:40} 的写法对齐）。</li>
 *   <li>{@code MagicDamageEvent#isCanceled()} 删除：该类在 1.21.1（以及 1.20.1）都<b>不是</b>可取消事件
 *       （无 {@code @Cancelable}、无 {@code setCanceled}），那个守卫从来不可能为真。</li>
 *   <li>{@code ManaRestoreEvent} 仍<b>可取消</b>（{@code api/magic/ManaRestoreEvent} 里有 setCanceled），
 *       所以 {@code onManaRestore} 的 {@code isCanceled()} 守卫<b>保留</b>。</li>
 * </ul>
 */
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class MagicAttributeHandlers {

    private MagicAttributeHandlers() {
    }

    /**
     * 法术伤害：乘以增伤倍率 {@code 1 + 分段曲线(通用法强 + 流派法强×0.75)}，曲线见
     * {@link org.bytechen.rottenruins.core.magic.rules.MagicMath#powerCurve}。
     *
     * <p>属性读取与"相加"规则都在 {@link MagicStats#damageMultiplier} 里，这里只乘一次结果，
     * 免得公式散落到多个地方。</p>
     *
     * <p>施法者为 {@code null}（陷阱 / 环境法术）时不动 —— 那种情况没有"谁的法强"可言。</p>
     */
    @SubscribeEvent
    public static void onMagicDamage(MagicDamageEvent event) {
        ServerPlayer caster = event.getCaster();
        if (caster == null) {
            return;
        }
        // 法强已并入 damageMultiplier，这里只取增伤倍率，避免重复相乘。
        double multiplier = MagicStats.damageMultiplier(caster, event.getSpell());
        float amount = event.getAmount() + MagicStats.staffGradeBonus(caster, event.getSpell());
        event.setAmount((float) Math.max(0.0d, amount * Math.max(0.0d, multiplier)));
    }

    /**
     * 法力回复：乘以玩家的 {@code hall:mana_restore}。
     *
     * <p>覆盖全部三种来源：自然回蓝（{@code REGEN}）、击杀回蓝（{@code KILL}）、
     * 主动加蓝（{@code SPELL} / {@code COMMAND} / {@code OTHER}）。</p>
     *
     * <p>数值是 {@code float} 且下游有小数累加器，所以 {@code ×1.5} 得到的是精确的 1.5 倍，
     * 不会被每次取整吃掉（见 {@code ManaAccount#applyRestore}）。</p>
     */
    @SubscribeEvent
    public static void onManaRestore(ManaRestoreEvent event) {
        if (event.isCanceled()) {
            return;
        }
        Player player = event.getPlayer();
        double multiplier = RegisterAttributes.valueOf(player, RegisterAttributes.MANA_RESTORE, 1.0d);
        if (multiplier == 1.0d) {
            return;
        }
        event.multiplyAmount((float) Math.max(0.0d, multiplier));
    }
}
