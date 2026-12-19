package org.bytechen.rottenruins.network;

import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.network.all.UniversalPacket;
import org.bytechen.rottenruins.network.c2s.C2SDifficultySelectPacket;
import org.bytechen.rottenruins.platform.forge.magic.network.c2s.MagicPoolActionPacket;
import org.bytechen.rottenruins.network.c2s.PacketSyncKeyframe;
import org.bytechen.rottenruins.network.s2c.AnomalySyncPacket;
import org.bytechen.rottenruins.network.s2c.EffectSyncPacket;
import org.bytechen.rottenruins.platform.forge.magic.network.s2c.MagicPoolSyncPacket;
import org.bytechen.rottenruins.platform.forge.magic.network.s2c.ManaSyncPacket;
import org.bytechen.rottenruins.network.s2c.S2COpenDifficultySelectPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.UUID;

public class NetworkHelper {
    private static int packetId = 0;
    private static final String PROTOCOL_VERSION = "6";

    public static final SimpleChannel NETWORK = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "main"), () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals, PROTOCOL_VERSION::equals);

    public static void register() {
        // ── C2S 处理器（服务端侧的业务逻辑，包序号不变）──
        // UniversalPacket 只需要一个 action 处理器注册，不用新增 registerMessage
        org.bytechen.rottenruins.network.c2s.VoidSwordStrikePacket.register();

        // 异常长铳的左键发射：客户端只报"我按了左键"，弹槽 / 冷却 / 是否空枪由服务端判定。
        org.bytechen.rottenruins.network.c2s.AnomalyLongGunFirePacket.register();

        // 魔法星图 GUI 的槽位操作（放入 / 取出 / 槽间移动 / 选中 / 请求同步）。
        // 走同一套 UniversalPacket + action 分发，不新增包序号。
        MagicPoolActionPacket.register();

        // 轮盘施法界面的配置保存 + 手势协议（同样走 action 分发，不新增包序号）
        org.bytechen.rottenruins.platform.forge.magic.network.c2s.WheelActionPacket.register();

        // JEI 一键填充：只传配方 id，材料判定与搬运在服务端
        org.bytechen.rottenruins.network.c2s.PotentialCraftFillPacket.register();

        NETWORK.registerMessage(packetId++, UniversalPacket.class,
                UniversalPacket::encode, UniversalPacket::decode, UniversalPacket::handle);
        NETWORK.registerMessage(packetId++, PacketSyncKeyframe.class,
                PacketSyncKeyframe::encode, PacketSyncKeyframe::decode, PacketSyncKeyframe::handle);
        NETWORK.registerMessage(packetId++, EffectSyncPacket.class,
                EffectSyncPacket::encode, EffectSyncPacket::decode, EffectSyncPacket::handle);
        NETWORK.registerMessage(packetId++, AnomalySyncPacket.class,
                AnomalySyncPacket::encode, AnomalySyncPacket::decode, AnomalySyncPacket::handle);
        NETWORK.registerMessage(packetId++, S2COpenDifficultySelectPacket.class,
                S2COpenDifficultySelectPacket::encode, S2COpenDifficultySelectPacket::decode, S2COpenDifficultySelectPacket::handle);
        NETWORK.registerMessage(packetId++, C2SDifficultySelectPacket.class,
                C2SDifficultySelectPacket::encode, C2SDifficultySelectPacket::decode, C2SDifficultySelectPacket::handle);

        // ── 魔法同步：这两个是**显式声明方向**的，和上面那些不同 ──
        // 上面几个用 5 参重载注册，没有 NetworkDirection，于是同一个包两端都能收。
        // 魔法数据流是单向的（服务端算、客户端显示），所以这里用 6 参重载把它们钉成
        // PLAY_TO_CLIENT —— 客户端<无法>伪造一个"我的法力满了"的包发上来。
        NETWORK.registerMessage(packetId++, ManaSyncPacket.class,
                ManaSyncPacket::encode, ManaSyncPacket::decode, ManaSyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NETWORK.registerMessage(packetId++, MagicPoolSyncPacket.class,
                MagicPoolSyncPacket::encode, MagicPoolSyncPacket::decode, MagicPoolSyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NETWORK.registerMessage(packetId++, org.bytechen.rottenruins.network.c2s.FilterSettingsPacket.class,
                org.bytechen.rottenruins.network.c2s.FilterSettingsPacket::encode,
                org.bytechen.rottenruins.network.c2s.FilterSettingsPacket::decode,
                org.bytechen.rottenruins.network.c2s.FilterSettingsPacket::handle,Optional.of(NetworkDirection.PLAY_TO_SERVER));

        // 自定义效果快照同步（服务端 → 客户端，单向）
        NETWORK.registerMessage(packetId++, org.bytechen.rottenruins.network.s2c.CustomEffectSyncPacket.class,
                org.bytechen.rottenruins.network.s2c.CustomEffectSyncPacket::encode,
                org.bytechen.rottenruins.network.s2c.CustomEffectSyncPacket::decode,
                org.bytechen.rottenruins.network.s2c.CustomEffectSyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        // 缄默之钟：状态快照 + 抽取动画播报（都是服务端 → 客户端，单向）
        NETWORK.registerMessage(packetId++, org.bytechen.rottenruins.network.s2c.SilentBellSyncPacket.class,
                org.bytechen.rottenruins.network.s2c.SilentBellSyncPacket::encode,
                org.bytechen.rottenruins.network.s2c.SilentBellSyncPacket::decode,
                org.bytechen.rottenruins.network.s2c.SilentBellSyncPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        NETWORK.registerMessage(packetId++, org.bytechen.rottenruins.network.s2c.SilentBellDrawPacket.class,
                org.bytechen.rottenruins.network.s2c.SilentBellDrawPacket::encode,
                org.bytechen.rottenruins.network.s2c.SilentBellDrawPacket::decode,
                org.bytechen.rottenruins.network.s2c.SilentBellDrawPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static <MSG> void sendToPlayer(ServerPlayer player, MSG msg) { NETWORK.send(PacketDistributor.PLAYER.with(() -> player), msg); }
    public static <MSG> void sendToAllClients(MSG msg) { NETWORK.send(PacketDistributor.ALL.noArg(), msg); }
    public static <MSG> void sendToALLClient(MSG msg) { NETWORK.send(PacketDistributor.ALL.noArg(), msg); }
    public static <MSG> void sendToClient(Entity entity, MSG msg) { NETWORK.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), msg); }

    /**
     * 发给"追踪该实体的玩家 + 玩家本人"。
     *
     * <p>{@code TRACKING_ENTITY} 不含实体自己 —— 玩家是看不到自己的同步包的，
     * 自定义效果的 HUD 要显示自己身上的效果，必须走这个。</p>
     */
    public static <MSG> void sendToTrackingAndSelf(Entity entity, MSG msg) {
        NETWORK.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), msg);
    }
    public static <MSG> void sendToServer(MSG msg) { NETWORK.sendToServer(msg); }

    /**
     * 向指定坐标附近的玩家广播一个包（半径 {@code radius} 格）。
     *
     * <p>用于"实体本身已经不在世界里 / 追踪关系已经没了"的场合：例如感染转化会把受害者
     * {@code discard()} 再生成新实体，此时 {@link #sendToClient(Entity, Object)} 的
     * {@code TRACKING_ENTITY} 已经找不到任何接收者，只能按坐标投影。</p>
     */
    public static <MSG> void sendToNear(ServerLevel level, double x, double y, double z, double radius, MSG msg) {
        NETWORK.send(PacketDistributor.NEAR.with(() ->
                new PacketDistributor.TargetPoint(x, y, z, radius, level.dimension())), msg);
    }

    // Helper methods for static effect renderers
    public static void sendLightningToAll(UUID instanceId, CompoundTag data) {
        EffectSyncPacket packet = new EffectSyncPacket("lightning", instanceId, data);
        sendToALLClient(packet);
    }

    public static void sendCubeToAll(UUID instanceId, CompoundTag data) {
        EffectSyncPacket packet = new EffectSyncPacket("hitbox_cube", instanceId, data);
        sendToALLClient(packet);
    }

    public static void sendMeteoriteGroundEffectToAll(UUID instanceId, CompoundTag data) {
        EffectSyncPacket packet = new EffectSyncPacket("meteorite_ground", instanceId, data);
        sendToALLClient(packet);
    }

    /**
     * Send a fullscreen GUI shader overlay effect to a specific player.
     * @param player          target player
     * @param effectType      shader type key (e.g. "horror_voronoi")
     * @param instanceId      unique instance UUID
     * @param duration        total effect duration in ticks
     * @param fadeInDuration  ticks for fade-in (0→1)
     * @param fadeOutDuration ticks for fade-out (1→0)
     */
    public static void sendGuiShaderToPlayer(ServerPlayer player, String effectType,
                                              UUID instanceId, int duration,
                                              int fadeInDuration, int fadeOutDuration) {
        sendGuiShaderToPlayer(player, effectType, instanceId, duration, fadeInDuration, fadeOutDuration, null);
    }

    public static void sendGuiShaderToPlayer(ServerPlayer player, String effectType, UUID instanceId,
                                             int duration, int fadeInDuration, int fadeOutDuration,
                                             @Nullable Vec3 origin) {
        CompoundTag data = new CompoundTag();
        data.putString("type", effectType);
        data.putInt("duration", duration);
        data.putInt("fadeInDuration", fadeInDuration);
        data.putInt("fadeOutDuration", fadeOutDuration);
        if (origin != null) {
            data.putDouble("originX", origin.x);
            data.putDouble("originY", origin.y);
            data.putDouble("originZ", origin.z);
        }
        EffectSyncPacket packet = new EffectSyncPacket("gui_shader", instanceId, data);
        sendToPlayer(player, packet);
    }
}
