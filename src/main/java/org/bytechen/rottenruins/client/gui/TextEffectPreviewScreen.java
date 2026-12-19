package org.bytechen.rottenruins.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.bytechen.rottenruins.api.text.TextEffectIds;
import org.bytechen.rottenruins.api.text.TextEffectText;
import org.bytechen.rottenruins.client.rend.SplendidingShaders;
import org.bytechen.rottenruins.client.rend.text.effect.TextEffectSettings;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/** /rrsfx screen 默认展示字形预设，保留原有的基础效果页。 */
@OnlyIn(Dist.CLIENT)
public final class TextEffectPreviewScreen extends Screen {

    private static final int ROWS_TOP = 62;
    private static final int ROW_HEIGHT = 16;
    private static final int HINT_BOTTOM_GAP = 30;
    private static final int PANEL_MARGIN = 8;
    private static final int PANEL_PADDING = 6;

    /** 刻意选长句：渐变要够长才看得出过渡，抖动/波浪要够多字才看得出相邻字的相位差。 */
    private static final String SAMPLE = "腐朽的低语仍在蔓延，它们记得你的名字";

    /** 直接取 TextEffectIds 里的默认调色板，不另立一套 —— 否则换主题色时演示屏会和真实效果不一致。 */
    private static final int GRAD_FROM = TextEffectIds.DEFAULT_GRAD_FROM;
    private static final int GRAD_TO = TextEffectIds.DEFAULT_GRAD_TO;
    private static final int PALE = TextEffectIds.DEFAULT_PALE;

    /** 一行样本：label 是自己拼的 [rrs:xxx] 外观串，sample 是 TextEffectText 生成的真实标记文本。 */
    private record Row(String label, String sample) {}

    private final List<Row> presets = List.of(
            preset(TextEffectIds.CROWN, "王庭鎏金", "当第七顶王冠坠入尘土"),
            preset(TextEffectIds.EMBER, "焚骨余烬", "灰烬中仍有一颗心在燃烧"),
            preset(TextEffectIds.FROST, "永冬霜棱", "冰封之海下传来钟声"),
            preset(TextEffectIds.ECLIPSE, "赤环日蚀", "黑日升起，群鸦噤声"),
            preset(TextEffectIds.TIDE, "深海幽潮", "沉没的祭坛随月潮苏醒"),
            preset(TextEffectIds.RIFT, "断界错频", "裂隙  SIGNAL LOST"),
            preset(TextEffectIds.VENOM, "腐疫垂涎", "孢子在你的血管里生根"),
            preset(TextEffectIds.ASTRAL, "星轨幻梦", "群星在梦境的彼端重逢"));
    private final List<Row> basics = buildRows();
    private List<Row> rows = presets;
    private Button presetTab;
    private Button basicTab;

    private static Row preset(String id, String name, String text) {
        return new Row(label(id), TextEffectText.preset(name + "  " + text, id));
    }

    public TextEffectPreviewScreen() {
        super(Component.translatable("rotten_ruins.gui.textfx.title"));
    }

    @Override
    protected void init() {
        presetTab = addRenderableWidget(Button.builder(Component.literal("01   字形预设"), b -> select(presets))
                .bounds(width / 2 - 102, 34, 100, 18).build());
        basicTab = addRenderableWidget(Button.builder(Component.literal("02   基础效果"), b -> select(basics))
                .bounds(width / 2 + 2, 34, 100, 18).build());
        select(rows);
    }

