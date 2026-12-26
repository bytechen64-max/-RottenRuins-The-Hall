package org.bytechen.rottenruins.overworld.registry;

import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.api.IAutoRenderableItem;
import org.bytechen.rottenruins.overworld.registry.items.BaseGlowingGeoItem;
import org.bytechen.rottenruins.overworld.registry.items.GeoItemRenderManager;
import org.bytechen.rottenruins.overworld.registry.items.VoidSword;
import org.bytechen.rottenruins.overworld.registry.items.InfEnderPearItem;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.bytechen.rottenruins.overworld.registry.items.*;
import org.bytechen.rottenruins.content.item.AnomalyMetalBoomerangItem;
import org.bytechen.rottenruins.content.item.IndexQueryArrayItem;
import org.bytechen.rottenruins.content.item.CompiledRedstoneDustItem;
import org.bytechen.rottenruins.content.item.CosmicBoomerangItem;
import org.bytechen.rottenruins.content.magic.ManaPlateItem;
import org.bytechen.rottenruins.content.magic.WandItem;
import org.bytechen.rottenruins.core.magic.model.MagicType;
import org.bytechen.rottenruins.content.magic.spell.FireBall;
import org.bytechen.rottenruins.content.magic.spell.SpearOfJudgment;
import org.bytechen.rottenruins.content.magic.spell.SuppressionField;
import org.bytechen.rottenruins.content.magic.spell.TidalPulse;
import org.bytechen.rottenruins.content.magic.spell.BriarSnare;
import org.bytechen.rottenruins.content.magic.spell.PurifyingLight;
import org.bytechen.rottenruins.content.magic.spell.ArcaneStep;
import org.bytechen.rottenruins.content.magic.spell.Sprint;
import org.bytechen.rottenruins.content.magic.spell.ShieldWard;
import org.bytechen.rottenruins.content.magic.spell.BarkArmor;
import org.bytechen.rottenruins.content.magic.spell.FreezingRain;
import org.bytechen.rottenruins.content.magic.spell.FlameSlash;
import org.bytechen.rottenruins.content.magic.spell.HolyWings;
import org.bytechen.rottenruins.content.magic.spell.BlackHoleSpell;

import java.util.function.Supplier;

