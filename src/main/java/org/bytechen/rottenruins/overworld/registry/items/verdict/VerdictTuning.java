package org.bytechen.rottenruins.overworld.registry.items.verdict;

import me.shedaniel.autoconfig.ConfigHolder;
import org.bytechen.rottenruins.config.ConfigHelper;
import org.bytechen.rottenruins.config.data.SplendidingConfig;

/**
 * 天穹裁决技能组的配置读取点。所有读取都做三重兜底：配置未就绪返回默认值、
 * cloth-autoconfig 解析抛的 {@code Throwable} 就地吞掉（冒到渲染线程会崩整帧）、
 * 总开关关闭时三个技能彻底不触发。
 */
public final class VerdictTuning {

    // ── 默认值：配置不可用时一律回落到"标准档" ──

    /** 冷却秒数的合理区间：0.5 秒（近乎无冷却）~ 30 秒。 */
    /** 倍率类配置的区间：0（关闭该效果）~ 5（极端加强）。 */
    private static final float MAX_SCALE = 5.0f;

    private VerdictTuning() {}

    /** 取配置快照；任何环节不可用都返回 null，由各 getter 回落默认值。 */
    private static SplendidingConfig cfg() {
        try {
            ConfigHolder<SplendidingConfig> holder = ConfigHelper.configHolder;
            if (holder == null) return null;
            return holder.get();
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 读一个布尔开关。
     * <p>泛型签名用 {@code Function<..., Boolean>} 而不是 {@code Predicate}：
     * Java 的自动装箱在 {@code test()} 里会静默拆箱，而配置文件解析可能给出 null，
     * 那就成了一个 {@code NullPointerException} 而不是"回落到默认值"。</p>
     */
    private static boolean flag(java.util.function.Function<SplendidingConfig, Boolean> get,
                                boolean fallback) {
        SplendidingConfig c = cfg();
        if (c == null) return fallback;
        try {
            Boolean v = get.apply(c);
            return v == null ? fallback : v;
        } catch (Throwable t) {
            return fallback;
        }
    }

    private static float scale(java.util.function.Function<SplendidingConfig, Float> get,
                               float fallback, float min, float max) {
        SplendidingConfig c = cfg();
        if (c == null) return fallback;
        try {
            Float v = get.apply(c);
            if (v == null || !Float.isFinite(v)) return fallback;
            return Math.max(min, Math.min(max, v));
        } catch (Throwable t) {
            return fallback;
        }
    }

    // ── 总开关与三个技能开关 ────────────────────────────────────────

    /** 整套技能是否启用。false 时右键退回原版剑行为。 */
    public static boolean skillsEnabled() {
        return flag(c -> c.verdictSkillsEnabled, (true));
    }

    public static boolean beamEnabled() {
        return skillsEnabled() && flag(c -> c.verdictBeamEnabled, (true));
    }

    public static boolean dashEnabled() {
        return skillsEnabled() && flag(c -> c.verdictDashEnabled, (true));
    }

    public static boolean fieldEnabled() {
        return skillsEnabled() && flag(c -> c.verdictFieldEnabled, (true));
    }

    // ── 数值 ────────────────────────────────────────────────────────

    /** 光柱亮度倍率（1.0 = 默认）。 */
    public static float beamBrightness() {
        return scale(c -> c.verdictBeamBrightness, 1.0f, 0f, MAX_SCALE);
    }

    /** 突进距离倍率（1.0 = 地表 12 格）。 */
    public static float dashDistanceScale() {
        return scale(c -> c.verdictDashDistanceScale, 1.0f, 0f, MAX_SCALE);
    }

    /** 领域半径倍率（1.0 = 地表 6 格）。 */
    public static float fieldRadiusScale() {
        return scale(c -> c.verdictFieldRadiusScale, 1.0f, 0f, MAX_SCALE);
    }

    /**
     * 领域出剑提速倍率（&gt;1 更快）。
     * <p>它不改伤害数值（伤害恒定 25+5），只改出剑间隔 —— 见
     * {@code VerdictFieldEntity.SWORD_INTERVAL}。</p>
     */
    public static float fieldRate() {
        return scale(c -> c.verdictFieldRate, 1.0f, 0f, MAX_SCALE);
    }

    /** 共享冷却池的基础冷却（tick）。 */
    public static int baseCooldownTicks() {
        float seconds = scale(c -> c.verdictCooldownSeconds, 1.5f,
                0.5f, 30.0f);
        return Math.max(1, Math.round(seconds * 20f));
    }

    /** 裁决层数的每层增益倍率（0 = 完全关掉层数机制）。 */
    public static float stackScale() {
        return scale(c -> c.verdictStackScale, 1.0f, 0f, MAX_SCALE);
    }

    /** 领域每次出剑同时锁定的目标数上界（1 ~ 6）。 */
    public static final int DEFAULT_FIELD_TARGETS = 3;
    public static final int MIN_FIELD_TARGETS = 1;
    public static final int MAX_FIELD_TARGETS = 6;

    /**
     * 领域每次出剑锁定几个目标。
     *
     * <p>读的是 int 而不是 float 倍率，所以不能复用 {@link #scale}：
     * 它带了 {@code Float} 装箱与范围钳制那套逻辑。这里单独写一遍，
     * 同样保证"配置没就绪 / 解析抛异常 / 值非法"三种情况下都回落到默认值 ——
     * 这个类存在的理由就是把那三种情况挡在调用方之外。</p>
     */
    public static int fieldMaxTargets() {
        SplendidingConfig c = cfg();
        if (c == null) return DEFAULT_FIELD_TARGETS;
        try {
            int v = c.verdictFieldMaxTargets;
            return Math.max(MIN_FIELD_TARGETS, Math.min(MAX_FIELD_TARGETS, v));
        } catch (Throwable t) {
            return DEFAULT_FIELD_TARGETS;
        }
    }
}
