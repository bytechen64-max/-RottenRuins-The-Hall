package org.bytechen.rottenruins.platform.forge.magic.network.s2c;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.core.magic.state.ManaState;

/**
 * <b>法力同步</b>（S2C）—— 1.21.1 payload 化（类名保留，便于调用点迁移）。
 *
 * <p>为什么单开小包而不与法术槽合并：两者变化频率差两个数量级（回蓝每 tick vs 槽位偶尔），
 * 合并会让「回蓝」拖着整份槽位快照一起走。</p>
 *
 * <h3>wire 格式：与 1.20.1 逐字节一致</h3>
 * <pre>
 * writeVarInt(entityId)                 → ByteBufCodecs.VAR_INT
 * MagicNetworkCodec.writeMana(buf, s)   → varint mana, varint maximum（这里展平成两个 VAR_INT）
 * </pre>
 *
 * <h3>也带 maxMana 的原因（沿用 1.20.1 注释）</h3>
 * <p>客户端本可自己用 {@code MagicStats} 算上限，但属性修饰器/附魔若引用只有服务端才准的数据，
 * 算出来会和实际不符、法力条画错。所以上限一起发，客户端在<b>收到过服务端数值之后</b>以服务端为准。</p>
 *
 * <h3>1.21.1 变化</h3>
 * <ul>
 *   <li>方向由注册端的 {@code registrar.playToClient(...)} 强制，删掉
 *       {@code ctx.getDirection().getReceptionSide().isClient()} 那道运行期守卫；</li>
 *   <li>删 {@code DistExecutor.unsafeRunWhenOn(Dist.CLIENT, ...)}：{@code playToClient} 的 handler
 *       只会在客户端执行，方法体对 {@code client.**} 的引用是惰性解析，专用服务端不会加载。</li>
 * </ul>
 */
public class ManaSyncPacket implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ManaSyncPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "mana_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ManaSyncPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ManaSyncPacket::getEntityId,
                    ByteBufCodecs.VAR_INT, ManaSyncPacket::getMana,
                    ByteBufCodecs.VAR_INT, ManaSyncPacket::getMaximum,
                    ManaSyncPacket::new);

    private final int entityId;
    private final int mana;
    private final int maximum;

    /** 1.20.1 调用点（{@code MagicSync.pushMana}）直接传 {@code ManaState.View}。 */
    public ManaSyncPacket(int entityId, ManaState.View state) {
        this(entityId, state.mana(), state.maximum());
    }

    public ManaSyncPacket(int entityId, int mana, int maximum) {
        this.entityId = entityId;
        this.mana = mana;
        this.maximum = maximum;
    }

    public int getEntityId() {
        return entityId;
    }

    public int getMana() {
        return mana;
    }

    public int getMaximum() {
        return maximum;
    }

    /** 还原成老的 {@code ManaState.View}（客户端处理器参数类型不变）。 */
    public ManaState.View state() {
        return new ManaState.View(mana, maximum);
    }

    public static void handle(ManaSyncPacket payload, IPayloadContext ctx) {
        org.bytechen.rottenruins.client.magic.MagicPacketHandlers.applyMana(payload.entityId, payload.state());
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
