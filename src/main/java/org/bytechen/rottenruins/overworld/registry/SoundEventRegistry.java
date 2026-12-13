package org.bytechen.rottenruins.overworld.registry;

import org.bytechen.rottenruins.HallMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public class SoundEventRegistry {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS = DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, HallMod.MODID);

    public static DeferredHolder<SoundEvent, SoundEvent> registerSound(String name) {
        return SOUND_EVENTS.register(name,
                () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(HallMod.MODID, name)));
    }

    // Your sounds here
    // public static final DeferredHolder<SoundEvent, SoundEvent> EXAMPLE_SOUND = registerSound("example_sound");

    /** 群系背景音乐 */
    public static final DeferredHolder<SoundEvent, SoundEvent> BIOME_MUSIC = registerSound("biome_music");

    /**
     * 爆体音效 —— 尸体被"撑爆"的那一瞬间播放（移植自 corruption 的 {@code rip_body}）。
     *
     * <p>声音文件：{@code assets/hall/sounds/rip_body.ogg}（直接从 corruption 复制，未改音频）；
     * sounds.json 条目由 datagen（{@code SoundData}）生成，带字幕键
     * {@code subtitles.rotten_ruins.rip_body}；播放点在 {@code AbstractRottenEntity#onBurstEnd()}，
     * 由服务端 {@code playSound} 广播，附近所有玩家都能听到同一时刻的一声。</p>
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> RIP_BODY = registerSound("rip_body");

    /**
     * 坍缩爆发音效 —— 白星核蓄力结束、坍缩爆发的那一瞬间。
     *
     * <p>声音文件：{@code assets/rotten_ruins/sounds/collapse_burst.ogg}
     * （Kenney Sci-fi Sounds 的 {@code explosionCrunch_001}，未改音频）；
     * sounds.json 条目由 datagen（{@code SoundData}）生成，带字幕键
     * {@code subtitles.rotten_ruins.collapse_burst}；播放点在
     * {@code CollapseEntity#onServerPhaseChange}（SPAWN → MAINTAIN 那一 tick），
     * 服务端在坍缩中心广播，附近玩家听到的是同一声。</p>
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> COLLAPSE_BURST = registerSound("collapse_burst");
}
