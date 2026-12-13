package org.bytechen.rottenruins.client.infection;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.bytechen.rottenruins.HallMod;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.platform.forge.infection.capability.AbstractCapability;
import org.bytechen.rottenruins.platform.forge.infection.capability.CapabilityRegistry;
import org.bytechen.rottenruins.gameplay.infection.difficulty.DifficultyHelper;
import org.bytechen.rottenruins.platform.forge.infection.network.PacketSyncCapability;
import org.bytechen.rottenruins.platform.forge.magic.network.s2c.WheelFeedbackPayload;
import org.bytechen.rottenruins.client.magic.WheelFeedbackHandler;
import org.bytechen.rottenruins.platform.forge.infection.network.PacketSyncDifficulty;
import org.bytechen.rottenruins.platform.forge.infection.network.PacketSyncWorldData;
import org.bytechen.rottenruins.platform.minecraft.infection.worlddata.WorldDataRegistry;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * 客户端数据包处理器。
 * <p>
 * 仅在物理客户端上加载，通过 {@link PacketSyncCapability#CLIENT_HANDLER} 注入。
 * 在客户端设置阶段由本类客户端事件订阅方法调用 {@link #init()} 完成绑定。
 */
@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientPacketHandlers {

    private ClientPacketHandlers() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        init();
    }

    /**
     * 绑定所有客户端数据包处理器。
     * 在 {@code FMLClientSetupEvent} 中调用。
     */
    public static void init() {
        PacketSyncCapability.CLIENT_HANDLER = ClientPacketHandlers::handleSyncCapability;
        PacketSyncWorldData.CLIENT_HANDLER = ClientPacketHandlers::handleSyncWorldData;
        PacketSyncDifficulty.CLIENT_HANDLER = ClientPacketHandlers::handleSyncDifficulty;
        // 轮盘反馈：payload 化后的客户端接线（替代已退役的 PacketActionRegistry.register）。
        WheelFeedbackPayload.CLIENT_HANDLER = (tag, ctx) -> WheelFeedbackHandler.accept(tag);
    }

    /**
     * 处理能力同步数据包。
     * <p>
     * 根据包中的 entityId 找到对应实体，将同步数据写入其能力实例。
     */
    private static void handleSyncCapability(PacketSyncCapability packet, IPayloadContext context) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return;

        Entity entity = level.getEntity(packet.getEntityId());
        if (entity == null) return;

        // 1.21.1: Capability 类已移除，capabilityId 现在解析成 AttachmentType。
        AttachmentType<?> type = CapabilityRegistry.getById(packet.getCapabilityId());
        if (type == null) return;

        AbstractCapability<?> cap = readCap(entity, type);
        if (cap != null) {
            cap.readSyncData(packet.getSyncData());
        }
    }

    /** 附件按类型擦除存储，这里取出未知类型的 attachment 再按能力基类判断。 */
    private static AbstractCapability<?> readCap(Entity entity, AttachmentType<?> type) {
        Object data = entity.getData(type);
        return data instanceof AbstractCapability<?> absCap ? absCap : null;
    }

    /**
     * 处理世界数据同步包。
     * <p>
     * 将服务端推送的世界数据缓存到 {@link WorldDataRegistry} 的客户端存储中。
     * 下游模组通过 {@link WorldDataRegistry#getClientData} 读取。
     */
    private static void handleSyncWorldData(PacketSyncWorldData packet, IPayloadContext context) {
        WorldDataRegistry.putClientData(
                packet.getDimension(),
                packet.getWorldDataId(),
                packet.getData());
    }

    /**
     * 处理难度同步数据包。
     * <p>
     * 将服务端推送的全局难度写入客户端缓存。
     */
    private static void handleSyncDifficulty(PacketSyncDifficulty packet, IPayloadContext context) {
        DifficultyHelper.setClientDifficulty(packet.getDifficulty());
    }
}
