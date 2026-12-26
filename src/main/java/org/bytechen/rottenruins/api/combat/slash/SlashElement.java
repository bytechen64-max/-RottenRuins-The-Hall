package org.bytechen.rottenruins.api.combat.slash;

/**
 * 挥砍命中附着的要素种类。这里只声明“种类与语义”，具体爆发伤害、状态效果与粒子由玩法层解释，
 * 不在 API 枚举里引用注册效果（与异常体系同一条约定）。
 *
 * <p>附着量累积到阈值后由引擎触发一次爆发并清零；连续不命中会随时间衰减。
 * 数值见 {@code core/combat/slash/ElementCharge}。</p>
 */
public enum SlashElement {
    /** 不附着。 */
    NONE,
    /** 热：爆发以火焰伤害结算并点燃。 */
    HEAT,
    /** 冷：爆发以冰冻伤害结算并附加缓慢。 */
    COLD,
    /** 纳酸：爆发以魔法伤害结算并附加中毒。 */
    ACID
}
