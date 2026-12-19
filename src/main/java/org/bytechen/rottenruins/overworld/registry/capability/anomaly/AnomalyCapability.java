package org.bytechen.rottenruins.overworld.registry.capability.anomaly;

import java.util.EnumMap;
import org.bytechen.rottenruins.event.impl.AnomalyTriggerEvent;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.core.anomaly.AnomalyState;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyTimer;
import org.bytechen.rottenruins.overworld.registry.capability.base.AbstractCapability;
import org.bytechen.rottenruins.overworld.registry.capability.base.IModCapability;
import org.bytechen.rottenruins.platform.forge.anomaly.AnomalyDamageInbox;
import org.bytechen.rottenruins.platform.forge.anomaly.AnomalyEffects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;

public class AnomalyCapability extends AbstractCapability<AnomalyCapability> implements IModCapability {

    // 衰减延迟比叠加冷却多 1 tick，避免同刻衰减抵消刚叠加的进度。
    private final AnomalyState<AnomalyType> state =
            new AnomalyState<>(AnomalyType.class, AnomalyType::getMaxProgress,
                    61, 20);
    private final AnomalyDamageInbox damageInbox = new AnomalyDamageInbox();
    private final EnumMap<AnomalyType, Long> nextAdd = new EnumMap<>(AnomalyType.class);
    private final EnumMap<AnomalyType, Long> immuneUntil = new EnumMap<>(AnomalyType.class);
    private final EnumMap<AnomalyTimer, Long> timers = new EnumMap<>(AnomalyTimer.class);
    private boolean syncedNonEmpty;

    public AnomalyState<AnomalyType> state() { return state; }
    public AnomalyDamageInbox damageInbox() { return damageInbox; }

    public int getProgress(AnomalyType type) {
        return state.get(type);
    }

    public void setProgress(AnomalyType type, int value) {
        boolean wasZero = state.get(type) == 0;
        state.set(type, value);
        if (wasZero && value > 0 && type == AnomalyType.COLLAPSE) {
            timers.put(AnomalyTimer.COLLAPSE_NEXT, 0L);
        }
    }

    public boolean hasAnyAnomaly() {
        return state.hasAny();
    }

    public boolean hasAnomaly(AnomalyType type) {
        return getProgress(type) > 0;
    }

    public void clearAll() {
        state.clear();
        nextAdd.clear();
        immuneUntil.clear();
        timers.clear();
    }

    public boolean addProgress(LivingEntity entity, AnomalyType type, int amount) {
        return addProgress(entity, type, amount, false);
    }

    public boolean forceAddProgress(LivingEntity entity, AnomalyType type, int amount) {
        return addProgress(entity, type, amount, true);
    }

    private boolean addProgress(LivingEntity entity, AnomalyType type, int amount, boolean force) {
        if (amount <= 0 || entity.level().isClientSide()) return false;
        if (entity instanceof Player player && (player.isCreative() || player.isSpectator())) return false;
        long now = entity.level().getGameTime();
        boolean wasZero = state.get(type) == 0;
        if (!force) {
            if (hasAdaptation(entity, type)) return false;
            if (nextAdd.getOrDefault(type, 0L) > now) return false;
            if (wasZero && activeTypes() >= slotCap(entity)) return false;
        }
        nextAdd.put(type, now + 60);
        if (wasZero && type == AnomalyType.COLLAPSE) {
            timers.put(AnomalyTimer.COLLAPSE_NEXT, now + 600L);
        }
        if (state.add(type, amount)) {
            trigger(entity, type);
        }
        return true;
    }

    private int activeTypes() {
        int active = 0;
        for (AnomalyType type : AnomalyType.values()) {
            if (state.get(type) > 0) active++;
        }
        return active;
    }

    private static int slotCap(LivingEntity entity) {
        float size = Math.max(entity.getBbWidth(), entity.getBbHeight());
        if (size >= 2.5F) return 4;
        if (size >= 1.2F) return 2;
        return 1;
    }

    public boolean hasAdaptation(LivingEntity entity, AnomalyType type) {
        long now = entity.level().getGameTime();
        if (immuneUntil.getOrDefault(type, 0L) > now) return true;
        MobEffect effect = AnomalyEffects.adaptation(type);
        return effect != null && entity.hasEffect(effect);
    }

