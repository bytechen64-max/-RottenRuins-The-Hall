package org.bytechen.rottenruins.overworld.registry.corruption;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.AxeItem;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.bytechen.rottenruins.HallMod;

import java.util.function.Supplier;

/**
 * 腐化系物品注册表 —— 简化版移植。
 *
 * <p>材料 / 粗制工具 / 注射器 / 刷怪蛋；技能类物品（红矮星弓、文件系统、注毒军刀、七宗罪、
 * 芯片、调试器）按既定决策不移植。注射器暂为无功能物品，转化逻辑留待机制层补齐。</p>
 */
@SuppressWarnings("removal")
public class CorruptionItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(BuiltInRegistries.ITEM, HallMod.MODID);

    private static DeferredHolder<Item, Item> simple(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties()));
    }

    private static DeferredHolder<Item, Item> egg(String name, Supplier<? extends EntityType<? extends Mob>> type) {
        return ITEMS.register(name + "_spawn_egg",
                () -> new DeferredSpawnEggItem(type, -1, -1, new Item.Properties()));
    }

    public static final DeferredHolder<Item, Item> INFECTION_BONE = simple("infection_bone");
    public static final DeferredHolder<Item, Item> HARD_FRAGMENTS = simple("hard_fragments");
    public static final DeferredHolder<Item, Item> CHITIN_POLYMER = simple("chitin_polymer");
    public static final DeferredHolder<Item, Item> LIVE_MEAT = simple("live_meat");
    public static final DeferredHolder<Item, Item> HOST_MEAT = simple("host_meat");
    public static final DeferredHolder<Item, Item> HOST_CARAPACE = simple("host_carapace");
    public static final DeferredHolder<Item, Item> HOST_TOOTH = simple("host_tooth");
    public static final DeferredHolder<Item, Item> DEGENERATE_HEART = simple("degenerate_heart");
    public static final DeferredHolder<Item, Item> LONG_ARM_BEAST_HEAD = simple("long_arm_beast_head");
    public static final DeferredHolder<Item, Item> LONG_ARM_BEAST_TOOTH = simple("long_arm_beast_tooth");
    public static final DeferredHolder<Item, Item> ACID_SAC = simple("acid_sac");
    public static final DeferredHolder<Item, Item> ACID_BALL = simple("acid_ball");

    public static final DeferredHolder<Item, Item> SYRINGE = ITEMS.register("syringe",
            () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, Item> SYRINGE_BLOODY_CONCENTRATE = ITEMS.register("syringe_bloody_concentrate",
            () -> new Item(new Item.Properties().stacksTo(1)));

    private static final Tier CRUDE_TIER = new Tier() {
        @Override public int getUses() { return 131; }
        @Override public float getSpeed() { return 4.0F; }
        @Override public float getAttackDamageBonus() { return 0.5F; }
        /**
         * 1.21.1：{@code Tier#getLevel()} 已删除，采掘等级改由 {@code INCORRECT_FOR_*_TOOL} 标签表达。
         *
         * <p>原 {@code getLevel() == 1} → STONE 档。依据不是猜测：本 Tier 的
         * {@code getUses()=131} / {@code getSpeed()=4.0F} / {@code getEnchantmentValue()=5}
         * 与 nf212 {@code Tiers.STONE(...)} <b>三项逐值相同</b>；
         * {@code getAttackDamageBonus()} 0.5F（STONE 为 1.0F）是自定义设计，
         * 而采掘判定只看本方法返回的标签，与攻击加成无关。</p>
         */
        @Override public net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> getIncorrectBlocksForDrops() {
            return BlockTags.INCORRECT_FOR_STONE_TOOL;
        }
        @Override public int getEnchantmentValue() { return 5; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(Items.ROTTEN_FLESH); }
    };

    public static final DeferredHolder<Item, Item> CRUDE_SWORD = ITEMS.register("crude_sword",
            () -> new SwordItem(CRUDE_TIER, new Item.Properties()
                    .attributes(SwordItem.createAttributes(CRUDE_TIER, 3, -2.4F))));
    public static final DeferredHolder<Item, Item> CRUDE_AXE = ITEMS.register("crude_axe",
            () -> new org.bytechen.rottenruins.content.combat.slash.axe.CrudeAxe(
                    CRUDE_TIER, 6.0F, -3.2F, new Item.Properties()));
    public static final DeferredHolder<Item, Item> CRUDE_PICKAXE = ITEMS.register("crude_pickaxe",
            () -> new PickaxeItem(CRUDE_TIER, new Item.Properties()
                    .attributes(DiggerItem.createAttributes(CRUDE_TIER, 1, -2.8F))));
    public static final DeferredHolder<Item, Item> CRUDE_SHOVEL = ITEMS.register("crude_shovel",
            () -> new ShovelItem(CRUDE_TIER, new Item.Properties()
                    .attributes(DiggerItem.createAttributes(CRUDE_TIER, 1.5F, -3.0F))));
    public static final DeferredHolder<Item, Item> CRUDE_HOE = ITEMS.register("crude_hoe",
            () -> new HoeItem(CRUDE_TIER, new Item.Properties()
                    .attributes(DiggerItem.createAttributes(CRUDE_TIER, -2, -1.0F))));

    public static final DeferredHolder<Item, Item> CORRUPTION_ZOMBIE_SPAWN_EGG = egg("corruption_zombie", CorruptionEntityTypes.CORRUPTION_ZOMBIE);
    public static final DeferredHolder<Item, Item> CORRUPTION_PLAYER_SPAWN_EGG = egg("corruption_player", CorruptionEntityTypes.CORRUPTION_PLAYER);
    public static final DeferredHolder<Item, Item> CORRUPTION_COW_SPAWN_EGG = egg("corruption_cow", CorruptionEntityTypes.CORRUPTION_COW);
    public static final DeferredHolder<Item, Item> CORRUPTION_SHEEP_SPAWN_EGG = egg("corruption_sheep", CorruptionEntityTypes.CORRUPTION_SHEEP);
    public static final DeferredHolder<Item, Item> CORRUPTION_PIG_SPAWN_EGG = egg("corruption_pig", CorruptionEntityTypes.CORRUPTION_PIG);
    public static final DeferredHolder<Item, Item> CORRUPTION_BAT_SPAWN_EGG = egg("corruption_bat", CorruptionEntityTypes.CORRUPTION_BAT);
    public static final DeferredHolder<Item, Item> CORRUPTION_SKELETON_SPAWN_EGG = egg("corruption_skeleton", CorruptionEntityTypes.CORRUPTION_SKELETON);
    public static final DeferredHolder<Item, Item> CORRUPTION_BONE_RUINS_SPAWN_EGG = egg("corruption_bone_ruins", CorruptionEntityTypes.CORRUPTION_BONE_RUINS);
    public static final DeferredHolder<Item, Item> CORRUPTION_VILLAGER_SPAWN_EGG = egg("corruption_villager", CorruptionEntityTypes.CORRUPTION_VILLAGER);
    public static final DeferredHolder<Item, Item> CORRUPTION_WOLF_SPAWN_EGG = egg("corruption_wolf", CorruptionEntityTypes.CORRUPTION_WOLF);
    public static final DeferredHolder<Item, Item> CORRUPTION_CHICKEN_SPAWN_EGG = egg("corruption_chicken", CorruptionEntityTypes.CORRUPTION_CHICKEN);
    public static final DeferredHolder<Item, Item> DEGENERATE_PIG_SPAWN_EGG = egg("degenerate_pig", CorruptionEntityTypes.DEGENERATE_PIG);
    public static final DeferredHolder<Item, Item> DEGENERATE_ZOMBIE_SPAWN_EGG = egg("degenerate_zombie", CorruptionEntityTypes.DEGENERATE_ZOMBIE);
    public static final DeferredHolder<Item, Item> DEGENERATE_VILLAGER_SPAWN_EGG = egg("degenerate_villager", CorruptionEntityTypes.DEGENERATE_VILLAGER);
    public static final DeferredHolder<Item, Item> DEGENERATE_COW_SPAWN_EGG = egg("degenerate_cow", CorruptionEntityTypes.DEGENERATE_COW);
    public static final DeferredHolder<Item, Item> GROVELER_SPAWN_EGG = egg("groveler", CorruptionEntityTypes.GROVELER);
    public static final DeferredHolder<Item, Item> ATTACKER_SPAWN_EGG = egg("attacker", CorruptionEntityTypes.ATTACKER);
    public static final DeferredHolder<Item, Item> BEARER_SPAWN_EGG = egg("bearer", CorruptionEntityTypes.BEARER);
    public static final DeferredHolder<Item, Item> LONG_ARM_BEAST_SPAWN_EGG = egg("long_arm_beast", CorruptionEntityTypes.LONG_ARM_BEAST);
    public static final DeferredHolder<Item, Item> SHOCKER_SPAWN_EGG = egg("shocker", CorruptionEntityTypes.SHOCKER);
    public static final DeferredHolder<Item, Item> HUMUS_COLUMN_SPAWN_EGG = egg("humus_column", CorruptionEntityTypes.HUMUS_COLUMN);
    public static final DeferredHolder<Item, Item> SUMMONING_PILLAR_SPAWN_EGG = egg("summoning_pillar", CorruptionEntityTypes.SUMMONING_PILLAR);
    public static final DeferredHolder<Item, Item> ORIGINAL_BUG_SPAWN_EGG = egg("original_bug", CorruptionEntityTypes.ORIGINAL_BUG);
}
