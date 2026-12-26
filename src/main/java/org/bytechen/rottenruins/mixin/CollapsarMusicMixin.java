package org.bytechen.rottenruins.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.sounds.Music;
import net.minecraft.world.entity.Entity;
import org.bytechen.rottenruins.overworld.registry.SoundEventRegistry;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.apostle.CollapsarEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MusicManager.class)
public abstract class CollapsarMusicMixin {
    @Unique
    private static final double rottenRuins$BATTLE_MUSIC_RANGE = 64.0D;
    @Unique
    private static final int rottenRuins$BATTLE_MUSIC_GRACE_TICKS = 200;
    @Unique
    private Music rottenRuins$collapsarBattleMusic;
    @Unique
    private CollapsarEntity rottenRuins$lastCombatBoss;
    @Unique
    private long rottenRuins$lastCombatTick;

    @Shadow
    public abstract void stopPlaying(Music music);

    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;getSituationalMusic()Lnet/minecraft/sounds/Music;"))
    private Music rottenRuins$selectBattleMusic(Minecraft minecraft) {
        var level = minecraft.level;
        var player = minecraft.player;
        if (rottenRuins$lastCombatBoss != null && rottenRuins$lastCombatBoss.level() != level) {
            rottenRuins$endBattleMusic();
        }
        if (level != null && player != null && player.isAlive() && !player.isSpectator()) {
            var nearby = level.getEntitiesOfClass(CollapsarEntity.class,
                    player.getBoundingBox().inflate(rottenRuins$BATTLE_MUSIC_RANGE),
                    boss -> boss.isAlive() && boss.isInCombat() && boss.distanceToSqr(player)
                            <= rottenRuins$BATTLE_MUSIC_RANGE * rottenRuins$BATTLE_MUSIC_RANGE);
            if (!nearby.isEmpty()) {
                rottenRuins$lastCombatBoss = nearby.get(0);
                rottenRuins$lastCombatTick = level.getGameTime();
                if (rottenRuins$collapsarBattleMusic == null) {
                    rottenRuins$collapsarBattleMusic = new Music(
                            SoundEventRegistry.COLLAPSAR_BATTLE.getHolder().orElseThrow(), 0, 0, true);
                }
                return rottenRuins$collapsarBattleMusic;
            }
            // 目标切换和短暂丢失追踪不立即结束音乐。
            if (rottenRuins$lastCombatBoss != null && !rottenRuins$lastCombatBoss.isDeadOrDying()
                    && rottenRuins$lastCombatBoss.getRemovalReason() != Entity.RemovalReason.KILLED
                    && level.getGameTime() - rottenRuins$lastCombatTick < rottenRuins$BATTLE_MUSIC_GRACE_TICKS) {
                return rottenRuins$collapsarBattleMusic;
            }
        }

        rottenRuins$endBattleMusic();
        return minecraft.getSituationalMusic();
    }

    @Unique
    private void rottenRuins$endBattleMusic() {
        if (rottenRuins$lastCombatBoss != null) {
            rottenRuins$lastCombatBoss = null;
            stopPlaying(rottenRuins$collapsarBattleMusic);
        }
    }
}
