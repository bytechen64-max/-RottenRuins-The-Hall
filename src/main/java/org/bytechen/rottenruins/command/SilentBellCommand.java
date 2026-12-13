package org.bytechen.rottenruins.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.gameplay.bell.SilentBellEntry;
import org.bytechen.rottenruins.gameplay.bell.SilentBellState;
import org.bytechen.rottenruins.platform.forge.bell.SilentBellService;
import org.bytechen.rottenruins.platform.forge.bell.SilentBellStore;

/**
 * 缄默之钟的手动入口：
 *
 * <pre>
 * /rotten_ruins bell                 让执行者钟响一次（随机激活，可能空响）
 * /rotten_ruins bell &lt;player&gt;        指定玩家
 * /rotten_ruins bell state [player]  查看当前 8 条词条的激活状态
 * /rotten_ruins bell reset [player]  清空后重新按难度播种
 * </pre>
 */
public final class SilentBellCommand {

    private SilentBellCommand() {
    }

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal(HallMod.MODID)
                .then(Commands.literal("bell")
                        .executes(ctx -> ring(ctx, ctx.getSource().getPlayerOrException()))
                        .then(Commands.literal("state")
                                .executes(ctx -> showState(ctx, ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> showState(ctx, EntityArgument.getPlayer(ctx, "target")))))
                        .then(Commands.literal("reset")
                                .executes(ctx -> reset(ctx, ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> reset(ctx, EntityArgument.getPlayer(ctx, "target")))))
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> ring(ctx, EntityArgument.getPlayer(ctx, "target"))))));
    }

    private static int ring(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        SilentBellService.ensureSeeded(player);
        SilentBellEntry picked = SilentBellService.ring(player);
        SilentBellState state = SilentBellStore.load(player);
        if (picked == null) {
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "command.rotten_ruins.bell.empty",
                    player.getDisplayName(),
                    state.rings(),
                    state.activatedCount(),
                    SilentBellState.capFor(SilentBellService.currentTier(), state.rings())), true);
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "command.rotten_ruins.bell.activated",
                player.getDisplayName(),
                picked.entryName(),
                state.activatedCount()), true);
        return 1;
    }

    private static int showState(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        SilentBellState state = SilentBellStore.load(player);
        StringBuilder builder = new StringBuilder();
        for (SilentBellEntry entry : SilentBellEntry.values()) {
            if (builder.length() > 0) {
                builder.append("  ");
            }
            builder.append(state.isActive(entry.index()) ? "§b" : "§8").append(entry.entryName());
        }
        String line = builder.toString();
        ctx.getSource().sendSuccess(() -> Component.literal("§7缄默之钟§8 · §7响数 ")
                .append(Component.literal(String.valueOf(state.rings())))
                .append(Component.literal(" §8· §7已激活 ")
                        .append(Component.literal(String.valueOf(state.activatedCount())))
                        .append(Component.literal("/8 §8· §7保底 ")
                                .append(Component.literal(state.pity() + "/" + SilentBellState.PITY_THRESHOLD))))
                .append(Component.literal("\n" + line)), false);
        return state.activatedCount();
    }

    private static int reset(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        SilentBellService.reset(player);
        SilentBellService.ensureSeeded(player);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "command.rotten_ruins.bell.reset", player.getDisplayName()), true);
        return 1;
    }
}
