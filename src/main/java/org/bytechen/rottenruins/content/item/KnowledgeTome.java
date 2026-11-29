package org.bytechen.rottenruins.content.item;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.bytechen.rottenruins.overworld.registry.RegisterAttributes;

/**
 * 学识：右键使用，永久 +1 通用法强 +1 法术槽。
 *
 * <p>每种学识每个玩家最多吃 {@link #MAX_USES} 次（记在玩家持久化数据里），
 * 用过的次数用属性修饰器的名字区分，所以多次使用不会互相覆盖。</p>
 */
public class KnowledgeTome extends Item {

    public static final int MAX_USES = 2;

    /** 三个分支各自一条使用次数。 */
    public enum Branch {
        MORTAL, INFERNAL, END
    }

    private final Branch branch;

    public KnowledgeTome(Branch branch) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
        this.branch = branch;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer server)) {
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        int used = usedCount(server, branch);
        if (used >= MAX_USES) {
            server.displayClientMessage(
                    Component.translatable("message.rotten_ruins.knowledge_exhausted").withStyle(ChatFormatting.RED),
                    true);
            return InteractionResultHolder.fail(stack);
        }
        grant(server, branch, used);
        setUsedCount(server, branch, used + 1);
        if (!server.getAbilities().instabuild) {
            stack.shrink(1);
        }
        server.displayClientMessage(
                Component.translatable("message.rotten_ruins.knowledge.gained." + key()).withStyle(ChatFormatting.AQUA),
                true);
        server.playNotifySound(SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 1.15F);
        return InteractionResultHolder.success(stack);
    }

    /** 三种学识各有一句「来自…的知识」简介，颜色由 lang 里的 {@code §[rrs:grad:…]} 渐变决定。 */
    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.rotten_ruins.knowledge.desc." + key())
                .withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, level, tooltip, flag);
    }

    /** lang 键后缀：mortal / infernal / end。 */
    private String key() {
        return branch.name().toLowerCase(Locale.ROOT);
    }

    /** 这个玩家对该种学识已经吃了几次。 */
    public static int usedCount(ServerPlayer player, Branch branch) {
        return player.getPersistentData().getInt(dataKey(branch));
    }

    /**
     * 按持久化数据里记的使用次数，把法强 / 法术槽补回来。
     *
     * <p>玩家死亡重生、换维度（含进末地门）时会换一个新的 {@code ServerPlayer}，
     * 属性修饰器不一定跟着过去，所以在这几个时机重新结算一次；{@link #addPermanent}
     * 自己会按 UUID 去重，重复调用不会叠加。</p>
     */
    public static void reapply(ServerPlayer player) {
        reapply(player, null);
    }

    /**
     * ? {@code dataSource}??????/?????????????????? {@code player} ???
     *
     * <p>????????????????????????????????????? 0?
     * ??"??????????"??????????????????????
     * ???? tick / ???????</p>
     */
    public static void reapply(ServerPlayer player, @Nullable Player dataSource) {
        for (Branch branch : Branch.values()) {
            int used = Math.min(MAX_USES, usedCount(player, branch));
            if (dataSource instanceof ServerPlayer source) {
                used = Math.max(used, Math.min(MAX_USES, usedCount(source, branch)));
                if (used > usedCount(player, branch)) {
                    setUsedCount(player, branch, used);
                }
            }
            for (int index = 0; index < used; index++) {
                grant(player, branch, index);
            }
        }
    }

    /** ??????????????????????? tick ????? */
    public static boolean bonusMissing(ServerPlayer player) {
        for (Branch branch : Branch.values()) {
            int used = Math.min(MAX_USES, usedCount(player, branch));
            if (used <= 0) {
                continue;
            }
            if (missing(player, RegisterAttributes.SPELL_POWER.get(), branch, used)
                    || missing(player, RegisterAttributes.MAGIC_SLOTS.get(), branch, used)) {
                return true;
            }
        }
        return false;
    }

    private static boolean missing(ServerPlayer player, @Nullable Attribute attribute, Branch branch, int used) {
        if (attribute == null) {
            return false;
        }
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return false;
        }
        for (int index = 0; index < used; index++) {
            String base = "rotten_ruins.knowledge." + branch.name().toLowerCase(Locale.ROOT) + "." + (index + 1);
            String suffix = attribute == RegisterAttributes.SPELL_POWER.get() ? ".power" : ".slot";
            UUID id = UUID.nameUUIDFromBytes((base + suffix).getBytes(StandardCharsets.UTF_8));
            if (instance.getModifier(id) == null) {
                return true;
            }
        }
        return false;
    }

    private static void setUsedCount(ServerPlayer player, Branch branch, int used) {
        player.getPersistentData().putInt(dataKey(branch), used);
    }

    private static String dataKey(Branch branch) {
        return "rotten_ruins.knowledge." + branch.name().toLowerCase(Locale.ROOT);
    }

    /** 第 {@code index} 次使用的修饰器：法强 +1、法术槽 +1。 */
    private static void grant(ServerPlayer player, Branch branch, int index) {
        String base = "rotten_ruins.knowledge." + branch.name().toLowerCase(Locale.ROOT) + "." + (index + 1);
        addPermanent(player, RegisterAttributes.SPELL_POWER.get(), base + ".power", 1.0D);
        addPermanent(player, RegisterAttributes.MAGIC_SLOTS.get(), base + ".slot", 1.0D);
    }

    private static void addPermanent(ServerPlayer player, @Nullable Attribute attribute, String name, double amount) {
        if (attribute == null) {
            return;
        }
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        UUID id = UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
        if (instance.getModifier(id) != null) {
            return;
        }
        instance.addPermanentModifier(new AttributeModifier(id, name, amount, AttributeModifier.Operation.ADDITION));
    }
}
