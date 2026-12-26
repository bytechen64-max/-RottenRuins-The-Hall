package org.bytechen.rottenruins.client.combat.slash;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.api.combat.slash.ISlashWeapon;
import org.bytechen.rottenruins.api.combat.slash.SlashPose;
import org.bytechen.rottenruins.api.combat.slash.SlashSpec;
import org.bytechen.rottenruins.client.rend.slash.*;
import org.bytechen.rottenruins.config.ConfigHelper;
import org.bytechen.rottenruins.platform.forge.combat.slash.SlashNetwork;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = "rotten_ruins", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SlashClient {
    /** {@code vanilla} 为 true 时 visual 是客户端按原版挥手状态合成的，只用于驱动刀光采样。 */
    public record Active(SlashNetwork.Visual visual, int startTick, boolean vanilla) {}
    private record SwingWatch(boolean swinging, int swingTime, InteractionHand arm) {}
    private record ComboWatch(Item item, int tick, int combo) {}
    private static final Map<AbstractClientPlayer, Active> ACTIVE = new WeakHashMap<>();
    private static final Map<AbstractClientPlayer, SwingWatch> SWINGS = new WeakHashMap<>();
    private static final Map<AbstractClientPlayer, ComboWatch> VISUAL_COMBO = new WeakHashMap<>();
    private static volatile Boolean serverVanillaMode;
    private static boolean lastVanillaMode;
    private static boolean modeInitialized;
    private static boolean attackInputSeen;
    private static int vanillaSequence;

    private SlashClient() {}

    /** 服务端登录同步的原版模式开关。 */
    public static void acceptMode(boolean vanilla) { serverVanillaMode = vanilla; }

    /**
     * 当前连接实际采用的原版攻击模式：单机由本地共享配置决定；多人由服务端同步值决定。
     * 尚未收到同步包时退回本地配置。
     */
    public static boolean vanillaMode() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.hasSingleplayerServer()) return ConfigHelper.vanillaWeaponAttack();
        Boolean synced = serverVanillaMode;
        return synced != null ? synced : ConfigHelper.vanillaWeaponAttack();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void input(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getMainHandItem().getItem() instanceof ISlashWeapon)) return;
        boolean firstAttackInput = !attackInputSeen;
        attackInputSeen = true;
        if (event.isCanceled()) return;

        if (vanillaMode()) {
            // 不拦截、不吞挥手：让原版照常发出攻击包与挥手包并播放原版动画；
            // 只补一条挥砍通知给服务端，用于连段/回调计数和（可选）同款刀光。
            // 对准方块按住左键是原版挖掘（每 tick 都会挥手），不算攻击、不推进连段计数。
            boolean miningBlock = mc.hitResult != null
                    && mc.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK;
            if (firstAttackInput && !miningBlock && canRequestSlash(mc)) SlashNetwork.request();
            return;
        }

        event.setCanceled(true);
        event.setSwingHand(false);
        if (firstAttackInput && canRequestSlash(mc)) SlashNetwork.request();
    }

    private static boolean canRequestSlash(Minecraft mc) {
        var player = mc.player;
        if (player == null || mc.level == null || mc.screen != null || mc.getOverlay() != null
                || !mc.isWindowActive() || !mc.mouseHandler.isMouseGrabbed() || mc.isPaused()
                || !player.isAlive() || player.isSpectator() || player.isUsingItem() || player.isHandsBusy()) return false;

        ItemStack stack = player.getMainHandItem();
        return stack.getItem() instanceof ISlashWeapon && stack.isItemEnabled(mc.level.enabledFeatures());
    }

    public static void accept(SlashNetwork.Visual visual) {
        if (vanillaMode()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(visual.entityId()) instanceof AbstractClientPlayer player)) return;
        Active old = ACTIVE.get(player);
        if (visual.cancelled()) {
            if (old != null && old.visual.sequence() == visual.sequence()) end(player, true);
            return;
        }
        if (!(visual.stack().getItem() instanceof ISlashWeapon)) return;
        if (old != null) end(player, true);
        Active active = new Active(visual, player.tickCount, false);
        ACTIVE.put(player, active);
        SlashVisuals.get(visual.stack().getItem()).onStart(context(player, active, 0, true));
    }
    public static Active active(AbstractClientPlayer player) { return ACTIVE.get(player); }
    public static List<Map.Entry<AbstractClientPlayer, Active>> activeEntries() { return List.copyOf(ACTIVE.entrySet()); }
    public static SlashVisuals.Context context(AbstractClientPlayer player, Active active, float partialTick, boolean firstPerson) {
        float elapsed = player.tickCount - active.startTick + partialTick;
        float progress;
        if (active.vanilla()) {
            progress = Math.min(1, Math.max(0, player.getAttackAnim(partialTick)));
        } else {
            progress = firstPerson ? SlashTimeline.progress(elapsed, active.visual.animationTicks()) : elapsed / active.visual.animationTicks();
        }
        return new SlashVisuals.Context(player, active.visual.stack(), active.visual.pose(), active.visual.combo(), elapsed,
                Math.min(1, Math.max(0, progress)), firstPerson, active.visual.trail());
    }
    public static SlashMotion.Pose pose(AbstractClientPlayer player, ItemStack stack, float partialTick, boolean firstPerson) {
        Active active = ACTIVE.get(player);
        if (active == null || active.vanilla() || !ItemStack.isSameItem(stack, active.visual.stack())) return null;
        var context = context(player, active, partialTick, firstPerson);
        var pose = SlashVisuals.get(stack.getItem()).sample(context);
        return pose != null && pose.weight() > 0 ? pose : null;
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            attackInputSeen = false;
            return;
        }
        var mc = Minecraft.getInstance();
        boolean vanilla = vanillaMode();
        if (!modeInitialized) {
            lastVanillaMode = vanilla;
            modeInitialized = true;
        }
        if (vanilla != lastVanillaMode) {
            lastVanillaMode = vanilla;
            for (var entry : List.copyOf(ACTIVE.entrySet())) end(entry.getKey(), true);
            SWINGS.clear();
            VISUAL_COMBO.clear();
        }
        // Forge 在持续挖方块时已派发攻击事件。准星对着实体或空处时由这里补发（仅自定义挥砍模式）。
        if (!vanilla && !attackInputSeen && mc.options.keyAttack.isDown() && mc.hitResult != null && canRequestSlash(mc)) {
            ForgeHooksClient.onClickInput(0, mc.options.keyAttack, InteractionHand.MAIN_HAND);
        }
        if (vanilla) updateVanillaSwings(mc);
        else SWINGS.clear();
        for (var entry : activeEntries()) {
            var player = entry.getKey(); var active = entry.getValue();
            var hand = active.visual.hand();
            if (mc.level == null || player.level() != mc.level || player.isRemoved() || !player.isAlive()
                    || !(player.getItemInHand(hand).getItem() instanceof ISlashWeapon)
                    || !ItemStack.isSameItem(player.getItemInHand(hand), active.visual.stack()) || player.isUsingItem()) {
                end(player, true); continue;
            }
            if (active.vanilla()) {
                // 原版挥手结束后只保留刀光淡出所需的时间，不额外跑自定义收招时间轴。
                float trailLife = Math.max(active.visual().trail().lifetimeTicks(),
                        org.bytechen.rottenruins.client.combat.slash.trail.anchors.SlashEffects.get(active.visual.stack()).lifetimeTicks());
                float end = active.visual().animationTicks() + trailLife + 2;
                if (player.tickCount - active.startTick > end) end(player, false);
                continue;
            }
            var anchors=org.bytechen.rottenruins.client.combat.slash.trail.anchors.AnchorProfiles.get(active.visual.stack());
            float trailEnd=active.visual.animationTicks()*SlashMotion.CUT_END+active.visual.trail().lifetimeTicks();
            if(anchors!=null)trailEnd=Math.max(active.visual.animationTicks()*anchors.firstPerson().end()+anchors.firstPerson().lifetimeTicks(),
                    active.visual.animationTicks()*anchors.thirdPerson().end()+anchors.thirdPerson().lifetimeTicks());
            trailEnd=Math.max(trailEnd,active.visual.animationTicks()*(anchors==null?SlashMotion.CUT_END:Math.max(anchors.firstPerson().end(),anchors.thirdPerson().end()))
                    +org.bytechen.rottenruins.client.combat.slash.trail.anchors.SlashEffects.get(active.visual.stack()).lifetimeTicks());
            float end = Math.max(active.visual.animationTicks() * SlashMotion.CUT_END + SlashTimeline.RECOVERY_TICKS,trailEnd);
            if (player.tickCount - active.startTick > end + 1) end(player, false);
        }
    }

    /**
     * 原版模式下从真实的 {@code LivingEntity.swinging/swingTime} 识别每一次挥手（本地与旁观玩家通用）。
     * 刀光只借用 Active 的时间轴容器，姿态与轨迹始终来自原版渲染出来的物品矩阵。
     */
    private static void updateVanillaSwings(Minecraft mc) {
        if (mc.level == null || mc.player == null) return;
        if (!ItemSlashAnimation.trailsEnabled()) { SWINGS.clear(); return; }
        for (AbstractClientPlayer player : mc.level.players()) {
            SwingWatch prev = SWINGS.get(player);
            if (!player.swinging) {
                if (prev != null) SWINGS.put(player, new SwingWatch(false, player.swingTime, player.swingingArm));
                continue;
            }
            boolean fresh = prev == null || !prev.swinging() || prev.arm() != player.swingingArm
                    || player.swingTime < prev.swingTime();
            SWINGS.put(player, new SwingWatch(true, player.swingTime, player.swingingArm));
            if (!fresh || player.swingingArm != InteractionHand.MAIN_HAND) continue;
            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof ISlashWeapon weapon)) continue;
            int ticks = swingDurationTicks(player);
            SlashNetwork.Visual visual = buildVanillaVisual(player, weapon, stack, ticks);
            if (visual == null) continue;
            int startTick = player.tickCount - Math.max(0, player.swingTime);
            if (ACTIVE.get(player) != null) end(player, true);
            Active active = new Active(visual, startTick, true);
            ACTIVE.put(player, active);
            SlashVisuals.get(stack.getItem()).onStart(context(player, active, 0, true));
        }
    }

    private static SlashNetwork.Visual buildVanillaVisual(AbstractClientPlayer player, ISlashWeapon weapon,
                                                         ItemStack stack, int ticks) {
        SlashSpec base = weapon.slashSpec(player, stack);
        if (base == null) return null;
        ComboWatch watch = VISUAL_COMBO.get(player);
        boolean continuing = watch != null && watch.item() == stack.getItem()
                && player.tickCount - watch.tick() <= base.comboResetTicks();
        int combo = continuing ? watch.combo() + 1 : 0;
        VISUAL_COMBO.put(player, new ComboWatch(stack.getItem(), player.tickCount, combo));
        SlashPose pose = weapon.selectSlashPose(player, stack, base, combo);
        if (pose == null) pose = base.poses().get(Math.floorMod(combo, base.poses().size()));
        SlashSpec spec = weapon.slashSpecForPose(player, stack, pose, base);
        if (spec == null) spec = base;
        Vec3 forward = player.getLookAngle().normalize();
        Vec3 right = forward.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < 1.0e-8) {
            double yaw = Math.toRadians(player.getYRot());
            right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        }
        right = right.normalize();
        Vec3 up = right.cross(forward).normalize();
        Vec3 direction = right.scale(pose.right()).add(up.scale(pose.up())).normalize();
        float impact = Math.max(0.01F, Math.min(0.99F, spec.impactProgress()));
        int sequence = ++vanillaSequence;
        return new SlashNetwork.Visual(player.getId(), sequence, false, InteractionHand.MAIN_HAND, pose, combo, ticks,
                impact, (float) spec.arcDegrees(), stack.copy(), spec.trail(), forward, direction);
    }

    /** 与 LivingEntity 的原版挥手时长一致：急迫缩短、挖掘疲劳延长，其余 6 tick。 */
    private static int swingDurationTicks(AbstractClientPlayer player) {
        if (MobEffectUtil.hasDigSpeed(player)) {
            return Math.max(2, 6 - (1 + MobEffectUtil.getDigSpeedAmplification(player)));
        }
        MobEffectInstance fatigue = player.getEffect(MobEffects.DIG_SLOWDOWN);
        if (fatigue != null) return Math.min(200, 6 + (1 + fatigue.getAmplifier()) * 2);
        return 6;
    }

    private static void end(AbstractClientPlayer player, boolean cancelled) {
        org.bytechen.rottenruins.client.combat.slash.trail.anchors.TrackedSlashTrails.clear(player);
        Active old = ACTIVE.remove(player);
        if (old != null) SlashVisuals.get(old.visual.stack().getItem()).onEnd(context(player, old, 0, true), cancelled);
    }
}
