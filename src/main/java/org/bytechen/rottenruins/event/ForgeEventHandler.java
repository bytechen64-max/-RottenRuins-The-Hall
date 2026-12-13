package org.bytechen.rottenruins.event;

import net.minecraft.world.damagesource.DamageTypes;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.command.AnomalyCommand;
import org.bytechen.rottenruins.command.BlackHoleCommand;
import org.bytechen.rottenruins.command.CollapseCommand;
import org.bytechen.rottenruins.command.CrimsonVowCommand;
import org.bytechen.rottenruins.command.CustomEffectCommand;
import org.bytechen.rottenruins.command.HighPotentialCommand;
import org.bytechen.rottenruins.command.MagicStatsCommand;
import org.bytechen.rottenruins.command.SilentBellCommand;
import org.bytechen.rottenruins.command.MeteorEventCommand;
import org.bytechen.rottenruins.command.SpreadCommand;
import org.bytechen.rottenruins.command.ThreatCommand;
import org.bytechen.rottenruins.overworld.registry.items.CrimsonVowAttack;
import org.bytechen.rottenruins.overworld.registry.items.SilentDaylightAttack;
import org.bytechen.rottenruins.overworld.registry.items.VoidSwordGuard;
import org.bytechen.rottenruins.overworld.registry.items.WeaponBlock;
import org.bytechen.rottenruins.api.IBlockingWeapon;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.minecraft.world.entity.Entity;

import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.GAME)
public class ForgeEventHandler {

    @SubscribeEvent
    public static void onLivingHurt(LivingIncomingDamageEvent event) {
        if (event.getEntity() != null) ForgeEventHelpers.handleLivingHurt(event);
        // 弹反奖励：直接来源为玩家的伤害在首个命中消费一次；挥砍在起手时已消费，不会重复生效。
        float parry = org.bytechen.rottenruins.gameplay.combat.slash.SlashParry
                .consumeForDirectAttack(event.getSource());
        if (parry > 1.0F) event.setAmount(event.getAmount() * parry);
        // 澶╃┕瑁佸喅锛氱獊杩涙湡闂寸殑鍑忎激锛堣 DomeriteLongswordBehavior锛?
        DomeriteLongswordBehavior.verdictDashMitigation(event);
        // IBlockingWeapon 姝﹀櫒鐨勬闈㈡牸鎸″噺浼わ紙瑙?WeaponBlock锛?
        float blocked = WeaponBlock.mitigate(event.getEntity(), event.getSource(), event.getAmount());
        if (blocked != event.getAmount()) {
            event.setAmount(blocked);
        }
    }

    /** 缁孩瑾撶害鏀诲嚮锛氬彔鍔犳敼琛€锛堝父閲?20 + 鐩爣鏈€澶х敓鍛?20%锛変笌澶卞績绮掑瓙锛涘埢鎰忎笉鍙栨秷浜嬩欢锛屽惁鍒欏彈鍑荤孩闂?鍑婚€€/钀藉墤閮戒細娑堝け銆?*/
    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (player == null) return;
        CrimsonVowAttack.onAttackLanded(player, event.getTarget());
        // 闈欒哀鐧芥樇锛氫富鎵嬫嬁鐫€瀹冩椂锛屾棤璁鸿繖涓€涓嬫湁娌℃湁閫犳垚浼ゅ锛岄兘杩藉姞涓夋鏂╁嚮
        if (player instanceof ServerPlayer serverPlayer
                && event.getTarget() instanceof LivingEntity livingTarget) {
            SilentDaylightAttack.onAttackLanded(serverPlayer, livingTarget);
        }
    }

    /** 铏氱┖鍓戙€岃共涓嬪乏閿€嶏細鐩爣琛€閲忓己鍒舵敼鎴?-1锛屼笉鍙栨秷浜嬩欢浠ヤ繚鐣欏彈鍑荤孩闂?鍑婚€€/钀藉墤銆?*/
    @SubscribeEvent
    public static void onAttackEntityVoidSword(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (player == null) return;
        if (!(event.getTarget() instanceof LivingEntity target)) return;
        VoidSwordGuard.executeInstantKill(player, target);
    }

    /** 铏氱┖鍓戠浜岄亾锛氫激瀹宠鍒殑妯＄粍鍙栨秷鏃惰ˉ鍥?寮哄埗閫変腑"锛涘彇 LOWEST 淇濊瘉璇诲埌鐨?isCanceled() 鏄渶缁堢粨鏋滐紝涓斾笉鍔?setAmount銆?*/
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingHurtVoidSword(LivingIncomingDamageEvent event) {
        if (event.getEntity() == null) return;
        VoidSwordGuard.forceSelectionOnHurt(event.getEntity(), event.getSource(), event.isCanceled());
    }

    /** 姣?tick锛氬疄浣?tick 澶勭悊 + IBlockingWeapon 鏍兼尅鍥炶皟娲惧彂锛堝疄鐜拌€呮棤闇€鑷繁鍐嶆寕 tick 浜嬩欢锛夈€?*/
    @SubscribeEvent
    public static void onLivingTick(EntityTickEvent.Post event) {
        // EntityTickEvent.Post 的 getEntity() 是 Entity；下面两个入口都要 LivingEntity，先收窄。
        if (!(event.getEntity() instanceof LivingEntity living)) return;
        ForgeEventHelpers.handleLivingTick(living);
        IBlockingWeapon.tickBlocking(living);
        // 鑷畾涔夋晥鏋滐細鍙岀閮戒細杩涳紝鏈嶅姟绔窇閫昏緫銆佸鎴风鍙€掕鏃讹紙瑙?CustomEffects#tick锛?
        org.bytechen.rottenruins.overworld.registry.effect.customEffect.CustomEffects
                .tick(living);
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!event.getEntity().level().isClientSide()) ForgeEventHelpers.handleLivingDeath(event);
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        AnomalyCommand.register(event);
        SpreadCommand.register(event);
        CollapseCommand.register(event);
        BlackHoleCommand.register(event);
        ThreatCommand.register(event);
        CustomEffectCommand.register(event);
        HighPotentialCommand.register(event);
        CrimsonVowCommand.register(event);
        MeteorEventCommand.register(event);
        MagicStatsCommand.register(event);
        SilentBellCommand.register(event);
    }
}
