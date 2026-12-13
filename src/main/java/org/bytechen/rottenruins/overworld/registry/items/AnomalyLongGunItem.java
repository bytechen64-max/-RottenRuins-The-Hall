package org.bytechen.rottenruins.overworld.registry.items;

import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.api.IAutoRenderableItem;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.client.entity.render.impl.AnomalyLongGunItemRenderer;
import org.bytechen.rottenruins.content.anomaly.AnomalyLongGunProjectile;
import org.bytechen.rottenruins.core.anomaly.AnomalyMagazine;
import org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry;
import org.bytechen.rottenruins.utils.ModUtils;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.function.Consumer;

/**
 * 异常长铳。
 *
 * <h3>操作</h3>
 * <ul>
 *   <li><b>左键</b>：发射一发弹丸，消耗 A → B 顺序里的第一发弹药；
 *       客户端在 {@code InteractionKeyMappingTriggered} 里拦下近战并转成 C2S 发射请求。</li>
 *   <li><b>右键</b>（副手持异常提取物）：把该提取物装进第一个空弹槽，一次消耗 1 个。
 *       两槽可以装不同种类的异常（混装），A/B 骨骼分别显示各自的装填状态。</li>
 * </ul>
 *
 * <h3>状态放哪</h3>
 * <p>两个弹槽写在 ItemStack 的 NBT 上（{@code ChamberA} / {@code ChamberB}），
 * 物品单例不持有任何玩家或世界状态；装填/取弹的先后规则在
 * {@link AnomalyMagazine}（core）里，命中结算在 {@code AnomalyGunImpact}（gameplay）里。</p>
 *
 * <h3>模型状态</h3>
 * <p>模型里 A2/B2 是空槽、A3/B3 是热异常、A4/B4 是酸异常、A5/B5 是冷异常；
 * 每组同一时刻只显示一个，由 {@code AnomalyLongGunItemRenderer} 按 NBT 隐藏其余骨骼。</p>
 */
public class AnomalyLongGunItem extends Item implements IAutoRenderableItem {

    /** 与模型骨骼组数一致：A 组 + B 组。 */
    public static final int CHAMBERS = AnomalyMagazine.CHAMBERS;

    /** 两发之间的冷却（tick）。单发基础伤害由弹丸的 {@code DAMAGE} 持有，弹丸自己结算命中。 */
    public static final int FIRE_COOLDOWN_TICKS = 10;
    /** 装填后的冷却（tick），避免连点把两个槽瞬间灌满。 */
    public static final int RELOAD_COOLDOWN_TICKS = 8;

    public static final String ANIM_CONTROLLER = "gun_controller";
    public static final String ANIM_ATTACK = "attack";
    public static final String ANIM_RELOAD = "reload";

    /** 弹槽 NBT 键，下标即槽位（0 = A 组，1 = B 组）。 */
    private static final String[] CHAMBER_KEYS = {"ChamberA", "ChamberB"};

