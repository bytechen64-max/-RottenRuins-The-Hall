package org.bytechen.rottenruins;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.ResourceLocation;
import org.bytechen.rottenruins.advancement.RotAdvancementTriggers;
import org.bytechen.rottenruins.config.ConfigHelper;
import org.bytechen.rottenruins.platform.forge.magic.MagicAttributeProvider;
import org.bytechen.rottenruins.api.magic.MagicStatRegistry;
import org.bytechen.rottenruins.overworld.difficulty.HallDifficulty;
import org.bytechen.rottenruins.network.NetworkHelper;
import org.bytechen.rottenruins.overworld.registry.*;
import org.bytechen.rottenruins.overworld.registry.corruption.CorruptionContent;
import org.bytechen.rottenruins.overworld.registry.entities.population.hall.ulcerated.UlceratedConversionRules;
import org.bytechen.rottenruins.overworld.registry.spawning.SplendidingSpawnPlacements;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

@Mod(HallMod.MODID)
public class HallMod {

    public static final String MODID = "rotten_ruins";
    public static final Logger LOGGER = LogUtils.getLogger();

    /** 群系修改器序列化器注册（数据包级别群系修改） */
    private static final DeferredRegister<MapCodec<? extends BiomeModifier>> BIOME_MODIFIER_SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, HallMod.MODID);

    /**
     * NeoForge 1.21.1 规范写法：IEventBus / ModContainer 由 FML 构造器注入，
     * 旧的 FMLJavaModLoadingContext 静态取总线方式在 1.21.1 已移除。
     */
    public HallMod(IEventBus modEventBus, ModContainer modContainer) {

        org.bytechen.rottenruins.gameplay.combat.slash.SlashRuntime.install(
                new org.bytechen.rottenruins.platform.forge.combat.slash.ForgeSlashServices());
        org.bytechen.rottenruins.gameplay.magic.MagicRuntime.install(
                new org.bytechen.rottenruins.platform.forge.magic.ForgeMagicServices());
        org.bytechen.rottenruins.gameplay.anomaly.AnomalyRuntime.install(
                new org.bytechen.rottenruins.platform.forge.anomaly.ForgeAnomalyServices());
        org.bytechen.rottenruins.platform.forge.infection.InfectionBootstrap.init(modEventBus);

        // 确保 BlockSetType / WoodType 在方块注册前初始化
        HallBlockSetTypes.init();

        // 方块 / 物品 / 效果 / 音效 / 实体 / 粒子 / 方块实体 注册
        RegisterTab.CREATIVE_MODE_TABS.register(modEventBus);
        RegisterBlock.BLOCKS.register(modEventBus);
        // 盔甲材质：普通内置注册表（BuiltInRegistries.ARMOR_MATERIAL，不在 WORLDGEN_REGISTRIES 里，
        // 与附魔相反 → 代码注册真实生效）。必须在物品注册前挂上，否则 DeferredHolder 永不绑定。
        org.bytechen.rottenruins.content.armor.ModArmorMaterial.ARMOR_MATERIALS.register(modEventBus);
        RegisterItem.ITEMS.register(modEventBus);
          // 附魔已数据驱动（1.21 data-pack registry），不再在此注册；见 WandEnchantments
        WandRecipes.SERIALIZERS.register(modEventBus);
        // 势能合成台：配方类型 + 配方序列化器
        PotentialCraftingRecipes.RECIPE_TYPES.register(modEventBus);
        PotentialCraftingRecipes.SERIALIZERS.register(modEventBus);
        RegisterEffect.EFFECTS.register(modEventBus);
        SoundEventRegistry.SOUND_EVENTS.register(modEventBus);
        EntityTypeRegistry.ENTITY_TYPES.register(modEventBus);
        RegisterParticles.PARTICLE_TYPES.register(modEventBus);
        RegisterBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        SourceMenus.MENUS.register(modEventBus);
        RegisterFeature.FEATURES.register(modEventBus);
        org.bytechen.rottenruins.platform.forge.worldgen.SurrealWorldgen.register(modEventBus);
        RegisterLootModifiers.SERIALIZERS.register(modEventBus);
        RotAdvancementTriggers.TRIGGERS.register(modEventBus);

        // 腐化系内容（原 corruption 工程，简化移植）：方块 / 物品 / 生物 / 效果
        CorruptionContent.register(modEventBus);

        // 魔法属性（法力上限 / 回速 / 回复倍率 / 法术强度 / 槽位数）。
        // 注册后由 RegisterAttributes 里的 EntityAttributeModificationEvent 处理器
        // 把这些属性挂到玩家身上 —— 少了那一步 player.getAttribute(...) 会一直是 null。
        RegisterAttributes.ATTRIBUTES.register(modEventBus);

        // 群系修改器序列化器
        BIOME_MODIFIER_SERIALIZERS.register(modEventBus);

        // 数据附件（Data Attachment）：1.21.1 取代 1.20.1 Forge Capability 的机制。
        // 必须在这里注册 —— 少了这一行，所有 AttachmentType 都是「定义了但没注册」，
        // 能编译通过，但运行期第一次 entity.getData(TYPE) 就 NPE。
        // 注意：此时不能读 .get()（DeferredHolder 尚未 bound），id↔type 映射放到
        // commonSetup（主线程串行）里做（见下方 AttachmentHelper.Ids.bindAll）。
        org.bytechen.rottenruins.platform.forge.infection.attachment.Attachments.ATTACHMENT_TYPES
                .register(modEventBus);

        // 自定义效果（本模组自己的 effect 系统，独立于原版 MobEffect）。
        // 这里触发类加载完成注册并冻结注册表；效果数据挂在附件上，
        // 由 Attachments.CUSTOM_EFFECT（静态注册，无需挂载事件）提供，见 docs/port/01-attachments.md。
        org.bytechen.rottenruins.overworld.registry.effect.customEffect.RegisterCustomEffect.init();

        // Cosmic starfield rendering（参考 Live 模组）
        if (FMLEnvironment.dist == Dist.CLIENT) {
            org.bytechen.rottenruins.client.cosmic.CosmicClient.init(modEventBus);
            // mask 效果层系统（可与星空层叠加：泛光、以及以后新增的其他效果）
            org.bytechen.rottenruins.client.mask.MaskLayerClient.init(modEventBus);
        }

        modEventBus.addListener(SplendidingSpawnPlacements::register);
        modEventBus.addListener(this::commonSetup);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        // 附件 id↔type 的 wire 映射：顺序红线不变 —— 构造器里的 ATTACHMENT_TYPES.register(modEventBus)
        // 先跑（见本方法上方的注册块），这里在 commonSetup 主线程串行阶段再 bindAll；
        // 两者顺序颠倒会让 DeferredHolder#get() 抛 NPE。
        org.bytechen.rottenruins.platform.forge.infection.attachment.AttachmentHelper.Ids.bindAll();

        NetworkHelper.register();
        // SlashNetwork 的 Request/Visual 两个 payload 已由 platform 的 PlatformPayloads registrar 注册，
        // 1.21.1 没有「频道对象」，因此这里不再需要（也不应再有）单独的 register() 调用。
        org.bytechen.rottenruins.gameplay.story.StoryRuntime.install(
                new org.bytechen.rottenruins.platform.forge.story.ForgeStoryServices());
        ConfigHelper.registry();

        // 注册 Hall 自定义难度
        HallDifficulty.registerAll();

        // 感染兜底转化规则（溃烂）：没有专属感染形态的生物按碰撞体积分档
        // 转化为斥候 / 巨碑（判断与转化在 infcore 的感染流程里执行）
        UlceratedConversionRules.register();

        // 魔法数值的属性来源：把 hall:max_mana / mana_regeneration / magic_slots
        // 接进 MagicStats 求值链。必须早于任何 MagicStats 求值 —— 放这里安全，
        // 因为玩家要等世界加载才存在。
        MagicStatRegistry.register(new MagicAttributeProvider());

        // 改血引擎（从 bccore 整体移植）：解析一次 SRG 映射、挂上服务端 tick 做粘性重写校验。
        // 放在最后，失败也只影响改血强度，不影响其它注册。
        org.bytechen.rottenruins.utils.health.HealthEngine.install();

        LOGGER.info("Hall common setup complete");
    }
}