public class RegisterItem {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, HallMod.MODID);

    public static final RegistryObject<Item> HALL_BOOMERANG = ITEMS.register("hall_boomerang", HallBoomerangItem::new);
    public static final RegistryObject<Item> COSMIC_BOOMERANG = ITEMS.register("cosmic_boomerang", CosmicBoomerangItem::new);
    public static final RegistryObject<Item> LIGHT_ANOMALY_BOOMERANG = ITEMS.register("light_anomaly_boomerang",
            () -> new AnomalyMetalBoomerangItem(6.0F, 8));
    public static final RegistryObject<Item> HEAVY_ANOMALY_BOOMERANG = ITEMS.register("heavy_anomaly_boomerang",
            () -> new AnomalyMetalBoomerangItem(9.0F, 20));

    public static RegistryObject<Item> registerSimpleItem(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().stacksTo(64)));
    
}

    private static RegistryObject<Item> registerFilledManaBottle(String name) {
        return ITEMS.register(name,()->new Item(new Item.Properties().stacksTo(64).craftRemainder(MANA_BOTTLE.get())));
    }

    /**
     * Registers an item that implements {@link IAutoRenderableItem} and also
     * adds it to {@link GeoItemRenderManager} for automatic Geo model/renderer creation.
     * <p>
     * This mirrors the entity auto-registration pattern ({@code SplendidingEntityManager.registerAll}).
     * </p>
     *
     * @param name     registry name
     * @param supplier supplier for the item instance
     * @param <T>      item type implementing IAutoRenderableItem
     * @return RegistryObject holding the registered item
     */
    public static <T extends Item & IAutoRenderableItem> RegistryObject<T> registerGeoItem(
            String name, Supplier<T> supplier) {
        RegistryObject<T> regObj = ITEMS.register(name, supplier);
        GeoItemRenderManager.register(name, regObj);
        return regObj;
    }

    /**
     * Registers an existing {@link RegistryObject} item with {@link GeoItemRenderManager}
     * for automatic renderer creation. Use this when the item registration doesn't go through
     * {@link #registerGeoItem} directly.
     *
     * @param name   the registry name (same as used in ITEMS.register)
     * @param regObj the already-registered item
     * @param <T>    item type implementing IAutoRenderableItem
     * @return the same RegistryObject for chaining
     */
    public static <T extends Item & IAutoRenderableItem> RegistryObject<T> registerGeoRenderer(
            String name, RegistryObject<T> regObj) {
        GeoItemRenderManager.register(name, regObj);
        return regObj;
    }

    public static RegistryObject<Item> registerSpawnEgg(String name,
                                                        Supplier<? extends EntityType<? extends Mob>> entityTypeSupplier) {
        return ITEMS.register(name + "_spawn_egg",
                () -> new ForgeSpawnEggItem(entityTypeSupplier, -1, -1, new Item.Properties().stacksTo(64)));
    }

    /**
     * 带自定义两色染色的刷怪蛋。颜色给 {@code -1} 时走原版默认（也就是"没有专门贴图"的朴素蛋）。
     */
    public static RegistryObject<Item> registerSpawnEgg(String name,
                                                        Supplier<? extends EntityType<? extends Mob>> entityTypeSupplier,
                                                        int primaryColor, int secondaryColor) {
        return ITEMS.register(name + "_spawn_egg",
                () -> new ForgeSpawnEggItem(entityTypeSupplier, primaryColor, secondaryColor,
                        new Item.Properties().stacksTo(64)));
    }



    public static final RegistryObject<Item> EXAMPLE_ITEM = registerSimpleItem("example_item");

    public static final RegistryObject<Item> INTRODUCTION = ITEMS.register("introduction",
            () -> new Item(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> SIMPLE_FIELD_METER = ITEMS.register("simple_field_meter",
            SimpleFieldMeterItem::new);

    /** VoidSword with cosmic starfield shader (from Live reference mod). */
    public static final RegistryObject<Item> VOID_SWORD = ITEMS.register("void_sword",
            VoidSword::new);

    /**
     * CrimsonVow — 同一个 {@code hall:cosmic} 遮罩填充 loader，但换了一整套
     * 着色器内容：深粉等离子漩涡（{@code style: 17}）而不是宇宙星空。
     * 模型走普通剑的 {@code minecraft:item/handheld}。
     */
    public static final RegistryObject<Item> DEATH_DAGGER = ITEMS.register("death_dagger", DeathDagger::new);

    public static final RegistryObject<Item> TRUE_COPPER = ITEMS.register("true_copper", TrueCopper::new);

    public static final RegistryObject<Item> CRIMSON_VOW = ITEMS.register("crimson_vow",
            CrimsonVow::new);

    /**
     * SilentDaylight（静默白昼）— 同一个 {@code hall:cosmic} loader，
     * 但走的是<b>水面湍流</b>那条片元路径（{@code style: 18}）。
     * 遮罩 {@code silent_daylight_mask} 把水灌进剑刃，剑柄留在水外。
     */
    public static final RegistryObject<Item> SILENT_DAYLIGHT = ITEMS.register("silent_daylight",
            SilentDaylight::new);

    /** Infested ender pearl — teleportation item with glitch twitch visual effect. */
    public static final RegistryObject<Item> INF_ENDER_PEAR = ITEMS.register("hall_ender_pear",
            () -> new InfEnderPearItem(new Item.Properties().stacksTo(16)));

    //impl
    public static final RegistryObject<BaseGlowingGeoItem> ACID_ANOMALY_EXTRACT =
            registerGeoItem("acid_anomaly_extract",
                    () -> new BaseGlowingGeoItem(
                            new Item.Properties().stacksTo(64), "acid_anomaly_extract", true));

    public static final RegistryObject<BaseGlowingGeoItem> COLD_ANOMALY_EXTRACT =
            registerGeoItem("cold_anomaly_extract",
                    () -> new BaseGlowingGeoItem(
                            new Item.Properties().stacksTo(64), "cold_anomaly_extract", true));

    public static final RegistryObject<BaseGlowingGeoItem> HEAT_ANOMALY_EXTRACT =
            registerGeoItem("heat_anomaly_extract",
                    () -> new BaseGlowingGeoItem(
                            new Item.Properties().stacksTo(64), "heat_anomaly_extract", true));

    // ---- 异常长铳 ----
    // 左键发射异常弹丸，副手持上面三种提取物右键装填；两个弹槽的显示由模型骨骼
    // A2~A5 / B2~B5 决定，不走 GeoItemRenderManager 的通用渲染器（见 AnomalyLongGunItemRenderer）。
    public static final RegistryObject<Item> ANOMALY_LONG_GUN = ITEMS.register("anomaly_long_gun",
            AnomalyLongGunItem::new);

    // ---- 王庭异常素材 ----
    // 三件王庭物质，各自承载一种异常损失：冰晶 → 冷、虚火 → 热、酸腐甲 → 纳酸。
    // 工作台里「左右两列铁锭 + 上下金锭」换成本系的异常提取物（见 RecipeProviderData）。
    // 它们本身只是材料：不带任何状态、不施加异常、没有 use()。
    /** 王庭冰晶 —— 冷异常的物质来源。 */
    public static final RegistryObject<Item> HALL_ICE_CRYSTAL =
            registerSimpleItem("hall_ice_crystal");
    /** 王庭虚火 —— 热异常的物质来源。 */
    public static final RegistryObject<Item> HALL_HOLLOW_FLAME =
            registerSimpleItem("hall_hollow_flame");
    /** 王庭酸腐甲 —— 纳酸异常的物质来源。 */
    public static final RegistryObject<Item> HALL_ACID_CARAPACE =
            registerSimpleItem("hall_acid_carapace");

    public static final RegistryObject<Item> HALL_TENDON = registerSimpleItem("hall_tendon");
    public static final RegistryObject<Item> VOID_SHARD = registerSimpleItem("void_shard");
    public static final RegistryObject<Item> HALL_BONE_FRAGMENTS = registerSimpleItem("hall_bone_fragments");
    public static final RegistryObject<Item> DOMITE_ORE = registerSimpleItem("domite_ore");
    public static final RegistryObject<Item> DOMITE_CRYSTAL = registerSimpleItem("domite_crystal");
    public static final RegistryObject<Item> DOMERITE_ORE = registerSimpleItem("domerite_ore");
    public static final RegistryObject<Item> DOMERITE_INGOT = registerSimpleItem("domerite_ingot");
    public static final RegistryObject<Item> DOMERITE_STICK = registerSimpleItem("domerite_stick");
    public static final RegistryObject<Item> BONECRUSHER_CORE = registerSimpleItem("bonecrusher_core");

    // domerite tools (alloy/netherite tier, stats scale with Y-level)
    public static final RegistryObject<Item> DOMERITE_SWORD = ITEMS.register("domerite_sword",
            () -> new DomeriteSword(new Item.Properties()));
    public static final RegistryObject<Item> DOMERITE_PICKAXE = ITEMS.register("domerite_pickaxe",
            () -> new DomeritePickaxe(new Item.Properties()));
    public static final RegistryObject<Item> DOMERITE_AXE = ITEMS.register("domerite_axe",
            () -> new DomeriteAxe(new Item.Properties()));
    public static final RegistryObject<Item> DOMERITE_SHOVEL = ITEMS.register("domerite_shovel",
            () -> new DomeriteShovel(new Item.Properties()));
    public static final RegistryObject<Item> DOMERITE_HOE = ITEMS.register("domerite_hoe",
            () -> new DomeriteHoe(new Item.Properties()));
    public static final RegistryObject<Item> DOMERITE_LONGSWORD = ITEMS.register("domerite_longsword",
            () -> new DomeriteLongsword(new Item.Properties()));

    /**
     * 凋零之刃 —— 钻石剑同级属性、双倍耐久，接挥砍体系。
     *
     * <p>命中 30% 概率挂凋零 3 秒；每挥砍 5 刀朝面向方向甩一颗蓝色凋零头颅。
     * 配方：正中钻石剑、上下各一颗凋零头颅、左右两列共 6 个灵魂土。</p>
     */
    public static final RegistryObject<Item> WITHERED_BLADE = ITEMS.register("withered_blade",
            WitheredBlade::new);

    // ══════════════════════════════════════════════════════════════
    // 魔法体系 · 物品
    // ══════════════════════════════════════════════════════════════
    // 本轮<b>只做注册与表现</b>（模型 + 译名 + 泛光），数值与法术效果一律留白。
    // 唯一的"行为"是光明法力板的 mask 泛光层，见下面 ManaPlateItem 那一段。
    //
    // 模型与译名都走 datagen（见 datagen/gen/ItemGenData 与 gen/lang/），
    // 不要手写 json —— 模型是按注册表自动遍历生成的，手写的文件会被覆盖。

    // ---- 法力板：各流派的基础板材 ----
    // 目前都是纯材料，两个例外：
    //   * 光明法力板 —— mask 泛光层（自发光）**和**剪影描边（纯色硬边 + 光雾）；
    //   * 火焰法力板 —— 只有剪影描边，颜色模式 "fire_2"（参考 shadertoy 的燃烧描边）。
    // 想让别的板也发光：放一张同画布的 <流派>_mana_plate_mask_glow.png，
    // 再把对应那行从 registerSimpleItem 换成
    // ITEMS.register(name, () -> new ManaPlateItem(props, <MaskLayerSpec>))。
    // 想让别的板也描边：在上面的构造参数后追加一个 ManaPlateItem.GlowOutline，
    // 见下面光明法力板那一行。
    //
    // 水板材对应 MagicType.WATER；各流派板材用于法杖合成与充能。
    public static final RegistryObject<Item> SOURCE_MANA_PLATE = registerSimpleItem("source_mana_plate");
    public static final RegistryObject<Item> DEATH_MANA_PLATE = registerSimpleItem("death_mana_plate");

    /**
     * 火焰法力板 —— 带「燃烧描边」（{@code ICustomOutline} + {@code "fire_2"} 颜色模式）。
     *
     * <p>不发光（没有 mask 泛光层），只描边：剪影外侧一条按参考 shadertoy「fire」烧起来的带子
     * （3D simplex 火焰 + 烟 + 火星），再叠全局光雾。和光明板一样走物品自描述，
     * 模型仍是 datagen 生成的 {@code minecraft:item/generated}。</p>
     *
     * <p>GUI 里不描边（{@link ManaPlateItem.GlowOutline#drawInGui()} = false）：
     * 它是可堆叠材料，GUI 的描边是逐物品就地合成的，代价会随件数线性涨。</p>
     */
    public static final RegistryObject<Item> FIRE_MANA_PLATE = ITEMS.register("fire_mana_plate",
            () -> new ManaPlateItem(new Item.Properties().stacksTo(64),
                    null, ManaPlateItem.FIRE_OUTLINE));

    /**
     * 光明法力板 —— 唯一同时带「泛光」与「泛光描边」的板材。
     *
     * <p>泛光走 {@code MaskLayerProvider}，描边走 {@code ICustomOutline} —— 两条路都是
     * 物品自描述，所以模型仍是 datagen 生成的 {@code minecraft:item/generated}，
     * 没有手写 JSON。描边 <b>只出现在轮廓外侧</b>，和贴在表面的泛光层不抢像素。</p>
     */
    public static final RegistryObject<Item> LIGHT_MANA_PLATE = ITEMS.register("light_mana_plate",
            () -> new ManaPlateItem(new Item.Properties().stacksTo(64),
                    ManaPlateItem.LIGHT_GLOW, ManaPlateItem.LIGHT_OUTLINE));

    public static final RegistryObject<Item> NATURE_MANA_PLATE = registerSimpleItem("nature_mana_plate");
    public static final RegistryObject<Item> VOID_MANA_PLATE = registerSimpleItem("void_mana_plate");
    public static final RegistryObject<Item> WATER_MANA_PLATE = registerSimpleItem("water_mana_plate");
    public static final RegistryObject<Item> MYSTERIOUS_MANA_PLATE = registerSimpleItem("mysterious_mana_plate");

    // ---- 催化剂 / 符文：目前是纯材料 ----
    public static final RegistryObject<Item> MAGIC_CATA = registerSimpleItem("magic_cata");
    public static final RegistryObject<Item> VOID_RUNE = registerSimpleItem("void_rune");

    // 元素储魔瓶用于板材灌注配方，合成后返还普通空储魔瓶。
    public static final RegistryObject<Item> MANA_BOTTLE = registerSimpleItem("mana_bottle");
    public static final RegistryObject<Item> LIGHT_MANA_BOTTLE = registerFilledManaBottle("light_mana_bottle");
    public static final RegistryObject<Item> FIRE_MANA_BOTTLE = registerFilledManaBottle("fire_mana_bottle");
    public static final RegistryObject<Item> WATER_MANA_BOTTLE = registerFilledManaBottle("water_mana_bottle");
    public static final RegistryObject<Item> NATURE_MANA_BOTTLE = registerFilledManaBottle("nature_mana_bottle");
    public static final RegistryObject<Item> VOID_MANA_BOTTLE = registerFilledManaBottle("void_mana_bottle");
    public static final RegistryObject<Item> DEATH_MANA_BOTTLE = registerFilledManaBottle("death_mana_bottle");
    public static final RegistryObject<Item> MYSTERIOUS_MANA_BOTTLE = registerFilledManaBottle("mysterious_mana_bottle");
    public static final RegistryObject<Item> SOURCE_CHARGE_SAND = registerSimpleItem("source_charge_sand");

    // 芯片：蓝色为空白基底，其它三种由空白芯片合成，暂不附加功能。
    public static final RegistryObject<Item> CHIP_NULL = registerSimpleItem("chip_null");
    public static final RegistryObject<Item> CHIP_ENHANCED = registerSimpleItem("chip_enhanced");
    public static final RegistryObject<Item> CHIP_SCAN = registerSimpleItem("chip_scan");
    public static final RegistryObject<Item> CHIP_EXTRACT = registerSimpleItem("chip_extract");

    /**
     * 索引查询阵列 —— 右键打开「缄默索引系统」。
     *
     * <p>行为只有一条：右键让服务端开菜单。开机校验动画（进度条 + 校验日志）、
     * 「校验成功，欢迎进入缄默索引系统」和后面的查询列表都在
     * {@code client/gui/IndexQueryScreen}；查询条目目前是空的，等数据源定下来再接。</p>
     */
    public static final RegistryObject<Item> INDEX_QUERY_ARRAY =
            ITEMS.register("index_query_array", IndexQueryArrayItem::new);


    //死亡
    public static final RegistryObject<Item> DEATH_STAR = registerSimpleItem("death_star");

    // ---- 法杖 ----
    // 空杖保留附魔作为合成基底；七系杖各储存 500 魔能，通用杖储存 2500。
    // 模型用 minecraft:item/handheld，由 ItemGenData 的 isHandheld 判定。
    public static final RegistryObject<Item> WAND = ITEMS.register("wand",
            () -> new WandItem(new Item.Properties().durability(512), MagicType.MYSTERIOUS, 0));
    public static final RegistryObject<Item> WAND_NATURE = ITEMS.register("wand_nature",
            () -> new WandItem(new Item.Properties().durability(512), MagicType.NATURE, WandItem.NORMAL_CAPACITY));
    public static final RegistryObject<Item> WAND_FIRE = ITEMS.register("wand_fire",
            () -> new WandItem(new Item.Properties().durability(512), MagicType.FIRE, WandItem.NORMAL_CAPACITY));
    public static final RegistryObject<Item> WAND_DEATH = ITEMS.register("wand_death",
            () -> new WandItem(new Item.Properties().durability(512), MagicType.DEATH, WandItem.NORMAL_CAPACITY));
    public static final RegistryObject<Item> WAND_LIGHT = ITEMS.register("wand_light",
            () -> new WandItem(new Item.Properties().durability(512), MagicType.LIGHT, WandItem.NORMAL_CAPACITY));
    public static final RegistryObject<Item> WAND_VOID = ITEMS.register("wand_void",
            () -> new WandItem(new Item.Properties().durability(512), MagicType.VOID, WandItem.NORMAL_CAPACITY));
    public static final RegistryObject<Item> WAND_WATER = ITEMS.register("wand_water",
            () -> new WandItem(new Item.Properties().durability(512), MagicType.WATER, WandItem.NORMAL_CAPACITY));
    public static final RegistryObject<Item> WAND_MYSTERIOUS = ITEMS.register("wand_mysterious",
            () -> new WandItem(new Item.Properties().durability(512), MagicType.MYSTERIOUS, WandItem.NORMAL_CAPACITY));
    public static final RegistryObject<Item> WAND_COMMON = ITEMS.register("wand_common",
            () -> new WandItem(new Item.Properties().durability(512), MagicType.MYSTERIOUS, WandItem.COMMON_CAPACITY));

    // ---- 法术 ----
    // 法术物品只声明基值，效果写在 cast() 里，投射物在 entities/magic/ 下。
    // 放进魔法槽（SpellInventory，按 M 打开魔法星图装配）里、拿法杖右键才会释放
    // —— 直接拿在手上右键是没反应的。
    public static final RegistryObject<Item> FIRE_BALL =
            ITEMS.register("fire_ball", FireBall::new);

    public static final RegistryObject<Item> SPEAR_OF_JUDGMENT =
            ITEMS.register("spear_of_judgment", SpearOfJudgment::new);

    public static final RegistryObject<Item> SUPPRESSION_FIELD =
            ITEMS.register("suppression_field", SuppressionField::new);

    public static final RegistryObject<Item> SOUL_DRINK =
            ITEMS.register("soul_drink", org.bytechen.rottenruins.content.magic.spell.SoulDrink::new);

    public static final RegistryObject<Item> TIDAL_PULSE =
            ITEMS.register("tidal_pulse", TidalPulse::new);

    public static final RegistryObject<Item> BRIAR_SNARE =
            ITEMS.register("briar_snare", BriarSnare::new);

    public static final RegistryObject<Item> PURIFYING_LIGHT =
            ITEMS.register("purifying_light", PurifyingLight::new);

    public static final RegistryObject<Item> ARCANE_STEP =
            ITEMS.register("arcane_step", ArcaneStep::new);

    public static final RegistryObject<Item> SPRINT =
            ITEMS.register("sprint", Sprint::new);

    /** 奥数立方：三形态追踪立方体。 */
    public static final RegistryObject<Item> OLYMPIAD_CUBE =
            ITEMS.register("olympiad_cube", org.bytechen.rottenruins.content.magic.spell.OlympiadCube::new);

    public static final RegistryObject<Item> SHIELD_WARD =
            ITEMS.register("shield_ward", ShieldWard::new);

    public static final RegistryObject<Item> BARK_ARMOR =
            ITEMS.register("bark_armor", BarkArmor::new);

    public static final RegistryObject<Item> FREEZING_RAIN =
            ITEMS.register("freezing_rain", FreezingRain::new);

    public static final RegistryObject<Item> FLAME_SLASH =
            ITEMS.register("flame_slash", FlameSlash::new);

    public static final RegistryObject<Item> HOLY_WINGS =
            ITEMS.register("holy_wings", HolyWings::new);

    public static final RegistryObject<Item> BLACK_HOLE =
            ITEMS.register("black_hole", BlackHoleSpell::new);

    /** 风暴潮：扔出一只魔鬼鱼，飞 10 格后炸成 3×3 的水漩涡。 */
    public static final RegistryObject<Item> STORM_SURGE =
            ITEMS.register("storm_surge", org.bytechen.rottenruins.content.magic.spell.StormSurgeSpell::new);

    /** 虚空精粹：末地 y&lt;0 用玻璃瓶采集，可食用。 */
    public static final RegistryObject<Item> VOID_ESSENCE =
            ITEMS.register("void_essence", org.bytechen.rottenruins.content.magic.item.VoidEssence::new);

    // ---- 学识 / 城墙碎盾 / 套装 / 饰品 ----
    /** 城墙碎盾：城墙掉落的合成材料。 */
    public static final RegistryObject<Item> RAMPART_SHIELD_SHARD = registerSimpleItem("rampart_shield_shard");

    /** 铭刻之钟：饰品，戴着给 10 点冷却缩减。 */
    public static final RegistryObject<Item> INSCRIBED_BELL =
            ITEMS.register("inscribed_bell", org.bytechen.rottenruins.content.item.InscribedBell::new);

    /** 集荷项链：饰品（项链槽），戴着让法力恢复速度 +10%，不改变玩家外观。 */
    public static final RegistryObject<Item> CHARGE_GATHERING_NECKLACE =
            ITEMS.register("charge_gathering_necklace",
                    org.bytechen.rottenruins.content.item.ChargeGatheringNecklace::new);

    public static final RegistryObject<Item> COLLAPSAR_BADGE =
            ITEMS.register("collapsar_badge", org.bytechen.rottenruins.content.item.CollapsarBadgeItem::new);

    public static final RegistryObject<Item> KNOWLEDGE_MORTAL = knowledge("knowledge_mortal",
            org.bytechen.rottenruins.content.item.KnowledgeTome.Branch.MORTAL);
    public static final RegistryObject<Item> KNOWLEDGE_INFERNAL = knowledge("knowledge_infernal",
            org.bytechen.rottenruins.content.item.KnowledgeTome.Branch.INFERNAL);
    public static final RegistryObject<Item> KNOWLEDGE_END = knowledge("knowledge_end",
            org.bytechen.rottenruins.content.item.KnowledgeTome.Branch.END);

    public static final RegistryObject<Item> COURT_CRYSTAL_RING =
            ITEMS.register("court_crystal_ring", org.bytechen.rottenruins.content.armor.CourtCrystalRingItem::new);

    public static final RegistryObject<Item> CRUDE_LIVING_HELMET =
            crudeLiving(net.minecraft.world.item.ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> CRUDE_LIVING_CHESTPLATE =
            crudeLiving(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> CRUDE_LIVING_LEGGINGS =
            crudeLiving(net.minecraft.world.item.ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> CRUDE_LIVING_BOOTS =
            crudeLiving(net.minecraft.world.item.ArmorItem.Type.BOOTS);

    public static final RegistryObject<Item> DREAMLIKE_HELMET =
            dreamlike(net.minecraft.world.item.ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> DREAMLIKE_CHESTPLATE =
            dreamlike(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> DREAMLIKE_LEGGINGS =
            dreamlike(net.minecraft.world.item.ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> DREAMLIKE_BOOTS =
            dreamlike(net.minecraft.world.item.ArmorItem.Type.BOOTS);

    private static RegistryObject<Item> knowledge(String name,
                                                  org.bytechen.rottenruins.content.item.KnowledgeTome.Branch branch) {
        return ITEMS.register(name, () -> new org.bytechen.rottenruins.content.item.KnowledgeTome(branch));
    }

    /** 粗制活体：下界合金护甲值，每件 +5% 移速 / +0.5 攻击 / +0.1 击退抗性。 */
    private static RegistryObject<Item> crudeLiving(net.minecraft.world.item.ArmorItem.Type type) {
        return ITEMS.register("crude_living_" + type.getName(), () ->
                new org.bytechen.rottenruins.content.armor.ModArmorItem(
                        org.bytechen.rottenruins.content.armor.ModArmorMaterial.CRUDE_LIVING, type,
                        new Item.Properties(),
                        new org.bytechen.rottenruins.content.armor.ModArmorItem.Extra(
                                net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.05D,
                                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL),
                        new org.bytechen.rottenruins.content.armor.ModArmorItem.Extra(
                                net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, 0.5D,
                                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION),
                        new org.bytechen.rottenruins.content.armor.ModArmorItem.Extra(
                                net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE, 0.1D,
                                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION)));
    }

    /** 如梦：钻石护甲值，每件 +1 法强 / +5% 移速 / +5 冷缩 / +100 最大法力。 */
    private static RegistryObject<Item> dreamlike(net.minecraft.world.item.ArmorItem.Type type) {
        return ITEMS.register("dreamlike_" + type.getName(), () ->
                new org.bytechen.rottenruins.content.armor.ModArmorItem(
                        org.bytechen.rottenruins.content.armor.ModArmorMaterial.DREAMLIKE, type,
                        new Item.Properties(),
                        new org.bytechen.rottenruins.content.armor.ModArmorItem.Extra(
                                RegisterAttributes.SPELL_POWER.get(), 1.0D,
                                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION),
                        new org.bytechen.rottenruins.content.armor.ModArmorItem.Extra(
                                net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.05D,
                                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL),
                        new org.bytechen.rottenruins.content.armor.ModArmorItem.Extra(
                                RegisterAttributes.COOLDOWN_REDUCTION.get(), 5.0D,
                                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION),
                        new org.bytechen.rottenruins.content.armor.ModArmorItem.Extra(
                                RegisterAttributes.MAX_MANA.get(), 100.0D,
                                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION)));
    }


    public static final RegistryObject<Item> INF_PLAYER_SPAWN_EGG = registerSpawnEgg("hall_player",EntityTypeRegistry.INF_PLAYER);
    public static final RegistryObject<Item> INF_ENDERMAN_SPAWN_EGG = registerSpawnEgg("hall_enderman",EntityTypeRegistry.INF_ENDERMAN);
    public static final RegistryObject<Item> INF_SKELETON_SPAWN_EGG = registerSpawnEgg("hall_skeleton",EntityTypeRegistry.INF_SKELETON);
    public static final RegistryObject<Item> ABNORMAL_SQUID_SPAWN_EGG = registerSpawnEgg("abnormal_squid", EntityTypeRegistry.ABNORMAL_SQUID);
    public static final RegistryObject<Item> SCOUT_SPAWN_EGG = registerSpawnEgg("scout",EntityTypeRegistry.SCOUT);
    public static final RegistryObject<Item> PURSUER_SPAWN_EGG = registerSpawnEgg("pursuer",EntityTypeRegistry.PURSUER);
    public static final RegistryObject<Item> MONOLITH_SPAWN_EGG = registerSpawnEgg("monolith",EntityTypeRegistry.MONOLITH);
    public static final RegistryObject<Item> BONECRUSHER_SPAWN_EGG = registerSpawnEgg("bonecrusher",EntityTypeRegistry.BONECRUSHER);
    public static final RegistryObject<Item> HEAVY_BOMB_SPAWN_EGG = registerSpawnEgg("heavy_bomb",EntityTypeRegistry.HEAVY_BOMB);
    public static final RegistryObject<Item> GRAVE_WARBLER_SPAWN_EGG = registerSpawnEgg("grave_warbler",EntityTypeRegistry.GRAVE_WARBLER);
    /** 炉石的刷怪蛋：不额外做贴图，直接用原版蛋形 + 两色染色。 */
    public static final RegistryObject<Item> HEAVY_CRYSTAL_GUARDIAN_SPAWN_EGG =
            registerSpawnEgg("heavy_crystal_guardian", EntityTypeRegistry.HEAVY_CRYSTAL_GUARDIAN);

    public static final RegistryObject<Item> HEARTHSTONE_SPAWN_EGG = registerSpawnEgg("hearthstone", EntityTypeRegistry.HEARTHSTONE, 0x2A1B2E, 0x9A7BB0);
    public static final RegistryObject<Item> RAMPART_SPAWN_EGG = registerSpawnEgg("rampart",EntityTypeRegistry.RAMPART);
    public static final RegistryObject<Item> COLLAPSAR_SPAWN_EGG = registerSpawnEgg("collapsar",EntityTypeRegistry.COLLAPSAR);
    public static final RegistryObject<Item> WINDING_COLUMN_SPAWN_EGG = registerSpawnEgg("winding_column",EntityTypeRegistry.WINDING_COLUMN);

    /**
     * null 的刷怪蛋。
     *
     * <p>没有专属贴图，走原版蛋形模板（见 {@code ItemGenData.TEMPLATE_SPAWN_EGGS}），
     * 只用两色染色：近黑的蛋体 + 惨白的斑点。</p>
     */
    public static final RegistryObject<Item> NULL_SPAWN_EGG =
            registerSpawnEgg("null", EntityTypeRegistry.NULL, 0x050608, 0xD8E0E8);

    public static final RegistryObject<Item> HEAT_UNSTABLE_CRYSTAL = ITEMS.register("heat_unstable_crystal",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> ACID_UNSTABLE_CRYSTAL = ITEMS.register("acid_unstable_crystal",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> COLD_UNSTABLE_CRYSTAL = ITEMS.register("cold_unstable_crystal",
            () -> new Item(new Item.Properties()));


    // ---- 王庭腐质矿脉产物 ----
    public static final RegistryObject<Item> CORRUPTED_COAL = registerSimpleItem("corrupted_coal");
    public static final RegistryObject<Item> CORRUPTED_RAW_IRON = registerSimpleItem("corrupted_raw_iron");
    public static final RegistryObject<Item> CORRUPTED_RAW_COPPER = registerSimpleItem("corrupted_raw_copper");
    public static final RegistryObject<Item> CORRUPTED_RAW_GOLD = registerSimpleItem("corrupted_raw_gold");
    public static final RegistryObject<Item> CORRUPTED_EMERALD = registerSimpleItem("corrupted_emerald");
    public static final RegistryObject<Item> CORRUPTED_LAPIS = registerSimpleItem("corrupted_lapis");
    public static final RegistryObject<Item> COLLAPSE_DIAMOND = registerSimpleItem("collapse_diamond");

    /**
     * 编译赤粉尘 —— 腐质矿脉里唯一的「会发光」产物。
     *
     * <p>泛光走 {@link org.bytechen.rottenruins.api.mask.MaskLayerProvider}（物品自描述），
     * 层配置在 {@link CompiledRedstoneDustItem#GLOW}；遮罩是本体的那圈「编译纹」，
     * 所以模型保持现状不变，也不需要手写 mask loader。堆叠数与其它腐质产物一致
     * （{@code registerSimpleItem} 的 64）。</p>
     */
    public static final RegistryObject<Item> COMPILED_REDSTONE_DUST = ITEMS.register("compiled_redstone_dust",
            () -> new CompiledRedstoneDustItem(new Item.Properties().stacksTo(64)));
    public static final RegistryObject<Item> CORRUPTED_IRON_INGOT = registerSimpleItem("corrupted_iron_ingot");
    public static final RegistryObject<Item> CORRUPTED_COPPER_INGOT = registerSimpleItem("corrupted_copper_ingot");
    public static final RegistryObject<Item> CORRUPTED_GOLD_INGOT = registerSimpleItem("corrupted_gold_ingot");
}
