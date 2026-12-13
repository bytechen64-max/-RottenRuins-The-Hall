package org.bytechen.rottenruins.advancement;

import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.bytechen.rottenruins.HallMod;

/** Registers and fires custom advancement criteria. */
public final class RotAdvancementTriggers {
    public static final DeferredRegister<CriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPE, HallMod.MODID);

    static {
        TRIGGERS.register(FirstJoinTrigger.ID.getPath(), () -> FirstJoinTrigger.INSTANCE);
        TRIGGERS.register(SourceMilestoneTrigger.ID.getPath(), () -> SourceMilestoneTrigger.INSTANCE);
    }

    private RotAdvancementTriggers() {
    }

    public static void triggerFirstJoin(ServerPlayer player) {
        FirstJoinTrigger.INSTANCE.trigger(player);
    }

    public static void triggerSourceMilestone(ServerPlayer player, SourceMilestoneTrigger.Milestone milestone) {
        SourceMilestoneTrigger.INSTANCE.trigger(player, milestone);
    }
}
