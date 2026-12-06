package org.bytechen.rottenruins.client.gui.markdown;

import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

/**
 * 阅读器配色。默认一套是 GitHub Dark；{@link #MONOCHROME} 是黑白终端版，
 * 只给「缄默索引系统」这类嵌在黑白界面里的视图用，独立的 {@link MarkdownScreen} 不影响。
 *
 * <p>正文字体不在配色里换：两套都用 WenKai，文档的排版高度（{@code MarkdownTheme.TEXT_BOX_HEIGHT}）
 * 是照它标定的。只改颜色不动字形，行高、折行和图片位置都不会变。</p>
 *
 * @param text            正文默认色
 * @param emphasis        标题 / 加粗色
 * @param muted           列表符号、次要信息
 * @param link            链接色（带下划线）
 * @param border          分隔线、引用条、表格线
 * @param surface         代码块 / 表格行的底色
 * @param canvas          表格隔行底色
 * @param error           错误提示色
 * @param scrollThumb     滚动条滑块
 * @param scrollThumbHover 滑块悬停 / 拖动
 * @param body            正文基础样式（字体 + 默认色）
 */
public record MarkdownPalette(int text, int emphasis, int muted, int link, int border,
                              int surface, int canvas, int error,
                              int scrollThumb, int scrollThumbHover, Style body) {

    private static final ResourceLocation WENKAI =
            ResourceLocation.fromNamespaceAndPath("rotten_ruins", "wenkai");

    /** 独立阅读器用的原配色（GitHub Dark）。 */
    public static final MarkdownPalette DEFAULT = new MarkdownPalette(
            0xC9D1D9, 0xF0F6FC, 0x8B949E, 0x58A6FF, 0x30363D,
            0x161B22, 0x0D1117, 0xFF7B72,
            0xFF484F58, 0xFF8B949E,
            Style.EMPTY.withFont(WENKAI).withColor(0xC9D1D9));

    /** 黑白终端：和 IndexQueryScreen 的灰阶调色板同源，没有任何色相。 */
    public static final MarkdownPalette MONOCHROME = new MarkdownPalette(
            0xFFE9E9E9, 0xFFFFFFFF, 0xFF9B9B9B, 0xFFFFFFFF, 0xFF3C3C3C,
            0xFF161616, 0xFF0A0A0A, 0xFFB5B5B5,
            0xFF4A4A4A, 0xFFB5B5B5,
            Style.EMPTY.withFont(WENKAI).withColor(0xFFE9E9E9));
}
