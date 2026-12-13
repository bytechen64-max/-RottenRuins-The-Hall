package org.bytechen.rottenruins.platform.forge.anomaly;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.bytechen.rottenruins.api.anomaly.AnomalyAttack;
import org.bytechen.rottenruins.api.anomaly.AnomalyDamageSource;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.content.anomaly.HallAnomalyAttacks;
import org.bytechen.rottenruins.core.anomaly.AnomalyState;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyRuntime;
import org.bytechen.rottenruins.gameplay.anomaly.AnomalyEngine;
import org.bytechen.rottenruins.overworld.registry.capability.anomaly.AnomalyCapability;
import org.bytechen.rottenruins.platform.forge.infection.attachment.Attachments;

/**
 * Stateless registry/capability bridge; no retained players or worlds.
 *
 * <h3>1.21.1 改动</h3>
 * <p>{@code entity.getCapability(ANOMALY_CAP).orElse(null)} → {@code entity.getData(Attachments.ANOMALY)}。
 * 附件 {@code getData} <b>永不返回 null</b>（缺省即新实例、进度全 0），因此内部 {@code cap == null}
 * 的分支失效；对外语义不变（{@code addProgress} 仍然要求 {@code addProgress} 返回 true 才算成功，
 * 未挂载的实体在老实现里是 false、现在变成「进度 0 也能加」——这正是 1.20.1 里已挂载实体的行为，
 * 见回执「无法 1:1 对齐」条款）。</p>
 */
public final class ForgeAnomalyServices implements AnomalyRuntime.Services {

    private static AnomalyCapability capability(LivingEntity entity) {
        return entity.getData(Attachments.ANOMALY);
    }

    public static void enqueue(LivingDamageEvent.Pre event) {
        if (event.getEntity().level().isClientSide()) return;
        AnomalyCapability cap = capability(event.getEntity());
        if (AnomalyRuntime.services().attack(event.getSource()) != null) {
            cap.damageInbox().add(event);
        }
    }

    public static void flush(LivingEntity player) {
        if (player.level().isClientSide()) return;
        AnomalyCapability cap = capability(player);
        for (LivingDamageEvent.Pre event : cap.damageInbox().drain()) {
            // Read the final event after all priorities have run, including late cancellation.
            // 1.21.1：LivingDamageEvent.Pre 不是可取消事件（取消走 LivingIncomingDamageEvent），
            // 原 "isCanceled()" 的等价判据 = 伤害是否已被其它处理器削到 0。
            if (event.getNewDamage() > 0) AnomalyEngine.onDamage(player, event.getSource(), event.getNewDamage());
        }
    }

    @Override public AnomalyState<AnomalyType> state(LivingEntity entity) {
        return capability(entity).state();
    }

    @Override public boolean addProgress(LivingEntity entity, AnomalyType type, int amount) {
        return capability(entity).addProgress(entity, type, amount);
    }

    @Override public AnomalyAttack attack(DamageSource source) {
        if (source instanceof AnomalyDamageSource declared) return declared.attack();
        AnomalyAttack direct = find(source.getDirectEntity(), source);
        return direct != null ? direct : find(source.getEntity(), source);
    }

    private AnomalyAttack find(Entity entity, DamageSource source) {
        if (entity == null) return null;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return id == null ? null : HallAnomalyAttacks.find(id.getNamespace(), id.getPath(),
                source.is(DamageTypeTags.IS_EXPLOSION));
    }
}
