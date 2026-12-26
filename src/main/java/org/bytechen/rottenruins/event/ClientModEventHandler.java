package org.bytechen.rottenruins.event;

import org.bytechen.rottenruins.client.entity.render.impl.CollapsarBadgeRenderer;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.client.ClientPacketHandlers;
import org.bytechen.rottenruins.client.MagicClientHandler;
import org.bytechen.rottenruins.client.entity.render.impl.BlackHoleRenderer;
import org.bytechen.rottenruins.client.entity.render.impl.CollapseRenderer;
import org.bytechen.rottenruins.client.entity.render.impl.CrimsonVowChargeRenderer;
import org.bytechen.rottenruins.client.entity.render.impl.CrimsonVowFieldRenderer;
import org.bytechen.rottenruins.client.entity.render.impl.MeteorEventRenderer;
import org.bytechen.rottenruins.client.entity.render.GeoBaseRender;
import org.bytechen.rottenruins.client.entity.render.CorruptionPlayerRenderer;
import org.bytechen.rottenruins.client.entity.render.GeoEntityRender;
import org.bytechen.rottenruins.client.entity.render.GeoProjectileRenderer;
import org.bytechen.rottenruins.client.entity.render.impl.MeteoriteRenderer;
import org.bytechen.rottenruins.client.entity.render.impl.ShockwaveRenderer;
import org.bytechen.rottenruins.client.entity.render.impl.SpearOfJudgmentRenderer;
import org.bytechen.rottenruins.client.entity.render.impl.SwordAuraRenderer;
import org.bytechen.rottenruins.client.entity.render.impl.VerdictBeamRenderer;
import org.bytechen.rottenruins.client.entity.render.impl.VerdictFieldRenderer;
import org.bytechen.rottenruins.client.entity.render.impl.VerdictSwordDropRenderer;
import org.bytechen.rottenruins.client.mask.block.DeathCoreRenderer;
import org.bytechen.rottenruins.client.particle.BloodParticle;
import org.bytechen.rottenruins.client.particle.ExplosionBloodyParticle;
import org.bytechen.rottenruins.client.particle.HeartLoseParticle;
import org.bytechen.rottenruins.client.particle.MeatParticle;
import org.bytechen.rottenruins.client.particle.UlceratedMeatParticle;
import org.bytechen.rottenruins.client.rend.backplate.CrimsonVowBackplateLayer;
import org.bytechen.rottenruins.client.tooltip.ClientBlockBarTooltip;
import org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry;
import org.bytechen.rottenruins.client.rend.glint.GlintEffectProfile;
import org.bytechen.rottenruins.client.rend.glint.GlintRenderManager;
import org.bytechen.rottenruins.client.rend.glint.HeldItemGlintHelper;
import org.bytechen.rottenruins.client.rend.glint.HeldItemOutlineSettings;
import org.bytechen.rottenruins.overworld.registry.RegisterItem;
import org.bytechen.rottenruins.overworld.registry.RegisterBlockEntities;
import org.bytechen.rottenruins.overworld.registry.RegisterParticles;
import org.bytechen.rottenruins.client.particle.ManicDiscomfortParticle;
import org.bytechen.rottenruins.overworld.registry.entities.base.EntityManager;
import org.bytechen.rottenruins.overworld.registry.entities.base.HallEntityManager;
import org.bytechen.rottenruins.overworld.registry.entities.base.HallProjectileManager;
import net.minecraft.world.entity.Entity;
import org.bytechen.rottenruins.client.entity.render.SkillProjectileRenderer;
import org.bytechen.rottenruins.client.entity.render.impl.CuboidRenderer;
import org.bytechen.rottenruins.client.entity.render.impl.ShieldRenderer;
import org.bytechen.rottenruins.overworld.registry.corruption.CorruptionEntityTypes;
import org.bytechen.rottenruins.overworld.registry.items.BlockBarTooltip;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import org.bytechen.rottenruins.overworld.registry.RegisterBlock;
import org.bytechen.rottenruins.overworld.registry.items.SimpleFieldMeterItem;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = HallMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientModEventHandler {

    private static final ResourceLocation DUMMY_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    @SubscribeEvent
    public static void onEntityRenderersRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        for (EntityType<?> type : HallEntityManager.consumeRenderTypes())
            registerGeoBaseRenderer(event, type);
        event.registerEntityRenderer(CorruptionEntityTypes.CORRUPTION_PLAYER.get(),
                CorruptionPlayerRenderer::new);
        for (EntityType<?> type : HallProjectileManager.consumeProjectileTypes())
            registerGeoProjectileRenderer(event, type);

        // ---- 腐化技能实体渲染（简单粒子弹体 / 自绘立方体 / 自绘护盾） ----
        event.registerEntityRenderer(CorruptionEntityTypes.CORRUPTION_DART.get(), SkillProjectileRenderer::new);
        event.registerEntityRenderer(CorruptionEntityTypes.CORRUPTION_POOL.get(), SkillProjectileRenderer::new);
        event.registerEntityRenderer(CorruptionEntityTypes.CUBOID.get(), CuboidRenderer::new);
        event.registerEntityRenderer(CorruptionEntityTypes.SHIELD.get(), ShieldRenderer::new);
        for (EntityType<?> type : EntityManager.consumeSkillEntityTypes())
            registerGeoEntityRenderer(event, type);

        // 自定义渲染器 —— 陨石（无 GeckoLib 模型，程序化水滴网格）
        event.registerEntityRenderer(EntityTypeRegistry.METEORITE.get(), MeteoriteRenderer::new);

        // 自定义渲染器 —— 冲击波（warp 着色器，Möbius 条带 + 屏幕空间光线追踪）
        event.registerEntityRenderer(EntityTypeRegistry.SHOCKWAVE.get(), ShockwaveRenderer::new);

        // 自定义渲染器 —— 剑气（双锥体白色发光，逐渐缩小淡出）
        event.registerEntityRenderer(EntityTypeRegistry.SWORD_AURA.get(), SwordAuraRenderer::new);

        // 自定义渲染器 —— 坍缩（多类型坍缩渲染：末影龙式/超立方体/二十面体/变换多棱柱）
        event.registerEntityRenderer(EntityTypeRegistry.COLLAPSE.get(), CollapseRenderer::new);

        // 自定义渲染器 —— 黑洞（光线追踪引力透镜，视空间 billboard，光影兼容）
        event.registerEntityRenderer(EntityTypeRegistry.BLACK_HOLE.get(), BlackHoleRenderer::new);

        // 自定义渲染器 —— 天穹裁决的光柱（自主发光体积光束，加法混合）
        event.registerEntityRenderer(EntityTypeRegistry.VERDICT_BEAM.get(), VerdictBeamRenderer::new);

        // 自定义渲染器 —— 裁决领域（地面光纹圆盘 + 悬浮二十面体棱片）
        event.registerEntityRenderer(EntityTypeRegistry.VERDICT_FIELD.get(), VerdictFieldRenderer::new);

        // 自定义渲染器 —— 裁决落剑（从天而降、落地插入地面的剑气）
        event.registerEntityRenderer(EntityTypeRegistry.VERDICT_SWORD_DROP.get(),
                VerdictSwordDropRenderer::new);

        // 自定义渲染器 —— 绯红誓约的蓄力法阵（贴地圆盘 + 上升的立柱）
        event.registerEntityRenderer(EntityTypeRegistry.CRIMSON_VOW_CHARGE.get(),
                CrimsonVowChargeRenderer::new);

        // 自定义渲染器 —— 绯红誓约的巨型法阵（地面图案 + 立方体核心 + 上方扭曲 + 终末光柱）
        event.registerEntityRenderer(EntityTypeRegistry.CRIMSON_VOW_FIELD.get(),
                CrimsonVowFieldRenderer::new);
        event.registerEntityRenderer(EntityTypeRegistry.METEOR_EVENT.get(),
                MeteorEventRenderer::new);

        // 方块实体渲染器 —— 方块版 mask 效果层的唯一接入点。
        // 想给新方块挂层：加一个 BlockEntity（实现 BlockMaskLayerProvider）+ 一个
        // 同样三行的 BER，然后在这里注册即可，不需要新增 mixin。
        event.registerBlockEntityRenderer(RegisterBlockEntities.DEATH_CORE.get(),
                DeathCoreRenderer::new);
        // 奥秘仪台：同一个 BER 同时画 GeckoLib 主体与环绕物品（注册两次只会留下最后一个）。
        event.registerBlockEntityRenderer(RegisterBlockEntities.POTENTIAL_CRAFTING_TABLE.get(),
                context -> new org.bytechen.rottenruins.client.entity.render.impl.PotentialCraftingTableRenderer());
        // 法术投射物 —— 火球。
        // 用原版 ThrownItemRenderer：它把 Fireball#getItem() 的那张贴图billboard 出来，
        // 也就是"火球的贴图 = 火球法术物品的贴图"（见 FireBallEntity#spawn 里的 setItem）。
        // 参数依次是 context / 缩放 2.0（原版恶魂火球是 3.0）/ 全亮（火球自带发光感）。
        event.registerEntityRenderer(EntityTypeRegistry.BOOMERANG.get(),
                org.bytechen.rottenruins.client.entity.render.BoomerangRenderer::new);
        event.registerEntityRenderer(EntityTypeRegistry.FIRE_BALL.get(),
                ctx -> new ThrownItemRenderer<>(ctx, 2.0F, true));

        // 审判之矛使用沿飞行方向的立体光矛，不复用物品图标。
        event.registerEntityRenderer(EntityTypeRegistry.SPEAR_OF_JUDGMENT.get(),
                SpearOfJudgmentRenderer::new);

        // 奥数立方：三形态（三棱锥 / 立方体 / 八角双锥），只画棱、辉光 + 芯两层
        event.registerEntityRenderer(EntityTypeRegistry.OLYMPIAD_CUBE.get(),
                org.bytechen.rottenruins.client.entity.render.impl.OlympiadCubeRenderer::new);

        // 放逐舱：模型朝 -Z 要翻 180°、整体缩到 0.62，并叠一层青色描边（见 StormMantaRenderer）
        event.registerEntityRenderer(EntityTypeRegistry.STORM_MANTA.get(),
                org.bytechen.rottenruins.client.entity.render.impl.StormMantaRenderer::new);
        registerGeoEntityRenderer(event, EntityTypeRegistry.COLLAPSAR_ANCHOR.get());
        // 风暴潮的水漩涡：模型自身不转，由渲染器整体绕 Y 轴自转（见 StormWhirlpoolRenderer）
        event.registerEntityRenderer(EntityTypeRegistry.STORM_WHIRLPOOL.get(),
                org.bytechen.rottenruins.client.entity.render.impl.StormWhirlpoolRenderer::new);
        // 骸莺的酸弹：GeckoLib 投射物渲染（billboard，始终面向相机）
        registerGeoProjectileRenderer(event, EntityTypeRegistry.ACID_BOLT.get());
        // 异常长铳的弹丸：按同步的发射方向对齐模型，而不是直接吃实体 yaw（见渲染器注释）
        event.registerEntityRenderer(EntityTypeRegistry.ANOMALY_LONG_GUN_PROJECTILE.get(),
                org.bytechen.rottenruins.client.entity.render.impl.AnomalyLongGunProjectileRenderer::new);
        // 骸莺本体：渲染器负责"空中翻滚"的整体旋转（模型只有 idle 动画）
        event.registerEntityRenderer(EntityTypeRegistry.CRYSTAL_DOME.get(),
                org.bytechen.rottenruins.client.entity.render.impl.CrystalDomeRenderer::new);
        event.registerEntityRenderer(EntityTypeRegistry.GRAVE_WARBLER.get(),
                org.bytechen.rottenruins.client.entity.render.impl.GraveWarblerRenderer::new);

        // null：渲染器画完模型后会通知 NullScreenCover 登记屏幕矩形，
        // 由 AFTER_LEVEL 的 rendertype_null_cover 把它盖成一块黑块。
        event.registerEntityRenderer(EntityTypeRegistry.NULL.get(),
                org.bytechen.rottenruins.client.entity.render.impl.NullEntityRenderer::new);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerGeoBaseRenderer(EntityRenderersEvent.RegisterRenderers event, EntityType<?> type) {
        event.registerEntityRenderer((EntityType) type, GeoBaseRender::new);
    }

    /**
     * 玩家渲染层：绯红誓约的背板。
     *
     * <h3>为什么是 {@code AddLayers} 而不是 {@code RegisterRenderers}</h3>
     * <p>玩家的渲染器不是我们注册的（原版自己注册），能插手的只有"往里加一层" ——
     * 这正是 {@code AddLayers} 的用途。它同时给了皮肤表，而玩家渲染器在
     * {@code "default"}（粗手臂）与 {@code "slim"}（细手臂）两个皮肤下是
     * <b>两个不同的实例</b>，所以两个都得挂 —— 只挂 default 的症状是
     * "细手臂皮肤背板不显示"，很容易被当成"没生效"。</p>
     *
     * <p>用 {@code getSkin} 而不是 {@code getPlayerSkin}：后者返回的是
     * 泛化的 {@code EntityRenderer}，加层需要 {@code LivingEntityRenderer}。</p>
     */
    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : new String[]{"default", "slim"}) {
            PlayerRenderer renderer = event.getSkin(skin);
            if (renderer == null) continue;
            CrimsonVowBackplateLayer.attachTo(renderer);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerGeoProjectileRenderer(EntityRenderersEvent.RegisterRenderers event, EntityType<?> type) {
        event.registerEntityRenderer((EntityType) type, GeoProjectileRenderer::new);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerGeoEntityRenderer(EntityRenderersEvent.RegisterRenderers event, EntityType<?> type) {
        event.registerEntityRenderer((EntityType) type, GeoEntityRender::new);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T extends Entity> void registerNoopRenderer(EntityRenderersEvent.RegisterRenderers event, EntityType<T> type) {
        event.registerEntityRenderer(type, ctx -> new EntityRenderer<T>(ctx) {
            @Override public ResourceLocation getTextureLocation(T entity) { return DUMMY_TEXTURE; }
        });
    }

    @SubscribeEvent
    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(RegisterParticles.HALL_DUST.get(), org.bytechen.rottenruins.client.particle.HallDustParticle.Provider::new);
        event.registerSpriteSet(RegisterParticles.MANIC_DISCOMFORT.get(), ManicDiscomfortParticle.Provider::new);
        // 溃烂肉屑
        event.registerSpriteSet(RegisterParticles.ULCERATED_MEAT.get(), UlceratedMeatParticle.Provider::new);
        // 失心粒子 —— 序列帧，5 张（heart_lose0..4），按顺序播放
        event.registerSpriteSet(RegisterParticles.HEART_LOSE.get(), HeartLoseParticle.Provider::new);
        // 血滴 —— 单张贴图（blood.png），有方块碰撞、会弹跳，存活约 6 秒
        event.registerSpriteSet(RegisterParticles.BLOOD.get(), BloodParticle.Provider::new);
        // 肉块 —— 单张贴图（meat.png），会弹跳、随寿命缩小
        event.registerSpriteSet(RegisterParticles.MEAT.get(), MeatParticle.Provider::new);
        // 血腥爆炸 —— 序列帧，16 张（explosion_bloody0..15），按顺序播放
        event.registerSpriteSet(RegisterParticles.EXPLOSION_BLOODY.get(), ExplosionBloodyParticle.Provider::new);
    }

    /**
     * 格挡武器 tooltip 里的自绘减伤条（绯红誓约 / 寂寒白日共用）。
     *
     * <h3>为什么必须按类型注册，而不是让物品自己去画</h3>
     * <p>Forge 的工厂表是按 {@code TooltipComponent.getClass()} <b>精确匹配</b>的
     * （见 {@code ClientTooltipComponentManager}），而物品侧只能给出数据
     * （{@code Item#getTooltipImage} 是公共代码，不能碰 {@code ClientTooltipComponent}）。
     * 两边的对接点就是这里：数据类 {@link BlockBarTooltip}
     * → 绘制类 {@link ClientBlockBarTooltip}。</p>
     *
     * <p>本事件挂在 <b>mod 总线</b>上（不是 Forge 总线），所以它和旁边的渲染器注册
     * 一样写在本类里；漏注册的症状是打开背包就崩，异常信息里那句
     * "Unknown TooltipComponent" 就是它。</p>
     */
    @SubscribeEvent
    public static void onRegisterClientTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(BlockBarTooltip.class, ClientBlockBarTooltip::new);
    }

    /**
     * 注册按键。必须挂在 <b>mod 总线</b>的 {@link RegisterKeyMappingsEvent} 上
     * （不是 Forge 总线的 {@code InputEvent}）—— 这是 1.20.1 唯一正确的时机，
     * 早了 {@code Options} 还没建好，晚了键位不会出现在「控制」里。
     */
    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(MagicClientHandler.OPEN_MAGIC);
        event.register(MagicClientHandler.OPEN_WHEEL);
        event.register(MagicClientHandler.OPEN_LOADOUT);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        CuriosRendererRegistry.register(RegisterItem.COLLAPSAR_BADGE.get(), CollapsarBadgeRenderer::new);
        event.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(
                org.bytechen.rottenruins.overworld.registry.SourceMenus.SOURCE_MACHINE.get(),
                org.bytechen.rottenruins.client.gui.SourceMachineScreen::new));
        // 势能合成台：16 格环形 + 圆心产物，界面无贴图（全几何绘制 + 旋转/向心动画）
        event.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(
                org.bytechen.rottenruins.overworld.registry.SourceMenus.POTENTIAL_CRAFTING.get(),
                org.bytechen.rottenruins.client.gui.PotentialCraftingScreen::new));
        // 索引查询阵列：开机校验动画 + 查询列表（无槽位，纯几何绘制）
        event.enqueueWork(()->net.minecraft.client.gui.screens.MenuScreens.register(
                org.bytechen.rottenruins.overworld.registry.SourceMenus.INDEX_QUERY.get(),
                org.bytechen.rottenruins.client.gui.IndexQueryScreen::new));
        event.enqueueWork(() -> ItemBlockRenderTypes.setRenderLayer(RegisterBlock.SOURCE_WIRE.get(), RenderType.cutout()));

        net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(
                org.bytechen.rottenruins.overworld.registry.RegisterBlock.COLD_ANOMALY_CRYSTAL.get(),
                net.minecraft.client.renderer.RenderType.cutout());
        net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(
                org.bytechen.rottenruins.overworld.registry.RegisterBlock.HEAT_ANOMALY_CRYSTAL.get(),
                net.minecraft.client.renderer.RenderType.cutout());
        net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(
                org.bytechen.rottenruins.overworld.registry.RegisterBlock.ACID_ANOMALY_CRYSTAL.get(),
                net.minecraft.client.renderer.RenderType.cutout());
        event.enqueueWork(() -> ItemProperties.register(RegisterItem.SIMPLE_FIELD_METER.get(),
                ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "field_potential"),
                (stack, level, entity, seed) -> SimpleFieldMeterItem.getReading(stack) / 2.0F));
        ClientEventHelpers.setupClientRenderLayers();
        ClientPacketHandlers.init();

        // Use VERTEX_SHADER outline for all contexts (first/third/ground)
        HeldItemOutlineSettings.setOutlineMode(HeldItemOutlineSettings.OutlineMode.VERTEX_SHADER);
        HeldItemOutlineSettings.setColorMode(HeldItemOutlineSettings.ColorMode.AUTO_SAMPLE_SCROLL);
        HeldItemOutlineSettings.setBloomEnabled(false);
        HeldItemGlintHelper.applyDefaultPreset();
        HeldItemGlintHelper.enableForItems(
                RegisterItem.EXAMPLE_ITEM.get());

        registerGlintProfiles();

        HallMod.LOGGER.info("Splendiding item shader system initialized");
    }

    private static void registerGlintProfiles() {
        // example_item — glint + tinted warp_fbm outline
        GlintRenderManager.registerForItem(RegisterItem.EXAMPLE_ITEM.get(),
                GlintEffectProfile.builder()
                        .colorMode(GlintEffectProfile.ColorMode.AUTO_SAMPLE_SCROLL)
                        .bloomStrength(0.6f).bloomRadius(1.2f)
                        .speed(0.9f).intensity(0.85f)
                        .outlineShaderKey("warp_fbm")
                        .build());

        // void_sword 不在这里注册。它走 ICustomOutline 接口（见 VoidSword 类），
        // 因为 GlintEffectProfile 是"描边 + GUI 辉光"打包的 —— 注册一个 profile
        // 顺带会把辉光画到物品表面，把那层宇宙星空糊掉。
        // 接口路径下 glintSettings() 返回 null，就只描边、不动表面。
    }

}
