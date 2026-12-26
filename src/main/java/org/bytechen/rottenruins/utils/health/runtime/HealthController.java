package org.bytechen.rottenruins.utils.health.runtime;

import com.mojang.logging.LogUtils;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.bytechen.rottenruins.utils.health.HealthEngine;
import org.bytechen.rottenruins.utils.health.analysis.HealthAnalyzer;
import org.bytechen.rottenruins.utils.health.analysis.Names;
import org.bytechen.rottenruins.utils.health.analysis.Sym;
import org.bytechen.rottenruins.utils.health.analysis.WritePlan;
import org.slf4j.Logger;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.WeakHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class HealthController {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int CHECKS_PER_TICK = 64;
    private static final int REWRITES_PER_TICK = 8;
    private static final long RETRY_BUDGET_NANOS = 2_000_000L;

    public static final HealthController INSTANCE = new HealthController();

    private volatile AccessStrength strength = AccessStrength.UNSAFE;
    private volatile boolean enabled = true;
    private volatile boolean allowEscalation = true;
    private volatile boolean allowFallbacks = true;
    private volatile boolean allowMaxHealthFallback = true;
    private volatile boolean allowMirrorSync = true;
    private volatile boolean allowEncodedProbe = true;
    private volatile boolean allowMutator = true;
    private volatile boolean allowRecode = true;
    private volatile int stickyWriteAttempts = 1;

    private volatile int stickyHoldTicks = 1;
    private volatile boolean debug = false;

    private volatile Names names = new Names();
    private volatile ClassByteSource byteSource;
    private volatile PlanApplier applier = new PlanApplier(new Names());

    private final Map<Class<?>, Profile> profiles = new ConcurrentHashMap<>();

    private final Set<Class<?>> reported = ConcurrentHashMap.newKeySet();

    private final Map<LivingEntity, Watch> watches = new WeakHashMap<>();
    private final Map<SynchedEntityData, Watch> trackedData = new WeakHashMap<>();
    private final Set<Watch> pending = new LinkedHashSet<>();
    private volatile boolean observing;
    private final ThreadLocal<Set<LivingEntity>> writing = new ThreadLocal<>();

    private static final class Watch {
        final WeakReference<LivingEntity> entity;
        final RevertWatch.State state;
        final long expiry;
        DamageSource lethalSource;
        float observedWrite = Float.NaN;
        float healStart = Float.NaN;
        float hurtStart = Float.NaN;
        boolean extended;

        Watch(LivingEntity entity, Outcome result, int attempts, int holdTicks) {
            this.entity = new WeakReference<>(entity);
            this.state = new RevertWatch.State(result.requested(), result.before(), attempts, holdTicks);
            this.expiry = entity.level().getGameTime() + Math.max(8L, (long) attempts + holdTicks + 6);
        }
    }

    public record DeferredDeath(LivingEntity entity, DamageSource source) {}

    private HealthController() {}

    public synchronized void bootstrap() {
        Names resolved = NameRegistry.resolve();
        this.names = resolved;
        this.applier = new PlanApplier(resolved);
        this.byteSource = new ClassByteSource(HealthController.class.getClassLoader());
    }

    public void configure(AccessStrength strength, boolean enabled, boolean allowEscalation,
                          boolean allowFallbacks, boolean allowMaxHealthFallback,
                          boolean allowMirrorSync, boolean allowEncodedProbe, boolean allowMutator,
                          boolean allowRecode, int stickyWriteAttempts, int stickyHoldTicks, boolean debug) {
        this.strength = strength == null ? AccessStrength.UNSAFE : strength;
        this.enabled = enabled;
        this.allowEscalation = allowEscalation;
        this.allowFallbacks = allowFallbacks;
        this.allowMaxHealthFallback = allowMaxHealthFallback;
        this.allowMirrorSync = allowMirrorSync;
        this.allowEncodedProbe = allowEncodedProbe;
        this.allowMutator = allowMutator;
        this.allowRecode = allowRecode;
        this.stickyWriteAttempts = Math.max(0, stickyWriteAttempts);
        this.stickyHoldTicks = Math.max(0, stickyHoldTicks);
        this.debug = debug;
    }

    public Names names() { return names; }

    public AccessStrength strength() { return strength; }

    public static final class Profile {
        public final Class<?> type;

        public final Class<?> analyzed;
        public final HealthAnalyzer.Result result;
        public final List<WritePlan> plans;
        public final String failure;

        private volatile WritePlan lastPlan;
        public volatile String lastStrategy = "未使用";

        Profile(Class<?> type, Class<?> analyzed, HealthAnalyzer.Result result, String failure) {
            this.type = type;
            this.analyzed = analyzed == null ? type : analyzed;
            this.result = result;
            this.plans = result == null ? List.of() : result.plans;
            this.failure = failure;
        }

        public boolean viaSuperclass() { return analyzed != type; }

        public boolean resolvable() { return !plans.isEmpty(); }
    }

    public Profile profile(Class<?> type) {
        return profiles.computeIfAbsent(type, this::buildProfile);
    }

    private Profile buildProfile(Class<?> type) {
        ClassByteSource source = byteSource;
        if (source == null) return new Profile(type, type, null, "引擎尚未初始化");

        for (Class<?> parent = type.getSuperclass(); parent != null && LivingEntity.class.isAssignableFrom(parent);
             parent = parent.getSuperclass()) {
            source.findLive(parent);
        }
        BytecodeTarget.Choice choice = BytecodeTarget.choose(type, source);
        if (choice == null) {
            return new Profile(type, type, null,
                    "读不到 " + BytecodeTarget.internalNameOf(type) + ".class 的字节码"
                            + (BytecodeTarget.isHidden(type) ? "（这是隐藏类）" : "")
                            + "，父类链上也找不到可读的类");
        }

        String note = null;
        if (choice.viaSuperclass()) {
            note = "字节码回退到父类 " + choice.analyzed().getName()
                    + "（" + BytecodeTarget.reason(type) + "）";
        }
        return analyzeProfile(type, choice.analyzed(), choice.node(), source, note);
    }

    private Profile analyzeProfile(Class<?> type, Class<?> analyzed, org.objectweb.asm.tree.ClassNode node,
                                   ClassByteSource source, String note) {
        try {
            HealthAnalyzer.Result result = HealthAnalyzer.analyze(node, source, names);
            if (result == null) {
                return new Profile(type, analyzed, null, join(note, "该类的 getHealth() 无法解析（期望名字 "
                        + names.getHealthName + names.getHealthDesc + "）"));
            }
            String failure = result.plans.isEmpty() ? join(note, result.note) : note;
            return new Profile(type, analyzed, result, failure);
        } catch (Throwable e) {
            LOGGER.warn("[改血引擎] 分析 {} 时抛出异常（实际分析的类是 {}）", type.getName(), analyzed.getName(), e);
            return new Profile(type, analyzed, null, join(note, "分析异常: " + e));
        }
    }

    private static String join(String a, String b) {
        if (a == null || a.isEmpty()) return b;
        if (b == null || b.isEmpty()) return a;
        return a + "；" + b;
    }

    public void clearCache() { profiles.clear(); }

    public record Outcome(boolean success, String strategy, float before, float after, float requested) {

        public Outcome(boolean success, String strategy, float before, float after) {
            this(success, strategy, before, after, Float.NaN);
        }

        public boolean partial() {
            return !success && Float.isFinite(before) && Float.isFinite(after) && after != before;
        }

        public String describe() {
            String head = success ? "成功" : partial() ? "部分成功" : "失败";
            String s = head + " [" + strategy + "] " + before + " → " + after;
            if (partial()) s += "（目标 " + requested + "，被目标模组自身的限制挡住）";
            return s;
        }
    }

    public float readHealth(LivingEntity entity) {
        try {
            return entity.getHealth();
        } catch (RuntimeException | LinkageError t) {
            return Float.NaN;
        }
    }

    public float readMaxHealth(LivingEntity entity) {
        try {
            return entity.getMaxHealth();
        } catch (Throwable t) {
            return Float.NaN;
        }
    }

    private float readHealthSettled(LivingEntity entity, float expected) {
        float v = readHealth(entity);
        for (int i = 0; i < 5; i++) {
            if (!Float.isFinite(v) || v == expected) return v;
            Thread.onSpinWait();
            float again = readHealth(entity);
            if (!Float.isNaN(again)) v = again;
        }
        return v;
    }

    public Outcome setHealth(LivingEntity entity, float target) {
        return setHealth(entity, target, true);
    }

    private Outcome setHealth(LivingEntity entity, float target, boolean sticky) {
        if (entity == null || !Float.isFinite(target) || entity.isRemoved() || entity.level().isClientSide()) return new Outcome(false, "无效目标", Float.NaN, Float.NaN);
        if (!(entity.level() instanceof net.minecraft.server.level.ServerLevel level)
                || !level.getServer().isSameThread()) {
            return new Outcome(false, "WRONG_THREAD", Float.NaN, Float.NaN, target);
        }
        float before = readHealth(entity);
        if (!Float.isFinite(before)) return new Outcome(false, "UNREADABLE", before, before, target);
        Set<LivingEntity> active = writing.get();
        if (active == null) {
            active = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
            writing.set(active);
        }
        if (!active.add(entity)) return new Outcome(false, "REENTRANT", before, before, target);
        try {
            // 对外请求先经过血量修改事件；粘性重试（sticky=false）沿用已调整的目标，不重复触发监听器。
            if (sticky) target = HealthEngine.fireModification(entity, before, target);
            if (before == target) {
                if (sticky) forget(entity);
                return new Outcome(true, "ALREADY_SET", before, before, target);
            }
            Outcome written;
            if (enabled) {
                written = writeOnce(entity, target, before);
            } else {
                entity.setHealth(target);
                written = new Outcome(false, "SET_HEALTH_DISABLED", before, before, target);
            }
            float after = readHealthSettled(entity, target);
            boolean reached = !"ROLLBACK_FAILED".equals(written.strategy())
                    && HealthValues.reached(before, target, after);
            Outcome outcome = new Outcome(reached, written.strategy(), before, after, target);
            if (sticky && (after != before || reached)) {
                forget(entity);
                boolean lethalClamp = !"ROLLBACK_FAILED".equals(written.strategy()) && target <= 0.0F
                        && before > 0.0F && HealthValues.lethal(after);
                if (enabled && (reached || lethalClamp) && !entity.dead && !entity.isRemoved()
                        && (stickyWriteAttempts > 0 || stickyHoldTicks > 0)) {
                    watch(entity, reached ? outcome : new Outcome(true, written.strategy(), before, after, after));
                }
            }
            return outcome;
        } finally {
            active.remove(entity);
            if (active.isEmpty()) writing.remove();
        }
    }

    private synchronized void watch(LivingEntity entity, Outcome result) {
        Watch watch = new Watch(entity, result, stickyWriteAttempts, stickyHoldTicks);
        watches.put(entity, watch);
        trackedData.put(entity.getEntityData(), watch);
        pending.add(watch);
        observing = true;
    }

    public synchronized void forget(LivingEntity entity) {
        Watch watch = watches.remove(entity);
        if (watch != null) {
            trackedData.remove(entity.getEntityData());
            pending.remove(watch);
        }
        observing = !pending.isEmpty() || !watches.isEmpty();
    }

    public synchronized void clearWatches() {
        watches.clear();
        trackedData.clear();
        pending.clear();
        observing = false;
    }

    public boolean isObserving() {
        return observing;
    }

    public synchronized void trackLethalRetry(LivingEntity entity, DamageSource source) {
        Watch watch = watches.get(entity);
        if (watch != null && watch.state.target <= 0.0F) watch.lethalSource = source;
    }

    public synchronized void observeSetter(LivingEntity entity, float requested) {
        Watch watch = watches.get(entity);
        if (watch != null && !isWritingHealth(entity)) watch.observedWrite = requested;
    }

    public synchronized void observeDataWrite(SynchedEntityData data, float value) {
        Watch watch = trackedData.get(data);
        LivingEntity entity = watch == null ? null : watch.entity.get();
        if (entity != null && !isWritingHealth(entity)) watch.observedWrite = value;
    }

    public synchronized void observeHealStart(LivingEntity entity) {
        Watch watch = watches.get(entity);
        if (watch != null && !isWritingHealth(entity)) watch.healStart = readHealth(entity);
    }

    public synchronized void observeHealEnd(LivingEntity entity) {
        Watch watch = watches.get(entity);
        if (watch != null && !isWritingHealth(entity) && readHealth(entity) > watch.healStart) forget(entity);
    }

    public synchronized void observeHurtStart(LivingEntity entity) {
        Watch watch = watches.get(entity);
        if (watch != null && !isWritingHealth(entity)) watch.hurtStart = readHealth(entity);
    }

    public synchronized void observeHurtEnd(LivingEntity entity) {
        Watch watch = watches.get(entity);
        if (watch != null && !isWritingHealth(entity) && readHealth(entity) < watch.hurtStart) forget(entity);
    }

    /** 当前线程是否正在由本引擎写入该实体；原版 setter 参数钩子据此避免二次派发。 */
    public boolean isWritingHealth(LivingEntity entity) {
        Set<LivingEntity> active = writing.get();
        return active != null && active.contains(entity);
    }

    private Outcome writeOnce(LivingEntity entity, float target, float before) {
        Profile profile = profile(entity.getClass());
        WritePlan preferred = profile.lastPlan;
        if (preferred != null) {
            Outcome cached = tryPlan(entity, profile, preferred, target, before);
            if (cached != null) return cached;
            profile.lastPlan = null;
        }
        for (int i = 0; i < Math.min(profile.plans.size(), 8); i++) {
            WritePlan plan = profile.plans.get(i);
            if (plan == preferred) continue;
            Outcome result = tryPlan(entity, profile, plan, target, before);
            if (result != null) return result;
        }

        if (!allowFallbacks) {
            return new Outcome(false, "无可用的写入方案", before, readHealth(entity));
        }

        if (profile.result != null) {
            try (WriteJournal journal = new WriteJournal()) {
                int written = applier.mapSweep(entity, profile.result.returns, profile.result.declaringClass,
                        entity.getClass().getClassLoader(), before, target, journal);
                if (written > 0 && HealthValues.reached(before, target, readHealthSettled(entity, target))) {
                    journal.commit();
                    profile.lastStrategy = "MAP_SWEEP";
                    return new Outcome(true, profile.lastStrategy, before, readHealth(entity));
                }
                if (!journal.rollback()) return rollbackFailed(entity, before, target);
            }
        }

        if (allowEncodedProbe) {
            String detail = encodedProbe(entity, target, before);
            if (detail != null) {
                profile.lastStrategy = "ENCODED_PROBE " + detail;
                return new Outcome(true, profile.lastStrategy, before, readHealth(entity));
            }
        }

        try (WriteJournal journal = new WriteJournal()) {
            if (writeParentHealthField(entity, target, journal)) {
                float afterField = readHealthSettled(entity, target);
                if (HealthValues.reached(before, target, afterField)) {
                    journal.commit();
                    profile.lastStrategy = "PARENT_HEALTH_FIELD";
                    return new Outcome(true, profile.lastStrategy, before, afterField);
                }
            }
            if (!journal.rollback()) return rollbackFailed(entity, before, target);
        }

        if (!additiveSetHealth.contains(entity.getClass())) {
            float setterBefore = readHealth(entity);
            try {
                entity.setHealth(target);
            } catch (Throwable ignored) {
            }
            float after = readHealthSettled(entity, target);
            SetHealthSemantics.Verdict verdict = SetHealthSemantics.judge(setterBefore, target, after);
            if (verdict == SetHealthSemantics.Verdict.ADDITIVE) {
                additiveSetHealth.add(entity.getClass());
            }
            if (HealthValues.reached(before, target, after)) {
                profile.lastStrategy = "SET_HEALTH";
                return new Outcome(true, profile.lastStrategy, before, after);
            }
            if (entity.dead || entity.isRemoved() || target <= 0.0F && HealthValues.lethal(after)
                    || (before > target ? after < target : after > target)) {
                return new Outcome(false, "SET_HEALTH_PARTIAL", before, after, target);
            }
        }

        if (allowRecode) {
            Outcome o = recode(entity, target, readHealth(entity));
            if (o != null) return o;
        }

        if (allowMutator) {
            MutatorDriver.Result m = mutator(entity, target, readHealth(entity));
            if (m != null) {
                profile.lastStrategy = "MUTATOR " + m.method() + " / " + m.mode();
                if (m.success() || !m.partial() || entity.dead || entity.isRemoved()
                        || (before > target ? m.after() <= target : m.after() >= target)) {
                    return new Outcome(m.success(), profile.lastStrategy, before, m.after(), target);
                }
            }
        }

        if (fieldScan(entity, target, readHealth(entity))) {
            profile.lastStrategy = "FIELD_SCAN";
            return new Outcome(true, profile.lastStrategy, before, readHealth(entity));
        }

        if (allowMaxHealthFallback && maxHealthFallback(entity, target, readHealth(entity))) {
            profile.lastStrategy = "MAX_HEALTH";
            return new Outcome(true, profile.lastStrategy, before, readHealth(entity));
        }

        profile.lastStrategy = "全部失败（getHealth 声明于 " + (profile.result == null ? "?" : profile.result.declaringClass) + "）";
        return new Outcome(false, "所有策略均未生效", before, readHealth(entity));
    }

    public synchronized List<DeferredDeath> tickServer() {
        if (pending.isEmpty()) return List.of();
        List<DeferredDeath> deaths = new ArrayList<>();
        int checks = Math.min(CHECKS_PER_TICK, pending.size());
        int rewrites = 0;
        long start = System.nanoTime();
        for (int i = 0; i < checks; i++) {
            if (rewrites >= REWRITES_PER_TICK || System.nanoTime() - start >= RETRY_BUDGET_NANOS) break;
            var iterator = pending.iterator();
            if (!iterator.hasNext()) break;
            Watch watch = iterator.next();
            iterator.remove();
            LivingEntity entity = watch.entity.get();
            if (entity == null || watches.get(entity) != watch) continue;
            if (entity.isRemoved() || entity.dead || entity.level().getGameTime() > watch.expiry) {
                forget(entity);
                continue;
            }

            float health = readHealth(entity);
            boolean observedReset = Float.isFinite(health) && watch.observedWrite == health
                    && health == watch.state.revertValue;
            watch.observedWrite = Float.NaN;
            if (observedReset && !watch.extended && stickyHoldTicks > 0) {
                watch.state.holdTicksLeft = (int) Math.min(Integer.MAX_VALUE, (long) watch.state.holdTicksLeft + 2);
                watch.extended = true;
            }
            RevertWatch.Decision decision = RevertWatch.step(watch.state, health);
            switch (decision.action()) {
                case DONE, GIVE_UP, FORGET -> forget(entity);
                case STABLE_WAIT -> pending.add(watch);
                case REWRITE, HOLD_EXPIRED -> {
                    rewrites++;
                    Outcome result = setHealth(entity, watch.state.target, false);
                    if (watch.lethalSource != null && !entity.dead && !entity.isRemoved()
                            && HealthValues.lethal(result.after())) {
                        deaths.add(new DeferredDeath(entity, watch.lethalSource));
                    }
                    if (watch == watches.get(entity)) pending.add(watch);
                    if (debug && !result.success()) {
                        LOGGER.debug("Deferred health write failed: {}", result.describe());
                    }
                }
            }
        }
        observing = !pending.isEmpty() || !watches.isEmpty();
        return deaths;
    }

    private Outcome tryPlan(LivingEntity entity, Profile profile, WritePlan plan, float target, float before) {
        for (AccessStrength access = strength; access != null;
             access = allowEscalation ? FieldAccess.escalate(access) : null) {
            try (WriteJournal journal = new WriteJournal()) {
                int mirrors;
                try {
                    mirrors = applier.apply(plan, entity, target, access, before, allowMirrorSync, journal);
                } catch (RuntimeException | LinkageError failure) {
                    LOGGER.debug("Health write candidate failed: {}", plan, failure);
                    mirrors = -1;
                }
                if (mirrors >= 0) {
                    float after = readHealthSettled(entity, target);
                    if (HealthValues.reached(before, target, after) || entity.dead || entity.isRemoved()) {
                        journal.commit();
                        profile.lastPlan = plan;
                        profile.lastStrategy = "ANALYZED/" + access + " " + plan.describe() + " (mirrors=" + mirrors + ")";
                        return new Outcome(HealthValues.reached(before, target, after), profile.lastStrategy, before, after);
                    }
                }
                if (!journal.rollback()) return rollbackFailed(entity, before, target);
            }
        }
        return null;
    }

    private Outcome rollbackFailed(LivingEntity entity, float before, float target) {
        LOGGER.warn("Health write rollback incomplete for {}", entity.getType());
        return new Outcome(false, "ROLLBACK_FAILED", before, readHealth(entity), target);
    }

    public Outcome addHealth(LivingEntity entity, float delta) {        float before = readHealth(entity);
        if (Float.isNaN(before)) return new Outcome(false, "读取血量失败", Float.NaN, Float.NaN);
        return setHealth(entity, Math.max(0f, before + delta));
    }

    private String encodedProbe(LivingEntity entity, float target, float before) {
        if (HealthValues.reached(before, target, readHealth(entity))) return null;

        for (ContainerHit hit : containerHits(entity)) {
            Object value = hit.value();
            if (value == null || hit.key() == null) continue;
            if (!EncodedValueWriter.supported(value)) continue;
            EncodedValueWriter.Codec codec = (hit.raw() instanceof Map<?, ?>)
                    ? EncodedValueWriter.codecForMap(value, hit.raw(), hit.key())
                    : (hit.raw() instanceof NodeContainer nc)
                    ? EncodedValueWriter.codecFor(value, nc, nc.findByKey(hit.key()))
                    : null;
            String tag = hit.display() + "[" + keyName(hit.key()) + "]";
            String done = runProbe(entity, codec, tag, before, target);
            if (done != null) return done;
        }
        return null;
    }

    private String runProbe(LivingEntity entity, EncodedValueWriter.Codec codec, String tag, float before, float want) {
        if (codec == null) return null;
        String full = tag + " " + codec.desc;
        boolean ok = EncodedValueWriter.write(codec, () -> readHealth(entity), want,
                null);
        if (!ok) return null;
        float after = readHealthSettled(entity, want);
        if (HealthValues.reached(before, want, after)) return full + " → " + want;

        return null;
    }

    private List<Object> keyCandidates(LivingEntity entity) {
        List<Object> keys = new ArrayList<>(5);
        keys.add(entity);
        try {
            UUID uuid = entity.getUUID();
            if (uuid != null) {
                keys.add(uuid);
                keys.add(uuid.toString());
            }
        } catch (Throwable ignored) {
        }
        try {
            keys.add(entity.getId());
        } catch (Throwable ignored) {
        }
        try {
            keys.add(entity.getStringUUID());
        } catch (Throwable ignored) {
        }
        return keys;
    }

    private static String keyName(Object key) {
        if (key instanceof LivingEntity e) return e.getName().getString();
        String s = String.valueOf(key);
        return s.length() > 12 ? s.substring(0, 12) + "…" : s;
    }

    private MutatorDriver.Result mutator(LivingEntity entity, float target, float before) {
        ClassByteSource source = byteSource;
        if (source == null) return null;
        ClassLoader loader = entity.getClass().getClassLoader();

        List<Object> holders = holderCandidates(entity);

        List<Class<?>> searchIn = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (ContainerHit hit : containerHits(entity)) {
            if (seen.add(hit.owner().getName())) searchIn.add(hit.owner());
        }
        for (Class<?> c : MutatorFinder.referencedClasses(entity.getClass(), source, loader)) {
            if (seen.add(c.getName())) searchIn.add(c);
        }
        for (Object holder : holders) {
            for (Class<?> c : MutatorFinder.referencedClasses(holder.getClass(), source, loader)) {
                if (seen.add(c.getName())) searchIn.add(c);
            }
        }

        for (Class<?> owner : searchIn) {
            List<MutatorFinder.Candidate> candidates = MutatorFinder.find(owner, entity.getClass(), source);
            if (candidates.isEmpty()) continue;

            MutatorDriver.Result r = MutatorDriver.drive(entity, holders, () -> readHealth(entity),
                    candidates, target,
                    null, null);
            if (r != null) {
                boolean wrongWay = r.mode() != null && r.mode().contains("方向错误");
                if (wrongWay) {
                    return r;
                }
                return r;
            }
        }
        return null;
    }

    private List<Object> holderCandidates(LivingEntity entity) {
        List<Object> out = new ArrayList<>();
        out.add(entity);
        for (Class<?> c = entity.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.isSynthetic()) continue;
                    Class<?> t = f.getType();
                    if (t.isPrimitive() || t == String.class || t.isArray()) continue;
                    String tn = t.getName();
                    if (tn.startsWith("java.") || tn.startsWith("javax.") || tn.startsWith("net.minecraft.")
                            || tn.startsWith("net.minecraftforge.")) continue;
                    Object v;
                    try {
                        f.setAccessible(true);
                        v = f.get(entity);
                    } catch (Throwable ignored) {
                        continue;
                    }
                    if (v != null) out.add(v);
                }
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    private final Set<Class<?>> additiveSetHealth = ConcurrentHashMap.newKeySet();

    private Outcome recode(LivingEntity entity, float target, float before) {
        ClassByteSource source = byteSource;
        if (source == null) return null;

        for (ContainerHit hit : containerHits(entity)) {
            Class<?> storage = hit.owner();
            Recoder.Container container = Recoder.containerOf(hit.raw());
            if (container == null || hit.key() == null || hit.value() == null) continue;

            Recoder.Recipe recipe = Recoder.find(hit.value(), storage, source, before,
                    null);
            if (recipe == null) continue;
            Recoder.Result res = Recoder.write(container, hit.key(), recipe, target,
                    () -> readHealth(entity), null);
            if (res == null) continue;
            float after = readHealthSettled(entity, target);
            if (HealthValues.reached(before, target, after)) {

                return new Outcome(true, "RECODE " + res.recipe(), before, after);
            }
        }
        return null;
    }

    private static Object readStaticField(Class<?> owner, String name) {
        for (Class<?> c = owner; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Field f = c.getDeclaredField(name);
                if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) return null;
                f.setAccessible(true);
                return f.get(null);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private record ContainerHit(Class<?> owner, String field, Object raw, Object key, Object value) {
        String display() { return owner.getSimpleName() + "." + field; }
    }

    private List<ContainerHit> containerHits(LivingEntity entity) {
        List<ContainerHit> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        Profile profile = profile(entity.getClass());
        ClassLoader loader = entity.getClass().getClassLoader();
        List<Object> keys = keyCandidates(entity);

        for (WritePlan plan : profile.plans) {
            for (MutatorFinder.Store store : MutatorFinder.storesIn(plan)) {
                if (!seen.add(store.key())) continue;
                Class<?> storage = MemberResolver.load(store.owner(), loader);
                if (storage == null) continue;
                Object raw = readStaticField(storage, store.field());
                if (raw == null) continue;
                Object[] kv = firstValue(raw, keys);
                out.add(new ContainerHit(storage, store.field(), raw, kv[0], kv[1]));
            }
        }

        if (profile.result != null) {
            for (Class<?> owner : PlanApplier.ownerClasses(profile.result.returns,
                    profile.result.declaringClass, loader)) {
                for (NodeContainer nc : NodeContainer.scanStatic(owner)) {
                    String name = nc.name;
                    if (!seen.add(owner.getName() + "#" + name)) continue;
                    Object[] kv = firstValue(nc, keys);
                    out.add(new ContainerHit(owner, name, nc, kv[0], kv[1]));
                }
                for (PlanApplier.NamedMap nm : PlanApplier.candidateMaps(owner)) {
                    if (!seen.add(owner.getName() + "#" + nm.name())) continue;
                    Object[] kv = firstValue(nm.map(), keys);
                    out.add(new ContainerHit(owner, nm.name(), nm.map(), kv[0], kv[1]));
                }
            }
        }

        for (NodeContainer nc : NodeContainer.scanInstance(entity)) {
            if (!seen.add(entity.getClass().getName() + "#" + nc.name)) continue;
            Object[] kv = firstValue(nc, keys);
            out.add(new ContainerHit(entity.getClass(), nc.name, nc, kv[0], kv[1]));
        }
        for (InstanceContainer ic : instanceMaps(entity)) {
            if (!seen.add(entity.getClass().getName() + "#" + ic.name())) continue;
            Object[] kv = firstValue(ic.value(), keys);
            out.add(new ContainerHit(entity.getClass(), ic.name(), ic.value(), kv[0], kv[1]));
        }
        return out;
    }

    private record InstanceContainer(String name, Object value) {}

    private List<InstanceContainer> instanceMaps(LivingEntity entity) {
        List<InstanceContainer> out = new ArrayList<>();
        for (Class<?> c = entity.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.isSynthetic()) continue;
                    if (!Map.class.isAssignableFrom(f.getType())) continue;
                    java.lang.reflect.Field raw = f;
                    raw.setAccessible(true);
                    Object v;
                    try {
                        v = raw.get(entity);
                    } catch (Throwable t) {
                        continue;
                    }
                    if (v != null) out.add(new InstanceContainer(c.getSimpleName() + "." + f.getName(), v));
                }
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    private Object[] firstValue(Object container, List<Object> keys) {
        for (Object key : keys) {
            Object v = containerValue(container, key);
            if (v != null) return new Object[]{key, v};
        }
        return new Object[]{null, null};
    }

    private Object containerValue(Object container, Object key) {
        if (container == null || key == null) return null;
        if (container instanceof Map<?, ?> m) {
            try {
                return m.get(key);
            } catch (Throwable t) {
                return null;
            }
        }
        if (container instanceof NodeContainer nc) {
            try {
                return nc.valueOf(nc.findByKey(key));
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
    }

    public List<String> capability(LivingEntity entity) {
        List<String> out = new ArrayList<>();
        Class<?> actual = entity.getClass();
        Profile profile = profile(actual);
        float reading = readHealth(entity);

        out.add("实体: " + entity.getName().getString() + "   (" + actual.getName() + ")");
        out.add("有效血量 = " + reading + "   上限 = " + readMaxHealth(entity));
        if (BytecodeTarget.isHidden(actual)) {
            out.add("字节码: 隐藏类（defineHiddenClass），读不到 .class 资源");
        }
        if (profile.viaSuperclass()) {
            out.add("字节码回退: 已改用父类 " + profile.analyzed.getName());
        }
        out.add(profile.resolvable()
                ? "✔ ANALYZED: " + profile.plans.get(0).describe()
                : "· ANALYZED: 无精确方案（" + profile.failure + "）");

        List<ContainerHit> hits = containerHits(entity);
        if (hits.isEmpty()) {
            out.add("存储容器: 没找到（静态与实例字段里都没有形状匹配的容器）");
        } else {
            for (ContainerHit h : hits) {
                Object v = h.value();
                out.add("存储容器: " + h.display() + "  →  "
                        + (v == null ? "这张表里没有该实体" : "值=" + brief(v)));
            }
        }

        ClassByteSource source = byteSource;
        List<String> routes = new ArrayList<>();
        if (profile.resolvable()) routes.add("ANALYZED（精确方案）");
        for (ContainerHit h : hits) {
            if (h.value() == null || source == null) continue;
            if (h.value() instanceof Number) routes.add("MAP_SWEEP（值是数字）");
            if (EncodedValueWriter.supported(h.value())) routes.add("ENCODED_PROBE（值是" + brief(h.value()) + "）");
            List<MutatorFinder.Candidate> cands =
                    MutatorFinder.find(h.owner(), h.field(), actual, source);
            if (!cands.isEmpty()) {
                routes.add("MUTATOR（可借 " + cands.size() + " 个原语，首选 "
                        + cands.get(0).display() + "）");
            }
            Recoder.Recipe recipe = Recoder.find(h.value(), h.owner(), source, reading, null);
            if (recipe != null) routes.add("RECODE（配方 " + recipe.describe() + "，一次到位）");
        }

        if (source != null) {
            boolean setHealthDoubtful = additiveSetHealth.contains(actual);
            Set<String> scanned = new LinkedHashSet<>();
            for (ContainerHit h : hits) scanned.add(h.owner().getName());
            List<Class<?>> wide = new ArrayList<>(
                    MutatorFinder.referencedClasses(actual, source, actual.getClassLoader()));
            for (Object holder : holderCandidates(entity)) {
                wide.addAll(MutatorFinder.referencedClasses(holder.getClass(), source, actual.getClassLoader()));
            }
            for (Class<?> owner : wide) {
                if (!scanned.add(owner.getName())) continue;
                List<MutatorFinder.Candidate> cands = MutatorFinder.find(owner, actual, source);
                if (cands.isEmpty()) continue;
                routes.add("MUTATOR·宽松（" + owner.getSimpleName() + " 可借 " + cands.size()
                        + " 个原语，首选 " + cands.get(0).display() + "）");
            }
            if (setHealthDoubtful) {
                routes.add("SET_HEALTH 已排除（该类的 setHealth 是加血语义）");
            }
        }
        if (routes.isEmpty()) {
            out.add("预计: 改不动 —— 没找到容器 / 值形态不支持 / 凑不出配方与原语");
        } else {
            out.add("预计路线: " + String.join("  |  ", new LinkedHashSet<>(routes)));
        }
        return out;
    }

    private static String brief(Object v) {
        String s = String.valueOf(v);
        return s.length() > 48 ? s.substring(0, 48) + "…" : s;
    }

    private boolean fieldScan(LivingEntity entity, float target, float current) {
        float maxHealth = readMaxHealth(entity);
        List<Field> candidates = new ArrayList<>();
        for (Class<?> c = entity.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                Class<?> t = f.getType();
                if (t != float.class && t != double.class && t != int.class && t != long.class) continue;
                try {
                    f.setAccessible(true);
                } catch (Throwable ignored) {
                }
                Object v = null;
                try {
                    v = f.get(entity);
                } catch (Throwable ignored) {
                    continue;
                }
                if (!(v instanceof Number n)) continue;
                double d = n.doubleValue();
                boolean direct = Math.abs(d - current) < 0.05;
                boolean inverted = !Float.isNaN(maxHealth) && Math.abs(d - (maxHealth - current)) < 0.05;
                if (direct || inverted) candidates.add(f);
            }
        }
        if (candidates.isEmpty()) return false;

        for (Field f : candidates) {
            Object original;
            try {
                original = f.get(entity);
            } catch (Throwable t) {
                continue;
            }
            if (!(original instanceof Number n)) continue;
            double d = n.doubleValue();
            double[] attempts = Math.abs(d - current) < 0.05
                    ? new double[]{target, maxHealth - target}
                    : new double[]{maxHealth - target, target};
            for (double value : attempts) {
                if (!writeField(entity, f, value)) continue;
                float after = readHealth(entity);
                if (HealthValues.reached(current, target, after)) return true;
                if (!FieldAccess.restore(f.getDeclaringClass(), f.getName(),
                        org.objectweb.asm.Type.getDescriptor(f.getType()), entity, original)) {
                    return false;
                }
            }
        }
        return false;
    }

    private boolean writeField(LivingEntity entity, Field f, double value) {
        Class<?> type = f.getType();
        String desc = type == float.class ? "F" : type == double.class ? "D"
                : type == int.class ? "I" : "J";
        AccessStrength s = strength;
        while (s != null) {
            if (FieldAccess.write(f.getDeclaringClass(), f.getName(), desc, entity, value, s)) return true;
            s = allowEscalation ? FieldAccess.escalate(s) : null;
        }
        return false;
    }

    private boolean maxHealthFallback(LivingEntity entity, float target, float current) {
        float max = readMaxHealth(entity);
        if (!Float.isFinite(max) || Math.abs(max - current) > 0.05f) return false;
        AttributeInstance attribute = entity.getAttribute(Attributes.MAX_HEALTH);
        if (attribute == null) return false;
        double before = attribute.getBaseValue();
        boolean committed = false;
        try {
            attribute.setBaseValue(Math.max(1.0, before - ((double) current - target)));
            committed = HealthValues.reached(current, target, readHealth(entity));
            return committed;
        } catch (RuntimeException | LinkageError failure) {
            LOGGER.debug("Maximum health fallback failed", failure);
            return false;
        } finally {
            if (!committed && attribute.getBaseValue() != before) attribute.setBaseValue(before);
        }
    }

    public List<String> probe(LivingEntity entity) {
        List<String> out = new ArrayList<>();
        out.add("实体: " + entity.getName().getString() + "   (" + entity.getClass().getName() + ")");
        out.add("有效血量 getHealth() = " + readHealth(entity)
                + "   上限 getMaxHealth() = " + readMaxHealth(entity));
        out.add("注入成员名: getHealth=" + names.getHealthName + names.getHealthDesc
                + "  setHealth=" + names.setHealthName + names.setHealthDesc);

        ClassByteSource source = byteSource;
        out.add("字节码源: " + (source == null ? "未初始化 ✗" : "就绪 ✔"));

        Class<?> actual = entity.getClass();
        String internal = BytecodeTarget.internalNameOf(actual);
        boolean bytesOk = source != null && source.find(internal) != null;
        if (bytesOk) {
            out.add("读取 " + internal + ".class : 成功 ✔");
        } else if (BytecodeTarget.isHidden(actual)) {
            out.add("读取 " + internal + ".class : 失败 ✗ —— 这是**隐藏类**"
                    + "（MethodHandles.Lookup.defineHiddenClass 定义，不注册进任何类加载器，没有 .class 资源）");
        } else {
            out.add("读取 " + internal + ".class : 失败 ✗（跨模组类加载有问题）");
        }

        Profile profile = profile(actual);
        if (profile.viaSuperclass()) {
            out.add("字节码回退: 本类是隐藏类，已改用父类 " + profile.analyzed.getName() + " 的字节码分析");
            out.add("   └ 注意：本类可能覆写了 getHealth()，父类方案不一定命中；");
            out.add("     写入后会回读校验，不符即判定失败并还原（这正是下面「试改」那一行在做的事）");
        }
        if (profile.result == null) {
            out.add("逆向: 失败 —— " + profile.failure);
        } else {
            for (String line : profile.result.describe().split("\n")) out.add(line);
        }
        out.add("最近一次策略: " + profile.lastStrategy);

        int idx = 0;
        for (WritePlan plan : profile.plans) {
            if (plan.loc != WritePlan.Loc.MAP_ENTRY) { idx++; continue; }
            ClassLoader loader = actual.getClassLoader();
            try {
                ValueEvaluator ev = new ValueEvaluator(entity);
                Object map = ev.eval(plan.mapExpr);
                Object key = ev.eval(plan.keyExpr);
                Class<?> owner = MemberResolver.load(plan.mapExpr.owner, loader);
                out.add("方案 #" + idx + " 的 Map: " + map + "  key=" + key
                        + "  当前值=" + (map instanceof Map<?, ?> mm ? mm.get(key) : "?"));
                if (owner != null) {
                    for (PlanApplier.NamedMap candidate : PlanApplier.candidateMaps(owner)) {
                        String value = candidate.map() instanceof Map<?, ?> cm ? String.valueOf(cm.get(key)) : "?";
                        out.add("   候选表 " + candidate.name() + " = " + candidate.map()
                                + "   该实体当前值 = " + value
                                + (candidate.map() == map ? "   ← 就是主表" : ""));
                    }
                }
            } catch (Throwable t) {
                out.add("方案 #" + idx + " 求值失败: " + t);
            }
            idx++;
        }

        float before = readHealth(entity);
        if (!Float.isNaN(before)) {
            Outcome outcome = writeOnce(entity, Math.max(0f, before - 1f), before);
            out.add("试改 " + before + " → " + Math.max(0f, before - 1f) + " : " + outcome.describe());
            writeOnce(entity, before, readHealth(entity));
            out.add("已还原为 " + readHealth(entity));
        }
        return out;
    }

    public String describe(Class<?> type) {
        Profile p = profile(type);
        StringBuilder sb = new StringBuilder();
        sb.append("实体类: ").append(type.getName()).append('\n');
        sb.append("  最近策略: ").append(p.lastStrategy).append('\n');
        if (p.result == null) {
            sb.append("  逆向结果: 无（").append(p.failure).append("）");
            return sb.toString();
        }
        sb.append(p.result.describe());
        return sb.toString();
    }
    private static boolean writeParentHealthField(LivingEntity entity, float target, WriteJournal journal) {
        java.lang.reflect.Method getter;
        try {
            getter = entity.getClass().getMethod("getHealth");
        } catch (Throwable t) {
            return false;
        }
        if (getter.getDeclaringClass() != LivingEntity.class) {
            return false;
        }
        try {
            for (java.lang.reflect.Field field : LivingEntity.class.getDeclaredFields()) {
                if (field.getType() == float.class
                        && (field.getName().equals("health") || field.getName().equals("f_20916_"))) {
                    field.setAccessible(true);
                    Object previous = field.get(entity);
                    journal.record(() -> FieldAccess.restore(LivingEntity.class, field.getName(), "F", entity, previous));
                    field.setFloat(entity, target);
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

}
