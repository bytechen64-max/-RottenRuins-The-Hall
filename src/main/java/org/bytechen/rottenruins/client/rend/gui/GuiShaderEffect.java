package org.bytechen.rottenruins.client.rend.gui;

import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Represents a single active GUI shader overlay effect on the client.
 * <p>
 * Lifecycle (in ticks):
 * <ol>
 *   <li><b>Fade-in phase</b> (0 → fadeInDuration): uIntensity goes 0→1.</li>
 *   <li><b>Hold phase</b> (fadeInDuration → duration - fadeOutDuration): uIntensity stays 1.</li>
 *   <li><b>Fade-out phase</b> (last fadeOutDuration ticks): uIntensity goes 1→0.</li>
 * </ol>
 */
public class GuiShaderEffect {

    private final String effectType;
    private int duration;
    private final int fadeInDuration;
    private final int fadeOutDuration;
    private int age;
    private boolean alive = true;
    @Nullable final Vec3 worldOrigin;
    @Nullable Vec2 screenOrigin;
    private float firstFrameAge = -1;

    /**
     * @param effectType     shader type key (e.g. "horror_voronoi")
     * @param duration       total duration in ticks
     * @param fadeInDuration ticks for fade-in (0→1)
     * @param fadeOutDuration ticks for fade-out (1→0)
     */
    public GuiShaderEffect(String effectType, int duration, int fadeInDuration, int fadeOutDuration) {
        this(effectType, duration, fadeInDuration, fadeOutDuration, null);
    }

    GuiShaderEffect(String effectType, int duration, int fadeInDuration, int fadeOutDuration, @Nullable Vec3 origin) {
        this.worldOrigin = origin;
        this.effectType = effectType;
        this.duration = duration;
        this.fadeInDuration = fadeInDuration;
        this.fadeOutDuration = fadeOutDuration;
        this.age = 0;
    }

    public void tick() {
        age++;
        if (age >= duration) {
            alive = false;
        }
    }

    public boolean isAlive()               { return alive; }
    public String getEffectType()           { return effectType; }
    public int getAge()                     { return age; }
    public int getDuration()                { return duration; }

    /** Start at the contact point even if the packet arrived just before a client tick. */
    float progressSinceFirstFrame(float partialTick) {
        float elapsed = age + partialTick;
        if (firstFrameAge < 0) firstFrameAge = elapsed;
        return (elapsed - firstFrameAge) / Math.max(1.0F, duration - firstFrameAge);
    }

    /**
     * Fullscreen intensity: 0→1 during fade-in, 1 during hold, 1→0 during fade-out.
     */
    public float getIntensity() {
        return getIntensity(0);
    }

    public float getIntensity(float partialTick) {
        float elapsed = age + partialTick;
        if (elapsed < fadeInDuration) return elapsed / fadeInDuration;
        if (fadeOutDuration <= 0) return 1f;
        return Math.max(0f, Math.min(1f, (duration - elapsed) / fadeOutDuration));
    }

    /** Refresh / extend by re-triggering from fade-in start. */
    public void refresh(int newDuration, int newFadeIn, int newFadeOut) {
        if (age > newFadeIn) {
            age = 0;
        }
        this.duration = Math.max(this.duration, age + (newDuration - newFadeOut));
    }
}
