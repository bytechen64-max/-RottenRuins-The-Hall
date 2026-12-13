package org.bytechen.rottenruins.platform.forge.story;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.gameplay.story.StoryText;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

/**
 * S2C：<b>故事文本下发</b>（1.21.1 payload 形态）—— 替代 1.20.1 的
 * {@code UniversalPacket(StoryText.ACTION, UniversalPacketData.ofNbt(tag))}。
 *
 * <p>{@code UniversalPacket} 已随 netcore 的 payload 迁移被删除，
 * {@code ForgeStoryServices#transmit} 因此变成<b>编译硬错</b>（不是静默失效）——
 * 这个类是把那条链路接回来的等价物。</p>
 *
 * <h3>wire 与 1.20.1 等价</h3>
 * <p>包体仍是同一个 {@link CompoundTag}（{@code StoryPacketCodec.encode(...)} 的产物，
 * 外加 {@code "dimension"} 键），key 一个没动；只有「包叫什么」从 action 字符串
 * （{@code rotten_ruins:story_text}）变成 payload {@code Type}。</p>
 *
 * <h3>客户端接线（client owner 一行）</h3>
 * <p>1.20.1 的入口是 {@code client/story/StoryTextClient} 里的
 * {@code PacketActionRegistry.register(StoryText.ACTION, ...)}（那个基础设施已退役）。
 * 这里保留与 {@code WheelFeedbackPayload}/{@code PacketSyncCapability} 相同的注入口：
 * {@code StoryTextPayload.CLIENT_HANDLER = (tag, ctx) -> { ...原有 tag 解释逻辑... };}
 * 在客户端初始化阶段赋值一次即可。</p>
 */
public record StoryTextPayload(CompoundTag data) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<StoryTextPayload> TYPE =
            new CustomPacketPayload.Type<>(
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "story_text"));

    /** 老 action 名（1.20.1 的分发键）；1.21.1 只作为标识保留，供日志/对照。 */
    public static final String ACTION = StoryText.ACTION;

    public static final StreamCodec<RegistryFriendlyByteBuf, StoryTextPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.COMPOUND_TAG, StoryTextPayload::data,
                    StoryTextPayload::new);

    /**
     * 客户端处理器（客户端初始化阶段注入；专用服务端恒为 null）。
     * <p>回调只给 {@link CompoundTag}，避免把 {@code client.*} 类型带进服务端类加载。</p>
     */
    @Nullable
    public static BiConsumer<CompoundTag, IPayloadContext> CLIENT_HANDLER = null;

    public static void handle(StoryTextPayload payload, IPayloadContext ctx) {
        if (CLIENT_HANDLER != null) {
            CLIENT_HANDLER.accept(payload.data(), ctx);
        }
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
