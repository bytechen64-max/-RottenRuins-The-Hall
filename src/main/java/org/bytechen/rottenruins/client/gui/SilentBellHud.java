package org.bytechen.rottenruins.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.gameplay.bell.SilentBellEntry;
import org.bytechen.rottenruins.utils.ModUtils;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * 缄默之钟的两个显示层：
 * <ul>
 *   <li><b>平时</b>：屏幕右侧一张 {@code hud/0.png~hud/8.png}，按已激活词条数量选图；</li>
 *   <li><b>抽取时</b>：屏幕中心一张方形转盘 —— 指针顺时针快转，符号圈顺时针转、底座等速逆时针转，
 *       符号只换位置不换朝向；指针最后停在哪一格，那一格就变成激活贴图。</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SilentBellHud {

    private static final ResourceLocation BASE = ModUtils.modLoc("textures/gui/silent_bell/base.png");
    private static final ResourceLocation DECORATION = ModUtils.modLoc("textures/gui/silent_bell/decoration.png");
    private static final ResourceLocation POINTER = ModUtils.modLoc("textures/gui/silent_bell/pointer.png");

    /** 平时 HUD 贴图的原始尺寸（用户素材是 18×9：左边盘面 + 右边数字）。 */
    private static final int HUD_WIDTH = 18;
    private static final int HUD_HEIGHT = 9;
    private static final int HUD_MARGIN = 6;

    /** 抽取盘素材的原始尺寸：底座画布 72×72（盘心在 31.5,31.5、插槽环 r=20）、符号 8×8、指针画布 64×64。 */
    private static final int BASE_PIXELS = 72;
    /** 底座画布里盘心的位置（素材左右/上下各有留白，盘心不在画布正中）。 */
    private static final float BASE_CENTER = 32.0F;
    /** 8 个插槽所在的环半径（以底座画布像素计）。 */
    private static final int RING_RADIUS_PIXELS = 20;
    private static final int SYMBOL_PIXELS = 9;
    /** ????????????????????????????? */
    private static final int SYMBOL_NUDGE = 0;
    /** 指针画布尺寸，以及画布里"尖端"到画布顶边的距离（尖端压在插槽上）。 */
    private static final int POINTER_PIXELS = 64;
    /** ???????????bbox 22,21-41,51 ? ?? 32,36????????????? */
    private static final float POINTER_CENTER_X = 32.0F;
    private static final float POINTER_CENTER_Y = 36.0F;
    /** ????????????? SPIN_TURNS ????????? */
    private static final int POINTER_TURNS = 9;
    /** ??????????????????? */
    private static final float POINTER_SCALE = 0.72F;
    /** ??????64?64???????? */
    private static final int DECORATION_PIXELS = 64;

    /** 抽取盘：底部离屏幕底边的距离（原版热键栏高度 22 + 留白 6）。 */
    private static final int DISK_BOTTOM_INSET = 28;
    /** 盘面最多放大到多少屏幕像素（再大就取整缩放）。 */
    private static final int DISK_MAX_SIDE = 288;
    /** 盘面边长占屏宽/屏高的上限比例。 */
    private static final float DISK_SIDE_RATIO = 0.62F;
    /** 抽取时总共转几圈。 */
    private static final int SPIN_TURNS = 3;

    private SilentBellHud() {
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "silent_bell_hud"),
                (graphics, deltaTracker) -> {
                    int width = graphics.guiWidth();
                    int height = graphics.guiHeight();
                    Minecraft minecraft = Minecraft.getInstance();
                    if (minecraft.player == null || minecraft.options.hideGui || minecraft.screen != null
                            || SilentBellClientState.isDrawing()) {
                        return;
                    }
                    int count = Integer.bitCount(SilentBellClientState.mask());
                    ResourceLocation icon = ModUtils.modLoc("textures/gui/silent_bell/hud/" + count + ".png");
                    int x = width - HUD_WIDTH - HUD_MARGIN;
                    int y = height / 2 - HUD_HEIGHT / 2;
                    RenderSystem.enableBlend();
                    graphics.blit(icon, x, y, 0, 0, HUD_WIDTH, HUD_HEIGHT, HUD_WIDTH, HUD_HEIGHT);
                });

        event.registerAbove(VanillaGuiLayers.HOTBAR,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "silent_bell_draw"),
                (graphics, deltaTracker) -> {
                    int width = graphics.guiWidth();
                    int height = graphics.guiHeight();
                    float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
                    Minecraft minecraft = Minecraft.getInstance();
                    if (minecraft.player == null || minecraft.options.hideGui || !SilentBellClientState.isDrawing()) {
                        return;
                    }
                    drawDisk(graphics, width, height, SilentBellClientState.drawProgress(partialTick), partialTick);
                });
    }

    private static void drawDisk(GuiGraphics graphics, int width, int height, float progress, float partialTick) {
        int available = (int) Math.min(DISK_MAX_SIDE, Math.min(width * DISK_SIDE_RATIO, height - DISK_BOTTOM_INSET - 60));
        if (available < BASE_PIXELS * 2) {
            return;
        }
        // 整数倍放大，保持像素画不糊。
        int scale = Math.max(2, available / BASE_PIXELS);
        int side = BASE_PIXELS * scale;
        int cx = width / 2;
        int cy = height - DISK_BOTTOM_INSET - side / 2;

        int index = SilentBellClientState.drawIndex();
        int mask = SilentBellClientState.mask();
        boolean finished = progress >= 1.0F;

        // 匀速：符号/底座用线性进度；指针自己转得快得多，也是匀速。
        float linear = SilentBellClientState.drawProgressLinear(partialTick);
        // 符号圈的总转角：结束时必须让第 index 个符号停在正上方（0°）。
        float totalDegrees = 45.0F * (SilentBellEntry.count() * SPIN_TURNS - index);
        float spin = totalDegrees * linear;
        // 指针：多转几圈，停稳时尖端朝上（素材尖端朝下，所以补 180°）。
        float pointerSpin = 360.0F * POINTER_TURNS * linear + 180.0F;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(cx, cy, 0.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(-spin));
        pose.scale(scale, scale, 1.0F);
        // 底座画布的盘心在 (31.5,31.5)：blit 用整数 -32，再补半格，盘心正好落在原点。
        pose.translate(0.5F, 0.5F, 0.0F);
        graphics.blit(BASE, -Math.round(BASE_CENTER), -Math.round(BASE_CENTER), 0, 0,
                BASE_PIXELS, BASE_PIXELS, BASE_PIXELS, BASE_PIXELS);
        // 装饰层：跟着底座一起转。底座是不透明白盘，画在底座下面会被整块盖住看不见，
        // 所以放在"底座之上、符号之下"。
        graphics.blit(DECORATION, -DECORATION_PIXELS / 2, -DECORATION_PIXELS / 2, 0, 0,
                DECORATION_PIXELS, DECORATION_PIXELS, DECORATION_PIXELS, DECORATION_PIXELS);
        pose.popPose();

        // —— 八个符号：只换位置，朝向固定 ——
        float radius = (float) RING_RADIUS_PIXELS * scale;
        int symbolSize = SYMBOL_PIXELS * scale;
        int symbolOffset = symbolSize / 2;
        for (SilentBellEntry entry : SilentBellEntry.values()) {
            float angle = (float) Math.toRadians(entry.angleDegrees() + spin);
            int sx = cx + Math.round((float) Math.sin(angle) * radius) - symbolOffset - SYMBOL_NUDGE;
            int sy = cy - Math.round((float) Math.cos(angle) * radius) - symbolOffset - SYMBOL_NUDGE;
            boolean active = (mask & (1 << entry.index())) != 0;
            // 动画没结束时，"停在指针下的那一个"提前显示为激活，收敛时不会闪一下。
            if (!finished && entry.index() == index) {
                active = true;
            }
            graphics.blit(entry.texture(active), sx, sy, 0, 0, symbolSize, symbolSize, symbolSize, symbolSize);
        }

        // —— 指针：最上层，在盘心原地快速旋转 ——
        // 素材内容中心是 (32, 36)（下面那截长尾让 bbox 不是正方形），按它对齐盘心。
        pose.pushPose();
        pose.translate(cx, cy, 0.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(pointerSpin));
        pose.scale(scale * POINTER_SCALE, scale * POINTER_SCALE, 1.0F);
        graphics.blit(POINTER, -Math.round(POINTER_CENTER_X), -Math.round(POINTER_CENTER_Y),
                0, 0, POINTER_PIXELS, POINTER_PIXELS, POINTER_PIXELS, POINTER_PIXELS);
        pose.popPose();
    }
}
