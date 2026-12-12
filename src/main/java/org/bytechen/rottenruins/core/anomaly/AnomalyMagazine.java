package org.bytechen.rottenruins.core.anomaly;

/**
 * 双弹槽弹匣 —— 纯 Java 的装填/取弹顺序规则，不持有任何游戏对象。
 *
 * <p>弹槽与 {@code anomaly_long_gun.geo.json} 的两组骨骼一一对应：
 * 槽 0 是 A 组（A2 空 / A3 热 / A4 酸 / A5 冷），槽 1 是 B 组（B2~B5 同序）。
 * 两个槽可以装不同类型的弹药（混装），开火时<b>先打空槽 0，再打槽 1</b>，
 * 这样"先装什么先打什么"对玩家是可预期的。</p>
 *
 * <p>不可变：每次装填/发射都返回新的实例，物品层再把它写回 ItemStack 的 NBT，
 * 因此不存在"物品单例里藏着某个玩家的弹匣状态"。</p>
 *
 * @param <K> 弹药标识类型（本模组用 {@code AnomalyType}，core 不引用它）
 */
public final class AnomalyMagazine<K> {

    /** 弹槽数量，与模型骨骼组数一致。 */
    public static final int CHAMBERS = 2;

    private final K first;
    private final K second;

    public AnomalyMagazine(K first, K second) {
        this.first = first;
        this.second = second;
    }

    public static <K> AnomalyMagazine<K> empty() {
        return new AnomalyMagazine<>(null, null);
    }

    /** 指定槽里的弹药；{@code null} 表示空槽。 */
    public K chamber(int index) {
        return switch (index) {
            case 0 -> first;
            case 1 -> second;
            default -> throw new IllegalArgumentException("chamber index out of range: " + index);
        };
    }

    public boolean isEmpty() {
        return first == null && second == null;
    }

    public int loadedCount() {
        return (first == null ? 0 : 1) + (second == null ? 0 : 1);
    }

    /** 第一个空槽的下标；两槽都满时返回 {@code -1}。 */
    public int firstFreeChamber() {
        if (first == null) return 0;
        if (second == null) return 1;
        return -1;
    }

    /** 把弹药装进指定槽（会覆盖该槽原有弹药），返回新的弹匣。 */
    public AnomalyMagazine<K> withChamber(int index, K ammo) {
        return switch (index) {
            case 0 -> new AnomalyMagazine<>(ammo, second);
            case 1 -> new AnomalyMagazine<>(first, ammo);
            default -> throw new IllegalArgumentException("chamber index out of range: " + index);
        };
    }

    /**
     * 取出下一发待射弹药：槽 0 优先，其次槽 1。
     *
     * @return 弹药与扣掉这一发之后的弹匣；空弹匣返回 {@code null}
     */
    public Shot<K> takeNext() {
        if (first != null) return new Shot<>(first, new AnomalyMagazine<>(null, second));
        if (second != null) return new Shot<>(second, new AnomalyMagazine<>(null, null));
        return null;
    }

    /** 一发待射弹药 + 发射后的弹匣快照。 */
    public record Shot<K>(K ammo, AnomalyMagazine<K> rest) {}
}
