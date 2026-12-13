package org.bytechen.rottenruins.content.magic.spell;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.bytechen.rottenruins.content.magic.base.CMagicBaseItem;
import org.bytechen.rottenruins.core.magic.model.MagicType;
import org.bytechen.rottenruins.core.magic.model.SpellDefinition;
import org.bytechen.rottenruins.core.magic.model.UsingType;
import org.bytechen.rottenruins.event.impl.StormSurgeHandler;
import org.bytechen.rottenruins.gameplay.magic.spell.MagicCastContext;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.skills.StormMantaEntity;
import org.jetbrains.annotations.NotNull;

/**
 * 风暴潮：向前扔出一只无重力的魔鬼鱼，飞 10 格后炸成 3×3 的水漩涡。
 *
 * <p>魔鬼鱼飞行途中沿飞行方向击退目标、每秒 2 次 16 点伤害并减速；漩涡持续 20 秒做同样的判定。
 * 从施法到漩涡消失的这 20 秒里，施法者的攻击距离与攻击速度翻倍（见
 * {@link StormSurgeHandler#grantCasterBuffs}）。</p>
 */
public class StormSurgeSpell extends CMagicBaseItem {

    private static final int MANA_COST = 800;
    private static final int COOLDOWN_TICKS = 400;
    private static final double SPAWN_DISTANCE = 1.2D;

    public StormSurgeSpell() {
        super(defaultProperties(), SpellDefinition.builder(UsingType.IMMEDIATELY, MagicType.WATER)
                .manaCost(MANA_COST)
                .cooldownTicks(COOLDOWN_TICKS)
                .damage(StormSurgeHandler.DAMAGE)
                .build());
    }

    @Override
    public boolean cast(@NotNull ServerPlayer caster, @NotNull ItemStack stack,
                        @NotNull MagicCastContext ctx) {
        ServerLevel level = caster.serverLevel();
        Vec3 direction = caster.getLookAngle();
        Vec3 spawnPos = caster.getEyePosition().add(direction.scale(SPAWN_DISTANCE));

        StormMantaEntity.spawnSkill(level, caster, spawnPos, direction);

        level.sendParticles(ParticleTypes.BUBBLE_POP, spawnPos.x, spawnPos.y, spawnPos.z,
                24, 0.5D, 0.35D, 0.5D, 0.12D);
        level.playSound(null, caster.blockPosition(), SoundEvents.CONDUIT_ACTIVATE,
                SoundSource.PLAYERS, 0.9F, 1.25F);
        return true;
    }
}