    private static final ResourceLocation MODEL = ModUtils.modLoc("geo/anomaly_long_gun.geo.json");
    private static final ResourceLocation TEXTURE = ModUtils.modLoc("textures/item/anomaly_long_gun.png");
    private static final ResourceLocation ANIMATION = ModUtils.modLoc("animations/anomaly_long_gun.animation.json");
    private static final ResourceLocation GLOW_TEXTURE = ModUtils.modLoc("textures/item/anomaly_long_gun_glow_layer.png");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public AnomalyLongGunItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
        // 弹丸与枪口特效要由服务端广播给周围玩家，先把这个物品注册成可同步动画的 animatable。
        GeoItem.registerSyncedAnimatable(this);
    }

    // ────────────────────────────── 弹槽读写 ──────────────────────────────

    /** 读取指定弹槽的异常类型；空槽返回 {@code null}。渲染器与 tooltip 共用。 */
    @Nullable
    public static AnomalyType chamberAmmo(ItemStack stack, int chamber) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!tag.contains(CHAMBER_KEYS[chamber])) return null;
        String id = tag.getString(CHAMBER_KEYS[chamber]);
        for (AnomalyType type : AnomalyType.values()) {
            if (type.getId().equals(id)) return type;
        }
        return null;
    }

    private static void setChamber(ItemStack stack, int chamber, @Nullable AnomalyType type) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (type == null) tag.remove(CHAMBER_KEYS[chamber]);
            else tag.putString(CHAMBER_KEYS[chamber], type.getId());
        });
    }

    private static AnomalyMagazine<AnomalyType> magazine(ItemStack stack) {
        return new AnomalyMagazine<>(chamberAmmo(stack, 0), chamberAmmo(stack, 1));
    }

    private static void writeMagazine(ItemStack stack, AnomalyMagazine<AnomalyType> magazine) {
        for (int chamber = 0; chamber < CHAMBERS; chamber++) {
            setChamber(stack, chamber, magazine.chamber(chamber));
        }
    }

    /** 副手物品 → 它能装的异常类型；不是异常提取物时返回 {@code null}。 */
    @Nullable
    private static AnomalyType ammoOf(ItemStack stack) {
        if (stack.isEmpty()) return null;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null || !HallMod.MODID.equals(id.getNamespace())) return null;
        return switch (id.getPath()) {
            case "heat_anomaly_extract" -> AnomalyType.HEAT;
            case "cold_anomaly_extract" -> AnomalyType.COLD;
            case "acid_anomaly_extract" -> AnomalyType.ACID;
            default -> null;
        };
    }

    // ────────────────────────────── 右键：装填 ──────────────────────────────

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack gun = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return InteractionResultHolder.pass(gun);
        }
        AnomalyType ammo = ammoOf(player.getOffhandItem());
        if (ammo == null) return InteractionResultHolder.pass(gun);

        int free = magazine(gun).firstFreeChamber();
        if (free < 0) {
            if (!level.isClientSide()) {
                player.displayClientMessage(
                        Component.translatable("message.rotten_ruins.anomaly_long_gun.full"), true);
            }
            return InteractionResultHolder.fail(gun);
        }
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(gun);
        // 客户端只走同一套"能不能装"的判断（动画/手摆），真正改状态在服务端。
        if (level.isClientSide()) return InteractionResultHolder.success(gun);

        setChamber(gun, free, ammo);
        player.getOffhandItem().shrink(1);
        player.getCooldowns().addCooldown(this, RELOAD_COOLDOWN_TICKS);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.8F, 1.4F);
        playAnimation(player, gun, ANIM_RELOAD);
        return InteractionResultHolder.success(gun);
    }

    // ────────────────────────────── 左键：发射 ──────────────────────────────

    /** 服务端处理一次发射请求（来自 {@code AnomalyLongGunFirePacket}）。 */
    public static void tryFire(ServerPlayer player) {
        ItemStack gun = player.getMainHandItem();
        if (!(gun.getItem() instanceof AnomalyLongGunItem item)) return;
        if (!player.isAlive() || player.isSpectator() || player.isUsingItem()
                || player.getCooldowns().isOnCooldown(item)) return;

        AnomalyMagazine<AnomalyType> magazine = magazine(gun);
        AnomalyMagazine.Shot<AnomalyType> shot = magazine.takeNext();
        if (shot == null) {
            player.displayClientMessage(
                    Component.translatable("message.rotten_ruins.anomaly_long_gun.empty"), true);
            player.getCooldowns().addCooldown(item, 4);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.5F, 0.6F);
            return;
        }

        writeMagazine(gun, shot.rest());
        player.getCooldowns().addCooldown(item, FIRE_COOLDOWN_TICKS);
        fire(player, shot.ammo());
        playAnimation(player, gun, ANIM_ATTACK);
    }

    private static void fire(ServerPlayer player, AnomalyType type) {
        Level level = player.level();
        AnomalyLongGunProjectile shot = new AnomalyLongGunProjectile(
                EntityTypeRegistry.ANOMALY_LONG_GUN_PROJECTILE.get(), level);
        shot.setAmmo(type);
        shot.setOwner(player);
        shot.setPos(player.getX(), player.getEyeY() - 0.1D, player.getZ());
        shot.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 2.6F, 0.0F);
        // 朝向交给同步字段，不再动实体自身的 yaw/pitch：渲染器会用这两个值把模型直接对准飞行方向，
        // 免得受"实体 yaw 是否同步到客户端"以及 yaw 正负约定影响。
        shot.setAim(player.getYRot(), player.getXRot());
        level.addFreshEntity(shot);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                fireSound(type), SoundSource.PLAYERS, 0.9F, firePitch(type));
    }

    private static SoundEvent fireSound(AnomalyType type) {
        return switch (type) {
            case HEAT -> SoundEvents.BLAZE_SHOOT;
            case COLD -> SoundEvents.GLASS_BREAK;
            case ACID -> SoundEvents.SLIME_ATTACK;
            // 坍缩弹暂无专属音效（也没有可获得的坍缩提物），借石破声占位
            case COLLAPSE -> SoundEvents.STONE_BREAK;
        };
    }

    private static float firePitch(AnomalyType type) {
        return switch (type) {
            case HEAT -> 1.1F;
            case COLD -> 1.8F;
            case ACID -> 0.7F;
            case COLLAPSE -> 0.5F;
        };
    }

    private static void playAnimation(Player player, ItemStack stack, String animation) {
        if (!(player.level() instanceof ServerLevel server)) return;
        long instanceId = GeoItem.getOrAssignId(stack, server);
        ((AnomalyLongGunItem) stack.getItem()).triggerAnim(player, instanceId, ANIM_CONTROLLER, animation);
    }

    // ────────────────────────────── 渲染资源 ──────────────────────────────

    /**
     * 物品模型 JSON 使用 {@code builtin/entity}，渲染走这里的 ISTER。
     * 这里给出的是本项目定制的 renderer：它按 NBT 隐藏 A2~A5 / B2~B5 里不用的骨骼。
     */
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return AnomalyLongGunItemRenderer.get();
            }

            /**
             * 双手端枪：主手返回原版的双手持械姿势（弩的持握姿态），
             * {@code twoHanded} 为真的姿势会由 {@code PlayerRenderer#setModelProperties}
             * 接管副手姿势，并让两条手臂一起抬到身前 —— 不需要 mixin 或自定义渲染层。
             */
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                return hand == InteractionHand.MAIN_HAND ? HumanoidModel.ArmPose.CROSSBOW_HOLD : null;
            }
        });
    }

    @Override
    public ResourceLocation model() {
        return MODEL;
    }

    @Override
    public ResourceLocation texture() {
        return TEXTURE;
    }

    @Override
    public ResourceLocation animation() {
        return ANIMATION;
    }

    @Override
    public ResourceLocation glowTexture() {
        return GLOW_TEXTURE;
    }

    @Override
    public boolean hasGlowLayer() {
        return true;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // 平时不播任何循环动画，只有 attack / reload 两段触发式动画。
        controllers.add(new AnimationController<>(this, ANIM_CONTROLLER, 0, state -> PlayState.STOP)
                .triggerableAnim(ANIM_ATTACK, RawAnimation.begin().thenPlay(ANIM_ATTACK))
                .triggerableAnim(ANIM_RELOAD, RawAnimation.begin().thenPlay(ANIM_RELOAD)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    // ────────────────────────────── Tooltip ──────────────────────────────

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.rotten_ruins.anomaly_long_gun.usage")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.rotten_ruins.anomaly_long_gun.fire")
                .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(chamberLine("A", chamberAmmo(stack, 0)));
        tooltip.add(chamberLine("B", chamberAmmo(stack, 1)));
    }

    private static Component chamberLine(String label, @Nullable AnomalyType type) {
        Component ammo = type == null
                ? Component.translatable("tooltip.rotten_ruins.anomaly_long_gun.ammo.empty")
                        .withStyle(ChatFormatting.DARK_GRAY)
                : Component.translatable("tooltip.rotten_ruins.anomaly_long_gun.ammo." + type.getId())
                        .withStyle(ammoColor(type));
        return Component.translatable("tooltip.rotten_ruins.anomaly_long_gun.chamber", label, ammo)
                .withStyle(ChatFormatting.GRAY);
    }

    private static ChatFormatting ammoColor(AnomalyType type) {
        return switch (type) {
            case HEAT -> ChatFormatting.GOLD;
            case COLD -> ChatFormatting.AQUA;
            case ACID -> ChatFormatting.GREEN;
            case COLLAPSE -> ChatFormatting.DARK_PURPLE;
        };
    }
}
