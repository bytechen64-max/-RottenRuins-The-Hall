package org.bytechen.rottenruins.platform.forge.anomaly;

import java.util.ArrayList;
import java.util.List;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Owned by one player's capability; drained after vanilla damage finishes, never stored globally. */
public final class AnomalyDamageInbox {
    private final List<LivingDamageEvent.Pre> pending = new ArrayList<>();

    public void add(LivingDamageEvent.Pre event) { pending.add(event); }

    public List<LivingDamageEvent.Pre> drain() {
        if (pending.isEmpty()) return List.of();
        List<LivingDamageEvent.Pre> result = new ArrayList<>(pending);
        pending.clear();
        return result;
    }
}
