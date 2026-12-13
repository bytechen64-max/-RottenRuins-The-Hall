package org.bytechen.rottenruins.command;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.core.magic.model.MagicType;
import org.bytechen.rottenruins.gameplay.magic.stats.MagicStats;
import org.bytechen.rottenruins.overworld.registry.RegisterAttributes;

import static net.minecraft.commands.Commands.literal;

/**
 * 魔法数值自检：{@code /rotten_ruins stats}。
 *
 * <p>「法强 / 冷却缩减是不是真的挂到玩家身上了」「手上这个法术最终冷却几 tick」
 * 这类问题看不出来，所以直接把属性值、乘区结果和最终冷却打出来。
 * 数值来自和施法完全相同的读取路径（{@link MagicStats} + {@link RegisterAttributes}），
 * 所以这里的数字就是施法时用的数字。</p>
 */
public final class MagicStatsCommand {

    private MagicStatsCommand() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(literal(HallMod.MODID)
                .then(literal("stats")
                        .executes(ctx -> report(ctx.getSource()))));
    }

    private static int report(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("只能由玩家执行（/rotten_ruins stats）"));
            return 0;
        }

        double power = RegisterAttributes.valueOf(player, RegisterAttributes.SPELL_POWER, 0.0d);
        double reduction = RegisterAttributes.valueOf(player, RegisterAttributes.COOLDOWN_REDUCTION, 0.0d);
        double slots = RegisterAttributes.valueOf(player, RegisterAttributes.MAGIC_SLOTS, 0.0d);

        ItemStack held = player.getMainHandItem();
        double multiplier = MagicStats.damageMultiplier(player, held);
        int cooldown = MagicStats.cooldownTicks(player, held);
        int baseCooldown = 0;
        if (MagicStats.spellOf(held) != null) {
            baseCooldown = Math.max(0, MagicStats.spellOf(held).baseCooldownTicks());
        }

        line(source, "通用法强", String.format("%.2f", power), ChatFormatting.AQUA);
        StringBuilder school = new StringBuilder();
        for (MagicType type : MagicType.values()) {
            double value = RegisterAttributes.valueOf(player, RegisterAttributes.spellPowerOf(type), 0.0d);
            if (value != 0.0d) {
                if (school.length() > 0) {
                    school.append("  ");
                }
                school.append(type.name().toLowerCase(java.util.Locale.ROOT)).append('=')
                        .append(String.format("%.2f", value));
            }
        }
        line(source, "流派法强", school.length() == 0 ? "无" : school.toString(), ChatFormatting.DARK_AQUA);
        line(source, "冷却缩减", String.format("%.1f%%", reduction), ChatFormatting.GOLD);
        line(source, "额外法术槽", String.format("%.0f", slots), ChatFormatting.LIGHT_PURPLE);
        line(source, "伤害倍率（手上物品）", String.format("x%.3f", multiplier), ChatFormatting.RED);
        if (baseCooldown > 0) {
            line(source, "冷却（手上法术）", baseCooldown + " -> " + cooldown + " tick", ChatFormatting.YELLOW);
        } else {
            line(source, "冷却（手上法术）", "手上不是法术物品", ChatFormatting.GRAY);
        }
        return 1;
    }

    private static void line(CommandSourceStack source, String label, String value, ChatFormatting color) {
        source.sendSuccess(() -> Component.literal(label + "：").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(value).withStyle(color)), false);
    }
}
