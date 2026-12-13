package org.bytechen.rottenruins.platform.forge.magic.network.s2c;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.gameplay.magic.inventory.SpellInventorySnapshot;
import org.bytechen.rottenruins.platform.minecraft.magic.MagicNetworkCodec;

/**
 * S2C 法术槽同步（用 detached 的类型化快照，不是存档 NBT 格式）—— 1.21.1 payload 化。
 *
 * <h3>wire 格式：与 1.20.1 逐字段同序（<b>不要"修正"成自然序</b>）</h3>
 * <pre>
 * writeVarInt(entityId)     → ByteBufCodecs.VAR_INT
 * writeVarInt(usableSlots)  → ByteBufCodecs.VAR_INT      ← 老 encode 里 slots 在 pool 之前
 * MagicNetworkCodec.writePool(buf, state)                 ← items[]、cooldowns{}、selected、wheel[]
 * </pre>
 *
 * <p>注意老 {@code decode} 先读 entityId、再读 usableSlots、最后 {@code readPool(buf)}，
 * 与该顺序严格对应；这里用 {@code StreamCodec.composite} 保持同一顺序。
 * {@code writePool/readPool} 的字段级顺序与校验（{@code MAX_SLOT_COUNT}/{@code MAX_COOLDOWNS}/
 * {@code MAX_WHEEL_SLOTS} 上限）<b>完全不动</b>，仍在 {@code MagicNetworkCodec} 里。</p>
 */
public class MagicPoolSyncPacket implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<MagicPoolSyncPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "magic_pool_sync"));

    /** pool 段的编解码委托给 {@link MagicNetworkCodec}：wire 格式与 1.20.1 完全相同。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, SpellInventorySnapshot> POOL_CODEC =
            StreamCodec.of(
                    (buf, snapshot) -> MagicNetworkCodec.writePool(buf, snapshot),
                    MagicNetworkCodec::readPool);

    public static final StreamCodec<RegistryFriendlyByteBuf, MagicPoolSyncPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, MagicPoolSyncPacket::getEntityId,
                    ByteBufCodecs.VAR_INT, MagicPoolSyncPacket::getUsableSlots,
                    POOL_CODEC, MagicPoolSyncPacket::getState,
                    (entityId, usableSlots, state) -> new MagicPoolSyncPacket(entityId, state, usableSlots));

    private final int entityId;
    private final SpellInventorySnapshot state;
    private final int usableSlots;

    public MagicPoolSyncPacket(int entityId, SpellInventorySnapshot state, int usableSlots) {
        this.entityId = entityId;
        this.state = state;
        this.usableSlots = usableSlots;
    }

    public int getEntityId() {
        return entityId;
    }

    public SpellInventorySnapshot getState() {
        return state;
    }

    public int getUsableSlots() {
        return usableSlots;
    }

    /** 客户端 handler（{@code playToClient} 保证只在客户端执行；{@code DistExecutor} 已删除）。 */
    public static void handle(MagicPoolSyncPacket payload, IPayloadContext ctx) {
        org.bytechen.rottenruins.client.magic.MagicPacketHandlers
                .applyPool(payload.entityId, payload.state, payload.usableSlots);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
