package org.bytechen.rottenruins.platform.forge.story;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.bytechen.rottenruins.core.story.StoryMemory;
import org.bytechen.rottenruins.gameplay.story.StoryMessage;
import org.bytechen.rottenruins.gameplay.story.StoryRuntime;
import org.bytechen.rottenruins.platform.minecraft.story.StoryPacketCodec;

import java.util.Set;

/**
 * {@link StoryRuntime.Services} 的 1.21.1 实现。
 *
 * <h3>本波改动：故事文本下发（原编译硬错）</h3>
 * <p>1.20.1 的 {@code transmit} 是
 * {@code NetworkHelper.sendToPlayer(player, new UniversalPacket(StoryText.ACTION, ofNbt(payload)))}；
 * {@code UniversalPacket} 已被 netcore 删除 → 整个文件编译不过。
 * 现改为 {@code PacketDistributor.sendToPlayer(player, new StoryTextPayload(payload))}：
 * <b>包体 {@link CompoundTag} 与 key 全部原样</b>（{@code StoryPacketCodec.encode(...)} 的字段 +
 * {@code "dimension"}），只是分发键从 action 字符串换成 payload {@code Type}
 * （{@code rotten_ruins:story_text}，注册见 {@code PlatformPayloads#playToClient}）。</p>
 *
 * <p>存档侧（{@code loadMemory/saveMemory/copyMemory}）走 {@link StoryMemoryStore} →
 * 附件 {@code Attachments.PERSISTENT_NBT}，与 1.20.1 的 {@code getPersistentData()} 布局一致。</p>
 */
public final class ForgeStoryServices implements StoryRuntime.Services {

    @Override public StoryMemory loadMemory(Player player) { return StoryMemoryStore.load(player); }

    @Override public void saveMemory(Player player, StoryMemory memory) { StoryMemoryStore.save(player, memory); }

    @Override public void copyMemory(Player original, Player replacement, Set<String> keys) { StoryMemoryStore.copy(original, replacement, keys); }

    @Override public void send(ServerPlayer player, StoryMessage message) {
        transmit(player, StoryPacketCodec.encode(player, message));
    }

    public static void sendEncoded(ServerPlayer player, CompoundTag snapshot) {
        CompoundTag tag = snapshot.copy();
        tag.putString("dimension", player.level().dimension().location().toString());
        transmit(player, tag);
    }

    private static void transmit(ServerPlayer player, CompoundTag payload) {
        // 1.20.1: NetworkHelper.sendToPlayer(player, new UniversalPacket(StoryText.ACTION, ofNbt(payload)))
        PacketDistributor.sendToPlayer(player, new StoryTextPayload(payload));
    }
}
