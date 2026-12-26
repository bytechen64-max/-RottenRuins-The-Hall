package org.bytechen.rottenruins.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.apostle.CollapsarEntity;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class CollapsarCommand {
    private static final int DEFAULT_RADIUS = 32;

    private CollapsarCommand() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(literal("collapsar")
                .requires(source -> source.hasPermission(2))
                .then(literal("skill4")
                        .executes(ctx -> castSkillFour(ctx.getSource(), DEFAULT_RADIUS))
                        .then(argument("radius", IntegerArgumentType.integer(1, 128))
                                .executes(ctx -> castSkillFour(ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "radius"))))));
    }

    private static int castSkillFour(CommandSourceStack source, int radius) {
        Vec3 center = source.getPosition();
        double radiusSquared = (double) radius * radius;
        var bosses = source.getLevel().getEntitiesOfClass(CollapsarEntity.class, new AABB(center, center).inflate(radius),
                boss -> boss.isAlive() && boss.distanceToSqr(center) <= radiusSquared);
        if (bosses.isEmpty()) {
            source.sendFailure(Component.literal(radius + " 格内没有存活的萨米使徒。"));
            return 0;
        }

        int started = 0;
        for (CollapsarEntity boss : bosses) {
            if (boss.tryStartSkillFourForTest()) started++;
        }
        if (started == 0) {
            source.sendFailure(Component.literal("附近的萨米使徒正在瞬移、转阶段、执行死亡力场或已在释放裂空斩。"));
            return 0;
        }
        int skipped = bosses.size() - started;
        String message = "已让 " + started + " 个萨米使徒释放裂空斩，跳过 " + skipped + " 个。";
        source.sendSuccess(() -> Component.literal(message), false);
        return started;
    }
}
