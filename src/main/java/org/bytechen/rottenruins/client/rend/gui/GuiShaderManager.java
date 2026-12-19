package org.bytechen.rottenruins.client.rend.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.api.render.GuiEffectTypes;
import org.bytechen.rottenruins.overworld.registry.SoundEventRegistry;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side singleton that manages active GUI shader overlay effects.
 * <p>
 * Effects are keyed by unique instance UUID.  The manager ticks all effects
 * each client tick and provides per-effect render parameters.
 *
 * <h3>Adding a new visual effect type</h3>
 * <ol>
 *   <li>Create the shader .vsh / .fsh / .json in
 *       {@code assets/hall/shaders/core/}.</li>
 *   <li>Register the {@code ShaderInstance} in
 *       {@link org.bytechen.rottenruins.client.rend.SplendidingShaders}.</li>
 *   <li>Define a shared effect type key in api.render.GuiEffectTypes.</li>
 *   <li>Add a render branch in
 *       {@link GuiShaderRenderer#getShader} for the new key.</li>
 *   <li>Call {@link #addEffect(GuiShaderEffect)} from the packet handler.</li>
 * </ol>
 */
public final class GuiShaderManager {

    private static final GuiShaderManager INSTANCE = new GuiShaderManager();

    private final Map<UUID, GuiShaderEffect> activeEffects = new ConcurrentHashMap<>();

    private GuiShaderManager() {}

    public static GuiShaderManager getInstance() { return INSTANCE; }

    // ── Tick ───────────────────────────────────────────────────────

    public void tick() {
        Iterator<Map.Entry<UUID, GuiShaderEffect>> it = activeEffects.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, GuiShaderEffect> entry = it.next();
            GuiShaderEffect effect = entry.getValue();
            effect.tick();
            if (!effect.isAlive()) {
                it.remove();
            }
        }
    }

    // ── Effect management ──────────────────────────────────────────

    public UUID addEffect(GuiShaderEffect effect) {
        return addEffect(UUID.randomUUID(), effect);
    }

    public UUID addEffect(UUID instanceId, GuiShaderEffect effect) {
        // Several hits in the same sweep share one pulse, including its fade-out.
        if (GuiEffectTypes.TYPE_BLACK_FLASH.equals(effect.getEffectType())) {
            for (var active : activeEffects.entrySet()) {
                if (GuiEffectTypes.TYPE_BLACK_FLASH.equals(active.getValue().getEffectType())) {
                    return active.getKey();
                }
            }
            if (effect.worldOrigin != null) {
                playImpactLayer(effect.worldOrigin, SoundEventRegistry.BLACK_FLASH.get(), 0.75F, 1.036F);
                playImpactLayer(effect.worldOrigin, SoundEvents.GENERIC_EXPLODE, 0.32F, 0.78F);
            }
        }
        GuiShaderEffect existing = activeEffects.get(instanceId);
        if (existing != null) {
            existing.refresh(effect.getDuration(), effect.getDuration() / 2, effect.getDuration() / 3);
        } else {
            activeEffects.put(instanceId, effect);
        }
        return instanceId;
    }

    private static void playImpactLayer(Vec3 origin, SoundEvent sound, float volume, float pitch) {
        // Keep both layers audible at full throwing range, with direction from the contact point.
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound.getLocation(),
                SoundSource.PLAYERS, volume, pitch, SoundInstance.createUnseededRandom(), false, 0,
                SoundInstance.Attenuation.NONE, origin.x, origin.y, origin.z, false));
    }

    public void removeEffect(UUID instanceId) { activeEffects.remove(instanceId); }

    public void removeAllByType(String effectType) {
        activeEffects.values().removeIf(e -> e.getEffectType().equals(effectType));
    }

    public void clearAll() { activeEffects.clear(); }

    public boolean hasActiveEffects() { return !activeEffects.isEmpty(); }

    public Collection<GuiShaderEffect> getActiveEffects() {
        return Collections.unmodifiableCollection(activeEffects.values());
    }

    // ── Serialisation ──────────────────────────────────────────────

    public static CompoundTag writeEffectData(String effectType, int duration,
                                               int fadeInDuration, int fadeOutDuration) {
        CompoundTag tag = new CompoundTag();
        tag.putString("type", effectType);
        tag.putInt("duration", duration);
        tag.putInt("fadeInDuration", fadeInDuration);
        tag.putInt("fadeOutDuration", fadeOutDuration);
        return tag;
    }

    public static GuiShaderEffect fromNbt(CompoundTag tag) {
        String type = tag.getString("type");
        int duration = tag.getInt("duration");
        int fadeIn = tag.getInt("fadeInDuration");
        int fadeOut = tag.getInt("fadeOutDuration");
        Vec3 origin = tag.contains("originX") && tag.contains("originY") && tag.contains("originZ")
                ? new Vec3(tag.getDouble("originX"), tag.getDouble("originY"), tag.getDouble("originZ")) : null;
        return new GuiShaderEffect(type, duration, fadeIn, fadeOut, origin);
    }
}