    public void grantAdaptation(LivingEntity entity, AnomalyType type, int durationTicks) {
        if (durationTicks <= 0) return;
        long now = entity.level().getGameTime();
        immuneUntil.put(type, now + durationTicks);
        MobEffect effect = AnomalyEffects.adaptation(type);
        if (effect != null) {
            entity.addEffect(new MobEffectInstance(effect, durationTicks, 0, false, true, true));
        }
    }

    public long timer(AnomalyTimer timer) {
        return timers.getOrDefault(timer, 0L);
    }

    public void setTimer(AnomalyTimer timer, long until) {
        if (until <= 0L) {
            timers.remove(timer);
        } else {
            timers.put(timer, until);
        }
    }

    public boolean shouldSync() {
        return state.hasAny() || syncedNonEmpty;
    }

    public void markSynced() {
        syncedNonEmpty = state.hasAny();
    }

    public void trigger(LivingEntity entity, AnomalyType type) {
        // 先清零进度，避免触发伤害被 LivingHurtEvent 放大
        state.set(type, 0);
        AnomalyTriggerEvent event = new AnomalyTriggerEvent(entity, type);
        MinecraftForge.EVENT_BUS.post(event);
        grantAdaptation(entity, type, type.getAdaptationDurationTicks());
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = syncData();
        CompoundTag idle = new CompoundTag();
        for (AnomalyType type : AnomalyType.values()) {
            int p = state.get(type);
            if (p > 0) {
                idle.putInt(type.getId(), state.idleTicks(type));
            }
        }
        tag.put("IdleTicks", idle);
        CompoundTag next = new CompoundTag();
        for (AnomalyType type : AnomalyType.values()) {
            long value = nextAdd.getOrDefault(type, 0L);
            if (value > 0L) next.putLong(type.getId(), value);
        }
        tag.put("NextAdd", next);
        CompoundTag immune = new CompoundTag();
        for (AnomalyType type : AnomalyType.values()) {
            long value = immuneUntil.getOrDefault(type, 0L);
            if (value > 0L) immune.putLong(type.getId(), value);
        }
        tag.put("Immune", immune);
        CompoundTag timerTag = new CompoundTag();
        for (AnomalyTimer timer : AnomalyTimer.values()) {
            long value = timers.getOrDefault(timer, 0L);
            if (value > 0L) timerTag.putLong(timer.name(), value);
        }
        tag.put("Timers", timerTag);
        return tag;
    }

    public CompoundTag syncData() {
        CompoundTag tag = new CompoundTag();
        for (AnomalyType type : AnomalyType.values()) {
            if (state.get(type) > 0) tag.putInt(type.getId(), state.get(type));
        }
        return tag;
    }

    public void applySyncData(CompoundTag tag) {
        state.clear();
        for (AnomalyType type : AnomalyType.values()) state.set(type, tag.getInt(type.getId()));
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        state.clear();
        nextAdd.clear();
        immuneUntil.clear();
        timers.clear();
        CompoundTag idle = nbt.getCompound("IdleTicks");
        for (AnomalyType type : AnomalyType.values()) {
            String key = type.getId();
            if (nbt.contains(key)) {
                int p = nbt.getInt(key);
                if (p > 0) {
                    state.restore(type, p, idle.getInt(key));
                }
            }
        }
        CompoundTag next = nbt.getCompound("NextAdd");
        for (AnomalyType type : AnomalyType.values()) {
            long value = next.getLong(type.getId());
            if (value > 0L) nextAdd.put(type, value);
        }
        CompoundTag immune = nbt.getCompound("Immune");
        for (AnomalyType type : AnomalyType.values()) {
            long value = immune.getLong(type.getId());
            if (value > 0L) immuneUntil.put(type, value);
        }
        CompoundTag timerTag = nbt.getCompound("Timers");
        for (AnomalyTimer timer : AnomalyTimer.values()) {
            long value = timerTag.getLong(timer.name());
            if (value > 0L) timers.put(timer, value);
        }
    }
}
