package org.bytechen.rottenruins.utils.health;

import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.utils.health.runtime.HealthController;
import net.minecraft.world.entity.LivingEntity;
import org.slf4j.Logger;

import java.util.List;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 改血引擎的装配入口（从 bccore 整体搬过来的那套字节码分析 / 写入 / 回读校验机制）。
 *
 * <p>引擎本体在 {@link org.bytechen.rottenruins.utils.health.runtime} 与
 * {@link org.bytechen.rottenruins.utils.health.analysis}，原样保留 bccore 的类结构与行为；
 * 这里只提供它需要的 {@link #LOGGER} / {@link #MODID}，并负责一次性的
 * {@link HealthController#bootstrap()}。</p>
 *
 * <p>平台接线（每 tick 的粘性重写）在
 * {@code org.bytechen.rottenruins.platform.forge.health.HealthTickHandler}，所以这个包不依赖 Forge。</p>
 */
public final class HealthEngine {

    public static final String MODID = HallMod.MODID;

    public static final Logger LOGGER = HallMod.LOGGER;

    private static volatile boolean installed;
    private static boolean attempted;
    private static final List<HealthModificationListener> MODIFICATION_LISTENERS = new CopyOnWriteArrayList<>();
    /** 已由引擎手工派发并调整过的 setter 调用，避免原版 setHealth Mixin 再触发一次。 */
    private static final ThreadLocal<Set<LivingEntity>> SETTER_EVENT_GUARD = new ThreadLocal<>();

    @FunctionalInterface
    public interface HealthModificationListener {
        void onHealthModification(HealthModificationEvent event);
    }

    private HealthEngine() {}

    /** 幂等初始化：解析 SRG/官方名映射、构建类字节码来源。 */
    public static synchronized void install() {
        if (attempted) {
            return;
        }
        attempted = true;
        try {
            HealthController.INSTANCE.bootstrap();
            installed = true;
        } catch (Throwable failure) {
            LOGGER.error("[改血引擎] 初始化失败，改血会退化到原版 setHealth", failure);
        }
    }

    public static boolean isInstalled() {
        return installed;
    }

    /** 注册血量修改前事件；服务端与客户端均可调用，监听器自行判断实体与侧别。 */
    public static void addModificationListener(HealthModificationListener listener) {
        if (listener != null && !MODIFICATION_LISTENERS.contains(listener)) {
            MODIFICATION_LISTENERS.add(listener);
        }
    }

    /**
     * 在健康引擎写血前派发修改事件，返回监听器调整后的 setHealth 参数。
     * 事件只观察正常请求，不观察引擎内部为粘性写入做的重试。
     */
    public static float fireModification(LivingEntity entity, float before, float target) {
        if (MODIFICATION_LISTENERS.isEmpty()) return target;
        HealthModificationEvent event = new HealthModificationEvent(entity, before, target);
        for (HealthModificationListener listener : MODIFICATION_LISTENERS) {
            try {
                listener.onHealthModification(event);
            } catch (RuntimeException | LinkageError failure) {
                LOGGER.debug("[改血引擎] 血量修改监听器异常", failure);
            }
        }
        return event.getTarget();
    }

    /** 原版 setter 参数进入监听器前的统一入口；引擎自己的写入与重试不重复派发。 */
    public static float modifySetterArgument(LivingEntity entity, float before, float target) {
        if (HealthController.INSTANCE.isWritingHealth(entity) || isSetterEventGuarded(entity)) {
            return target;
        }
        return fireModification(entity, before, target);
    }

    /**
     * 执行一段已经被引擎修改事件手工处理过的 setter 写入。
     * 仅对当前线程、当前实体生效，离开作用域即恢复。
     */
    public static void runWithSetterEventGuard(LivingEntity entity, Runnable action) {
        Set<LivingEntity> active = SETTER_EVENT_GUARD.get();
        if (active == null) {
            active = Collections.newSetFromMap(new IdentityHashMap<>());
            SETTER_EVENT_GUARD.set(active);
        }
        if (!active.add(entity)) {
            action.run();
            return;
        }
        try {
            action.run();
        } finally {
            active.remove(entity);
            if (active.isEmpty()) SETTER_EVENT_GUARD.remove();
        }
    }

    private static boolean isSetterEventGuarded(LivingEntity entity) {
        Set<LivingEntity> active = SETTER_EVENT_GUARD.get();
        return active != null && active.contains(entity);
    }
}