    private void select(List<Row> page) {
        rows = page;
        presetTab.active = rows != presets;
        basicTab.active = rows != basics;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
            select(rows == presets ? basics : presets);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    /** 最后一行演示效果叠加：颜色类与位移类 span 在解析计划里是两条独立通道，shake 包 gradient 可同时生效。 */
    private static List<Row> buildRows() {
        String combined = TextEffectText.shake(
                TextEffectText.gradient(SAMPLE, GRAD_FROM, GRAD_TO), 1.0F, 2.0F);

        return List.of(
                new Row(label(TextEffectIds.GRAD), TextEffectText.gradient(SAMPLE, GRAD_FROM, GRAD_TO)),
                new Row(label(TextEffectIds.SOLID), TextEffectText.solid(SAMPLE, PALE)),
                new Row(label(TextEffectIds.RAINBOW), TextEffectText.rainbow(SAMPLE)),
                new Row(label(TextEffectIds.PULSE), TextEffectText.pulse(SAMPLE, PALE, 0.35F, 1.0F)),
                new Row(label(TextEffectIds.SHAKE), TextEffectText.shake(SAMPLE, 1.0F, 2.0F)),
                new Row(label(TextEffectIds.WAVE), TextEffectText.wave(SAMPLE, 1.2F, 12.0F, 1.0F)),
                new Row(label(TextEffectIds.GLITCH), TextEffectText.glitch(SAMPLE, 2.5F, 12.0F, 0.10F)),
                new Row(label("grad+shake"), combined));
    }

    /** 不能直接画 §[rrs:xxx] 原文：那是真的效果标记，引擎会把整段吃成空 span，标签消失或颜色漏给后面的字。 */
    private static String label(String effectId) {
        return "§8[§7rrs§8:§f" + effectId + "§8]";
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // isPauseScreen()=false，背景世界还在跑；不先铺原版暗色遮罩，深色样本压在世界画面上会看不清。
        this.renderBackground(guiGraphics);

        int centerX = this.width / 2;
        int leftX = contentLeft();
        int contentW = contentWidth();

        int panelTop = ROWS_TOP - PANEL_PADDING;
        int panelBottom = ROWS_TOP + this.rows.size() * ROW_HEIGHT + 4;
        guiGraphics.fill(leftX - PANEL_PADDING, panelTop,
                leftX + contentW + PANEL_PADDING, panelBottom, 0xD810101A);
        guiGraphics.renderOutline(leftX - PANEL_PADDING, panelTop,
                contentW + PANEL_PADDING * 2, panelBottom - panelTop, 0x665D5874);

        guiGraphics.drawCenteredString(this.font, this.title, centerX, 10, 0xFFFFFF);
        guiGraphics.drawCenteredString(this.font, Component.literal(engineLine()), centerX, 21, 0xFFFFFF);
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        int labelX = leftX + 2;
        int sampleX = leftX + 108;
        int hoveredRow = rowAt(mouseX, mouseY);

        for (int i = 0; i < this.rows.size(); i++) {
            Row row = this.rows.get(i);
            int rowY = ROWS_TOP + i * ROW_HEIGHT;

            if (i == hoveredRow) {
                guiGraphics.fill(leftX - PANEL_PADDING, rowY - 1,
                        leftX + contentW + PANEL_PADDING, rowY + ROW_HEIGHT - 3, 0x22FFFFFF);
            }

            // 左列是说明文字，不希望被动画干扰：关阴影（阴影会让"字在动"更难判断）。
            guiGraphics.drawString(this.font, Component.literal(row.label()), labelX, rowY, 0xFFFFFF, false);

            // 右列必须走 Component/Font 绘制路径才会进解析层；阴影保持开启，亮色字在深色底板上更清晰。
            guiGraphics.drawString(this.font, Component.literal(row.sample()), sampleX, rowY, 0xFFFFFF, true);
        }

        // 高分辨率下放大悬停行，方便查看字内的渐变和描边。
        if (height >= 276) {
            String sample = rows.get(Math.max(0, hoveredRow)).sample();
            float scale = Math.min(3F, (width - 32F) / Math.max(1, font.width(sample)));
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(centerX, (panelBottom + height - HINT_BOTTOM_GAP) * 0.5F - 4F * scale, 0);
            guiGraphics.pose().scale(scale, scale, 1);
            guiGraphics.drawCenteredString(font, sample, 0, 0, 0xFFFFFF);
            guiGraphics.pose().popPose();
        }

        guiGraphics.drawCenteredString(this.font,
                Component.translatable("rotten_ruins.gui.textfx.hint"),
                centerX, this.height - HINT_BOTTOM_GAP, 0xAAAAAA);
        guiGraphics.drawCenteredString(this.font, Component.literal(runtimeLine()),
                centerX, this.height - 18, 0xFFFFFF);
    }

    /** 引擎状态行（总开关 / 钩子旁路 / 时间源 / 每帧动画字形预算）；每帧重建而不缓存，/rrsfx on|off 才能即时反映。 */
    private static String engineLine() {
        return "§7FX " + onOff(TextEffectSettings.enabled())
                + "§7 · hooks " + onOff(TextEffectSettings.hooksEnabled())
                + "§7 · GLSL " + (SplendidingShaders.glyphFinishShader == null ? "§6N/A" : "§aOK")
                + "§7 · " + (TextEffectSettings.useGameTime() ? "GAME" : "WALL")
                + " · glyphs §f" + TextEffectSettings.maxAnimatedGlyphs();
    }

    /** 底部运行时状态：ON/OFF + 全局强度/速度倍率（与 {@code /rrsfx off} 对照时看这一行）。 */
    private static String runtimeLine() {
        return "§8runtime " + onOff(TextEffectSettings.runtimeEnabled())
                + "§8 · intensity §f" + oneDecimal(TextEffectSettings.intensity())
                + "§8 · speed §f" + oneDecimal(TextEffectSettings.speed());
    }

    private static String onOff(boolean value) {
        return value ? "§aON" : "§cOFF";
    }

    /** 一位小数：强度/速度是 0.05~8 的倍率，1 位足够且不会把这一行撑到换行。 */
    private static String oneDecimal(float value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /** 内容区宽度：屏幕越宽给到 CONTENT_MAX_WIDTH 为止，再宽只增加左右留白。 */
    private int contentWidth() {
        return Math.min(this.width - (PANEL_MARGIN + PANEL_PADDING) * 2, 360);
    }

    private int contentLeft() {
        return (this.width - contentWidth()) / 2;
    }

    /** 鼠标所在的样本行；不在样本区返回 -1（顺带验证"画出来的坐标"和"看到的坐标"一致）。 */
    private int rowAt(double mouseX, double mouseY) {
        if (mouseY < ROWS_TOP) return -1;
        int index = (int) ((mouseY - ROWS_TOP) / ROW_HEIGHT);
        if (index < 0 || index >= this.rows.size()) return -1;
        if (mouseX < contentLeft() - PANEL_PADDING
                || mouseX > contentLeft() + contentWidth() + PANEL_PADDING) {
            return -1;
        }
        return index;
    }

    /**
     * 不暂停背景世界：动画走墙钟，暂停与否不影响相位；还能边开着预览屏边看背景世界里已跑的文字是否同样在动，
     * 一条线索同时验证"本屏自绘"和"全局接管"两条路径。
     */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
