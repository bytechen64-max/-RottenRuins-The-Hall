package org.bytechen.rottenruins.network.all;

import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.network.all.tools.UniversalPacketData;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * 按 action 字符串分发通用载荷。
 *
 * <p>1.20.1 → 1.21.1 唯一改动：回调第二个参数从 旧网络事件的 Context
 * 换成 {@code IPayloadContext}。取发送者随之变成
 * {@code ctx.player() instanceof ServerPlayer p}。</p>
 */
public class PacketActionRegistry {
    private static final Map<String, BiConsumer<UniversalPacketData<?>, IPayloadContext>> HANDLERS = new HashMap<>();

    public static void register(String action, BiConsumer<UniversalPacketData<?>, IPayloadContext> handler) {
        HANDLERS.put(action, handler);
    }

    public static void dispatch(String action, UniversalPacketData<?> data, IPayloadContext context) {
        BiConsumer<UniversalPacketData<?>, IPayloadContext> handler = HANDLERS.get(action);
        if (handler != null) handler.accept(data, context);
    }

    private PacketActionRegistry() {}
}
