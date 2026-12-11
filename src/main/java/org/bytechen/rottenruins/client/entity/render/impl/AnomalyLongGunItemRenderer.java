package org.bytechen.rottenruins.client.entity.render.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.client.entity.model.GeoItemModel;
import org.bytechen.rottenruins.client.entity.render.GeoItemRenderer;
import org.bytechen.rottenruins.overworld.registry.items.AnomalyLongGunItem;
import org.bytechen.rottenruins.overworld.registry.items.ItemGlowLayer;
import org.bytechen.rottenruins.utils.ModUtils;
import software.bernie.geckolib.cache.object.BakedGeoModel;

/**
 * 异常长铳的 ISTER 渲染器。
 *
 * <h3>为什么需要专用渲染器</h3>
 * <p>枪的装填状态不是靠换模型/换贴图，而是靠<b>同一套骨骼里只显示一个</b>：
 * A 组 A2（空）/ A3（热）/ A4（酸）/ A5（冷），B 组 B2~B5 同序。
 * GeckoLib 的 {@code BakedGeoModel} 带 {@code setHidden}，所以在每次绘制前按
 * ItemStack 的 NBT 把用不到的骨骼隐藏掉即可 —— 模型缓存是这份物品独占的，
 * 不会影响其他物品。</p>
 *
 * <p>{@code preRender} 在模型绘制前调用，此时 {@link #getCurrentItemStack()} 已经是
 * 正在绘制的这一把枪；glow 层的 {@code reRender} 也会再调一次，重复设置是幂等的。</p>
 */
public final class AnomalyLongGunItemRenderer extends GeoItemRenderer<AnomalyLongGunItem> {

    /** 下标 = 骨骼组（0 = A，1 = B），值 = 该组四种状态对应的骨骼名。 */
    private static final String[][] CHAMBER_BONES = {
            {"A2", "A3", "A4", "A5"},
            {"B2", "B3", "B4", "B5"}
    };

    private static final ResourceLocation GLOW_TEXTURE =
            ModUtils.modLoc("textures/item/anomaly_long_gun_glow_layer.png");

    private static AnomalyLongGunItemRenderer instance;

    /** 延迟构造：构造期需要 {@code Minecraft.getInstance()}，只能在客户端首次取渲染器时创建。 */
    public static AnomalyLongGunItemRenderer get() {
        if (instance == null) instance = new AnomalyLongGunItemRenderer();
        return instance;
    }

    private AnomalyLongGunItemRenderer() {
        super(new GeoItemModel<AnomalyLongGunItem>());
        addRenderLayer(new ItemGlowLayer<>(this, GLOW_TEXTURE));
    }

    @Override
    public void preRender(PoseStack poseStack, AnomalyLongGunItem animatable, BakedGeoModel model,
                          MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                          float partialTick, int packedLight, int packedOverlay,
                          float red, float green, float blue, float alpha) {
        applyChambers(model, getCurrentItemStack());
        super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay, red, green, blue, alpha);
    }

    /** 每组骨骼只留一个可见：空槽 / 热 / 酸 / 冷。 */
    private static void applyChambers(BakedGeoModel model, ItemStack stack) {
        for (int chamber = 0; chamber < CHAMBER_BONES.length; chamber++) {
            int visible = boneIndex(stack == null ? null : AnomalyLongGunItem.chamberAmmo(stack, chamber));
            String[] bones = CHAMBER_BONES[chamber];
            for (int index = 0; index < bones.length; index++) {
                boolean hidden = index != visible;
                model.getBone(bones[index]).ifPresent(bone -> bone.setHidden(hidden));
            }
        }
    }

    /**
     * 空槽 → 0（x2）；热 → 1（x3）；酸 → 2（x4）；冷 → 3（x5）。
     *
     * <p>上游新增的 {@link AnomalyType#COLLAPSE} 目前没有对应骨骼（也没有可获得的坍缩弹），
     * 回落空槽骨态，与 {@code AnomalyCommand} 里 {@code "????"} 的占位一致。</p>
     */
    private static int boneIndex(AnomalyType type) {
        if (type == null) return 0;
        return switch (type) {
            case HEAT -> 1;
            case ACID -> 2;
            case COLD -> 3;
            case COLLAPSE -> 0;
        };
    }
}
