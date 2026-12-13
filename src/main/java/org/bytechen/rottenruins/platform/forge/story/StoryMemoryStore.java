package org.bytechen.rottenruins.platform.forge.story;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.bytechen.rottenruins.core.story.StoryMemory;
import org.bytechen.rottenruins.platform.forge.infection.attachment.PersistentNbt;

import java.util.*;

/**
 * Owns the player-persistent story save keys.
 *
 * <h3>1.21.1 改动</h3>
 * <p>1.20.1 用 Forge 的 {@code player.getPersistentData()}（4 处），NeoForge 21.1 没有这个 API，
 * 统一换成持久附件 {@link PersistentNbt}（{@code Attachments.PERSISTENT_NBT}，{@code copyOnDeath()}）。
 * <b>key 布局零变化</b>：仍然是 根 → {@code Player.PERSISTED_NBT_TAG}("PlayerPersisted") →
 * {@code "rotten_ruins:story_state"} → {@code flags/previous/cooldowns/once_keys}，
 * 以及根上的 {@code onceKey} 布尔与 {@code "rotten_ruins:opening_story_seen"}。</p>
 *
 * <p>{@link #copy(Player, Player, Set)} 保留：附件虽然 {@code copyOnDeath()}，
 * 但玩家「换维度/重登录生成新实体」的场景以及 1.20.1 存档迁移仍需一次幂等同 key 复制。</p>
 */
public final class StoryMemoryStore {
    private static final String STATE_KEY = "rotten_ruins:story_state";

    private StoryMemoryStore() {}

    private static CompoundTag persisted(Player player) {
        CompoundTag root = PersistentNbt.of(player);
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static StoryMemory load(Player player) {
        CompoundTag root = persisted(player);
        if (!root.contains(STATE_KEY)) root.put(STATE_KEY, new CompoundTag());
        CompoundTag state = root.getCompound(STATE_KEY);
        Map<String, Boolean> flags = new HashMap<>(), once = new HashMap<>();
        Map<String, String> previous = new HashMap<>(); Map<String, Long> cooldowns = new HashMap<>();
        CompoundTag f = state.getCompound("flags"), p = state.getCompound("previous"), c = state.getCompound("cooldowns");
        for (String key : f.getAllKeys()) flags.put(key, f.getBoolean(key));
        for (String key : p.getAllKeys()) previous.put(key, p.getString(key));
        for (String key : c.getAllKeys()) cooldowns.put(key, c.getLong(key));
        for (String key : root.getAllKeys()) once.put(key, root.getBoolean(key));
        return new StoryMemory(flags, previous, cooldowns, once, state.getCompound("once_keys").getAllKeys());
    }

    public static void save(Player player, StoryMemory memory) {
        CompoundTag root = persisted(player), state = root.getCompound(STATE_KEY);
        CompoundTag flags = new CompoundTag(), previous = new CompoundTag(), cooldowns = new CompoundTag(), keys = new CompoundTag();
        memory.flags().forEach(flags::putBoolean); memory.previous().forEach(previous::putString);
        memory.cooldowns().forEach(cooldowns::putLong);
        for (String key : memory.recordedOnceKeys()) { keys.putBoolean(key, true); root.putBoolean(key, memory.consumed(key)); }
        state.put("flags", flags); state.put("previous", previous); state.put("cooldowns", cooldowns); state.put("once_keys", keys);
        root.put(STATE_KEY, state);
    }

    public static void copy(Player original, Player replacement, Set<String> currentOnceKeys) {
        CompoundTag from = PersistentNbt.of(original).getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag to = PersistentNbt.of(replacement).getCompound(Player.PERSISTED_NBT_TAG);
        if (from.contains(STATE_KEY)) to.put(STATE_KEY, from.getCompound(STATE_KEY).copy());
        for (String key : from.getCompound(STATE_KEY).getCompound("once_keys").getAllKeys())
            if (from.contains(key)) to.putBoolean(key, from.getBoolean(key));
        if (from.contains("rotten_ruins:opening_story_seen")) to.putBoolean("rotten_ruins:opening_story_seen", from.getBoolean("rotten_ruins:opening_story_seen"));
        for (String onceKey : currentOnceKeys) {
            if (!onceKey.isEmpty() && from.contains(onceKey)) to.putBoolean(onceKey, from.getBoolean(onceKey));
        }
        PersistentNbt.of(replacement).put(Player.PERSISTED_NBT_TAG, to);
    }
}
