package org.bytechen.rottenruins.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.client.gui.markdown.MarkdownPalette;
import org.bytechen.rottenruins.client.gui.markdown.MarkdownView;
import org.bytechen.rottenruins.content.index.IndexCatalog;
import org.bytechen.rottenruins.content.index.IndexEntry;
import org.bytechen.rottenruins.content.item.IndexQueryMenu;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.util.List;

/**
 * 「缄默索引系统」界面。
 *
 * <h3>三段式</h3>
 * <ol>
 *   <li><b>校验</b>：左上角格物院「六分」徽记淡入，徽记上六向刻度有一道追光绕圈；
 *       上方一行「正在进行校验」，下面一条分两段停顿爬升的进度条，
 *       进度条下方逐行吐校验日志，另有一条从上往下扫的扫描带；</li>
 *   <li><b>通过</b>：进度条满格拉成纯白、整块闪白一次，徽记同时爆一下白光并轻微弹大，
 *       文字换成「校验成功，欢迎进入缄默索引系统」；</li>
 *   <li><b>查询列表</b>：分区标题 + 列头 + 条目行（编号 / 条目 / 状态），悬停高亮。</li>
 * </ol>
 *
 * <p>点一条不是在本类里自己排版正文，而是把现成的 {@link MarkdownView} 嵌进面板——条目的正文
 * 就是一份 Markdown 文档，标题、列表、引用、插图与滚动都由那套解析器负责；
 * ESC 或点底栏退回列表。用嵌入式视图而不是另开一屏，是因为本界面挂在容器菜单上，
 * 换屏会把菜单关掉，回来就只剩一个空壳。</p>
 *
 * <h3>为什么这么写</h3>
 * <p>整块界面只画几何图形（{@code fill} / {@code fillGradient}），唯一的贴图是组织徽记
 * （{@code textures/gui/index_query/emblem_gewuyuan.png}，由矢量稿以 4× 超采样烘成 44px）。
 * 时间轴按 {@link Util#getMillis()} 算而不是按帧累加 —— 掉帧只会让画面跳，
 * 不会让 1.9 秒的校验变成 5 秒。</p>
 *
 * <p>点击可以跳过当前段（校验 → 通过 → 列表各跳一次）；ESC 照旧关界面。</p>
 */
public final class IndexQueryScreen extends AbstractContainerScreen<IndexQueryMenu> {

    /** 校验段 / 通过段时长（毫秒）。 */
    private static final long BOOT_MS = 1900L;
    private static final long ACK_MS = 1250L;
    /** 每段开头的淡入时长。 */
    private static final long FADE_MS = 180L;

    // ── 调色：纯黑白终端 —— 近黑底、灰阶字、白描边；通过段直接拉到纯白 ──
    // 只有 alpha 在变，色相一律留空（R=G=B），避免屏幕上一丁点彩色透出来。
    private static final int BACKDROP = 0xD9000000;
    private static final int PANEL = 0xF50A0A0A;
    private static final int PANEL_GLOW = 0x24FFFFFF;
    private static final int BORDER = 0xFF3C3C3C;
    private static final int RULE = 0x33BDBDBD;
    private static final int BORDER_TOP = 0x55FFFFFF;
    private static final int TEXT = 0xFFE9E9E9;
    private static final int TEXT_DIM = 0xFF9B9B9B;
    private static final int TEXT_FAINT = 0xFF6B6B6B;
    private static final int ACCENT = 0xFFFFFFFF;
    private static final int BAR_TRACK = 0xFF1E1E1E;
    private static final int BAR_LOW = 0xFF5A5A5A;
    private static final int BAR_HIGH = 0xFFFFFFFF;
    private static final int SUCCESS = 0xFFFFFFFF;
    private static final int SUCCESS_DIM = 0xFFB5B5B5;

    // ── 组织徽记：格物院 · 六分（反白）。贴图按矢量稿烘成 44px，1:1 贴，不缩放 ──
    private static final ResourceLocation EMBLEM = ResourceLocation.fromNamespaceAndPath(HallMod.MODID,
            "textures/gui/index_query/emblem_gewuyuan.png");
    private static final int EMBLEM_SIZE = 44;
    /** 左边让开四角括号（括号臂到 x=13），否则徽记会压在上面。 */
    private static final int EMBLEM_X = 18;
    private static final int EMBLEM_Y = 4;
    /** 徽记纹样色（#EDE7DA），追光与脉冲点都用它，保证和贴图同源。 */
    private static final int EMBLEM_INK = 0xFFEDE7DA;
    /** 六向刻度追光转一圈的时间；刻度在贴图里半径约 11~15px，追光走 13.5px。 */
    private static final long SWEEP_MS = 2800L;
    private static final float SWEEP_RADIUS = 13.5F;

    // ── 纵向布局（相对面板顶部）──
    private static final int HEADER_H = 52;
    private static final int CAPTION_Y = 64;
    private static final int BAR_Y = 86;
    private static final int BAR_H = 14;

    /**
     * 校验进度的时间轴：两段可见的停顿（0.30→0.38、0.62→0.70），
     * 读起来像真在逐段核对，而不是一条匀速滑到头的假进度。
     */
    private static final float[] BOOT_TIME = {0.00F, 0.30F, 0.38F, 0.62F, 0.70F, 0.90F, 1.00F};
    private static final float[] BOOT_RATIO = {0.00F, 0.18F, 0.20F, 0.55F, 0.57F, 0.96F, 1.00F};

    /** 打开界面的时刻；{@code init} 里种下，重设窗口时不重置。 */
    private long openedAt;

    /** 列表最多显示几行（面板高度决定，不是数据条数）。 */
    private static final int MAX_ROWS = 3;

    /** 正在阅读的条目；{@code null} 表示停在列表页。 */
    private IndexEntry openEntry;
    /** 嵌入式 Markdown 视图：正文、滚动、插图都由它画。 */
    private MarkdownView view;

    /** 列表页的面板尺寸。 */
    private static final int BASE_WIDTH = 320;
    private static final int BASE_HEIGHT = 200;
    /** 阅读态面板的目标尺寸（屏幕装不下时按屏幕留边收）。 */
    private static final int READING_MAX_WIDTH = 420;
    private static final int READING_MAX_HEIGHT = 300;
    /** 阅读态展开 / 收回的时长。 */
    private static final long READING_MS = 340L;
    /** 当前阅读展开进度：0 = 列表尺寸，1 = 阅读尺寸。 */
    private float readingScale;
    private float scaleFrom;
    private float scaleTo;
    private long scaleStart;
    /** 最近一次给 Markdown 视图设过的边界；不重复设，滚动条拖动才不会被每帧清掉。 */
    private int viewX = Integer.MIN_VALUE;
    private int viewY;
    private int viewW;
    private int viewH;
    /** 阅读区：面板内标题行之下、底栏之上。 */
    private static final int ENTRY_VIEW_TOP = 84;
    private static final int ENTRY_VIEW_BOTTOM_PAD = 28;
    /** 展开时盖住未显示部分的面板色（不透明，避免文字透出来）。 */
    private static final int ENTRY_MASK = 0xFF0A0A0A;
    /** 收回结束后列表重新出现时的一小段淡入。 */
    private long listFadeAt;

    public IndexQueryScreen(IndexQueryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = BASE_WIDTH;
        this.imageHeight = BASE_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        // 重设窗口会清空子控件，阅读中的 Markdown 视图要重新挂回去
        applyPanelSize();
        if (this.view != null) {
            addRenderableWidget(this.view);
        }
    }

    /** 打开一条目；文档缺失时保持列表页，不弹错。 */
    private void openEntry(IndexEntry entry) {
        try {
            this.view = MarkdownView.load(this.minecraft, entry.document(), style -> false,
                    MarkdownPalette.MONOCHROME);
        } catch (IOException failure) {
            this.view = null;
            return;
        }
        this.openEntry = entry;
        this.readingScale = 0F;
        this.scaleFrom = 0F;
        this.scaleTo = 1F;
        this.scaleStart = Util.getMillis();
        this.viewX = Integer.MIN_VALUE;
        applyPanelSize();
        addRenderableWidget(this.view);
    }

    /** 阅读态正在收回（已经按过返回，等尺寸动画走完再回列表）。 */
    private boolean closing() {
        return this.openEntry != null && this.scaleTo <= 0F;
    }

    /** 开始收回：先留着视图和正文，让面板平滑缩回列表尺寸。 */
    private void beginClose() {
        if (this.openEntry == null || closing()) {
            return;
        }
        this.scaleFrom = this.readingScale;
        this.scaleTo = 0F;
        this.scaleStart = Util.getMillis();
    }

    /** 尺寸归零后真正卸掉阅读态。 */
    private void finishClose() {
        if (this.view != null) {
            removeWidget(this.view);
            this.view = null;
        }
        this.openEntry = null;
        this.readingScale = 0F;
        this.scaleTo = 0F;
        this.viewX = Integer.MIN_VALUE;
        this.listFadeAt = Util.getMillis();
    }

    /** 推进展开 / 收回进度；归零时收尾。 */
    private void updateReadingScale() {
        if (this.openEntry == null) {
            this.readingScale = 0F;
            return;
        }
        float p = Mth.clamp((Util.getMillis() - this.scaleStart) / (float) READING_MS, 0F, 1F);
        p = p * p * (3F - 2F * p);
        this.readingScale = Mth.lerp(p, this.scaleFrom, this.scaleTo);
        if (this.scaleTo <= 0F && this.readingScale <= 0F) {
            finishClose();
        }
    }

    /** 面板尺寸、位置与视图边界都跟着当前进度走。 */
    private void applyPanelSize() {
        float scale = this.openEntry == null ? 0F : this.readingScale;
        this.imageWidth = Math.round(Mth.lerp(scale, BASE_WIDTH, readingWidth()));
        this.imageHeight = Math.round(Mth.lerp(scale, BASE_HEIGHT, readingHeight()));
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
        syncViewBounds();
    }

    private int readingWidth() {
        return Math.max(BASE_WIDTH, Math.min(READING_MAX_WIDTH, this.width - 16));
    }

    private int readingHeight() {
        return Math.max(BASE_HEIGHT, Math.min(READING_MAX_HEIGHT, this.height - 16));
    }

    private void syncViewBounds() {
        if (this.view == null) {
            this.viewX = Integer.MIN_VALUE;
            return;
        }
        int x = this.leftPos + 16;
        int y = this.topPos + ENTRY_VIEW_TOP;
        int w = this.imageWidth - 32;
        int h = Math.max(1, this.imageHeight - ENTRY_VIEW_TOP - ENTRY_VIEW_BOTTOM_PAD);
        if (x == this.viewX && y == this.viewY && w == this.viewW && h == this.viewH) {
            return;
        }
        this.viewX = x;
        this.viewY = y;
        this.viewW = w;
        this.viewH = h;
        this.view.setBounds(x, y, w, h);
    }

    private long elapsed() {
        return Util.getMillis() - this.openedAt;
    }

    // ══════════════════════════════════════════════════════════════
    // 渲染入口
    // ══════════════════════════════════════════════════════════════

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 先推进阅读态尺寸再画：面板、控件边界、正文都跟着同一进度
        updateReadingScale();
        applyPanelSize();

        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);

        long elapsed = elapsed();
        if (elapsed < BOOT_MS) {
            renderBoot(graphics, elapsed);
        } else if (elapsed < BOOT_MS + ACK_MS) {
            renderAck(graphics, elapsed - BOOT_MS);
        } else if (this.openEntry != null) {
            renderEntryChrome(graphics);
        } else {
            renderList(graphics, elapsed - BOOT_MS - ACK_MS, mouseX, mouseY);
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, this.width, this.height, BACKDROP);
    }

    /** 面板底子：纯色 + 顶部冷光 + 边框 + 四角括号，每帧都一样，所以放在 renderBg。 */
    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos, y = this.topPos, w = this.imageWidth, h = this.imageHeight;
        graphics.fill(x, y, x + w, y + h, PANEL);
        graphics.fillGradient(x + 1, y + 1, x + w - 1, y + HEADER_H, PANEL_GLOW, 0x00000000);
        graphics.fill(x, y, x + w, y + 1, BORDER);
        graphics.fill(x, y + h - 1, x + w, y + h, BORDER);
        graphics.fill(x, y, x + 1, y + h, BORDER);
        graphics.fill(x + w - 1, y, x + w, y + h, BORDER);
        graphics.fill(x + 1, y + 1, x + w - 1, y + 2, BORDER_TOP);
        bracket(graphics, x + 4, y + 4, 1, 1);
        bracket(graphics, x + w - 5, y + 4, -1, 1);
        bracket(graphics, x + 4, y + h - 5, 1, -1);
        bracket(graphics, x + w - 5, y + h - 5, -1, -1);
    }

    /** 标题栏与正文都由本类自己画，原版的容器标题 / "Inventory" 标签一律不要。 */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    // ══════════════════════════════════════════════════════════════
    // 第一段：校验
    // ══════════════════════════════════════════════════════════════

    private void renderBoot(GuiGraphics graphics, long elapsed) {
        float alpha = Mth.clamp(elapsed / (float) FADE_MS, 0F, 1F);
        // 徽记自己再慢半拍淡入，像仪表上电
        drawEmblem(graphics, alpha * Mth.clamp(elapsed / 380F, 0F, 1F),
                1F + 0.05F * Mth.sin(elapsed / 340F), 1F);
        drawHeader(graphics, alpha);
        drawScanBand(graphics, elapsed, alpha);

        Component caption = Component.translatable("gui.rotten_ruins.index_query.boot.booting");
        // 偶尔抖 1px：自检时的不稳定感，但幅度小到不影响阅读
        int jitter = (elapsed / 130L) % 17L == 0L ? 1 : 0;
        centered(graphics, caption, this.leftPos + this.imageWidth / 2 + jitter,
                this.topPos + CAPTION_Y, fade(TEXT, alpha));

        float ratio = bootRatio(elapsed / (float) BOOT_MS);
        drawProgressBar(graphics, ratio, alpha, false);

        Component[] lines = {
                Component.translatable("gui.rotten_ruins.index_query.boot.line.1"),
                Component.translatable("gui.rotten_ruins.index_query.boot.line.2"),
                Component.translatable("gui.rotten_ruins.index_query.boot.line.3")
        };
        float[] marks = {0.16F, 0.52F, 0.92F};
        int baseY = this.topPos + 124;
        int visible = 0;
        for (int i = 0; i < lines.length; i++) {
            float lineAlpha = Mth.clamp((ratio - marks[i]) / 0.10F, 0F, 1F) * alpha;
            if (lineAlpha <= 0F) continue;
            visible = i + 1;
            graphics.drawString(this.font, prefix(lines[i]), this.leftPos + 26, baseY + i * 11,
                    fade(TEXT_DIM, lineAlpha), false);
        }
        if (visible > 0 && (elapsed / 260L) % 2L == 0L) {
            int cursorX = this.leftPos + 26 + this.font.width(prefix(lines[visible - 1])) + 2;
            int cursorY = baseY + (visible - 1) * 11;
            graphics.fill(cursorX, cursorY - 1, cursorX + 1, cursorY + 8, fade(ACCENT, alpha));
        }

        // 底部：跳过提示，慢慢呼吸
        float breathe = 0.5F + 0.5F * Mth.sin(elapsed / 220F);
        centered(graphics, Component.translatable("gui.rotten_ruins.index_query.boot.skip"),
                this.leftPos + this.imageWidth / 2, this.topPos + this.imageHeight - 18,
                fade(TEXT_FAINT, alpha * (0.45F + 0.55F * breathe)));
    }

    /**
     * 把 0..1 的线性时间映射成分段进度：段内用 smoothstep，段与段之间留可见停顿。
     */
    private static float bootRatio(float linear) {
        float p = Mth.clamp(linear, 0F, 1F);
        for (int i = 1; i < BOOT_TIME.length; i++) {
            if (p <= BOOT_TIME[i]) {
                float span = BOOT_TIME[i] - BOOT_TIME[i - 1];
                float k = span <= 0F ? 1F : (p - BOOT_TIME[i - 1]) / span;
                k = k * k * (3F - 2F * k);
                return Mth.lerp(k, BOOT_RATIO[i - 1], BOOT_RATIO[i]);
            }
        }
        return 1F;
    }

    // ══════════════════════════════════════════════════════════════
    // 第二段：通过
    // ══════════════════════════════════════════════════════════════

    private void renderAck(GuiGraphics graphics, long elapsed) {
        float alpha = Mth.clamp(elapsed / (float) FADE_MS, 0F, 1F);
        // 通过瞬间：徽记爆白 + 轻微弹大，然后回到常态
        float flash = 1F - Mth.clamp(elapsed / 260F, 0F, 1F);
        drawEmblem(graphics, 1F, 1F + 1.8F * flash, 1F + 0.07F * flash);
        drawHeader(graphics, alpha);

        Component success = Component.translatable("gui.rotten_ruins.index_query.boot.success");
        int centerX = this.leftPos + this.imageWidth / 2;
        centered(graphics, success, centerX, this.topPos + CAPTION_Y, fade(0x33FFFFFF, alpha));
        centered(graphics, success, centerX - 1, this.topPos + CAPTION_Y - 1, fade(0x22FFFFFF, alpha));
        centered(graphics, success, centerX, this.topPos + CAPTION_Y, fade(SUCCESS, alpha));

        drawProgressBar(graphics, 1F, alpha, true);
        // 满格之后条上还有一道亮带在扫，表示索引仍在读盘
        int barX = this.leftPos + 24;
        int barW = this.imageWidth - 48;
        int sweep = barX + (int) ((elapsed % 900L) / 900F * Math.max(1, barW - 24));
        graphics.fill(sweep, this.topPos + BAR_Y, Math.min(barX + barW, sweep + 24),
                this.topPos + BAR_Y + BAR_H, fade(0x40FFFFFF, alpha));

        graphics.drawString(this.font, Component.translatable("gui.rotten_ruins.index_query.ack.state"),
                this.leftPos + 24, this.topPos + 124, fade(SUCCESS_DIM, alpha), false);

        float breathe = 0.5F + 0.5F * Mth.sin(elapsed / 200F);
        centered(graphics, Component.translatable("gui.rotten_ruins.index_query.boot.loading"),
                centerX, this.topPos + 140, fade(TEXT_DIM, alpha * (0.4F + 0.6F * breathe)));

        // 通过瞬间的一下闪白
        float whole = 1F - Mth.clamp(elapsed / 260F, 0F, 1F);
        if (whole > 0F) {
            graphics.fill(this.leftPos, this.topPos, this.leftPos + this.imageWidth,
                    this.topPos + this.imageHeight, fade(0xFFFFFFFF, whole * 0.28F));
        }
    }

    // ══════════════════════════════════════════════════════════════
    // 第三段：查询列表
    // ══════════════════════════════════════════════════════════════

    private void renderList(GuiGraphics graphics, long elapsed, int mouseX, int mouseY) {
        float alpha = Mth.clamp(elapsed / (float) (FADE_MS + 120L), 0F, 1F);
        if (this.listFadeAt != 0L) {
            // 阅读态收回结束后列表直接接上：不再淡入一次，否则「查询索引」会再闪一下
            alpha = 1F;
        }
        drawEmblem(graphics, 1F, 1F + 0.03F * Mth.sin(elapsed / 420F), 1F);
        int x = this.leftPos, y = this.topPos;
        // 标题栏是常驻的：收回动画结束后列表内容淡入，但标题不该跟着闪一下
        drawHeader(graphics, 1F);

        List<IndexEntry> entries = IndexCatalog.entries();

        // 分区标题 + 条目计数
        graphics.drawString(this.font, Component.translatable("gui.rotten_ruins.index_query.list.title"),
                x + 16, y + 62, fade(ACCENT, alpha), false);
        String count = Component.translatable("gui.rotten_ruins.index_query.list.count",
                entries.size(), entries.size()).getString();
        graphics.drawString(this.font, count, x + this.imageWidth - 16 - this.font.width(count), y + 62,
                fade(TEXT_FAINT, alpha), false);
        graphics.fill(x + 16, y + 74, x + this.imageWidth - 16, y + 75, fade(RULE, alpha));

        // 列头
        graphics.drawString(this.font, Component.translatable("gui.rotten_ruins.index_query.list.col.id"),
                x + 28, y + 82, fade(TEXT_FAINT, alpha), false);
        graphics.drawString(this.font, Component.translatable("gui.rotten_ruins.index_query.list.col.entry"),
                x + 76, y + 82, fade(TEXT_FAINT, alpha), false);
        graphics.drawString(this.font, Component.translatable("gui.rotten_ruins.index_query.list.col.state"),
                x + this.imageWidth - 60, y + 82, fade(TEXT_FAINT, alpha), false);
        graphics.fill(x + 16, y + 94, x + this.imageWidth - 16, y + 95, fade(RULE, alpha));

        // 条目行；行位固定三格，条目多了也先只显示前三条
        int rows = Math.min(entries.size(), MAX_ROWS);
        for (int i = 0; i < rows; i++) {
            int rowY = y + 100 + i * 18;
            boolean hover = inside(mouseX, mouseY, x + 20, rowY, this.imageWidth - 40, 15);
            drawRow(graphics, x, rowY, entries.get(i), alpha, hover);
        }
        for (int i = rows; i < MAX_ROWS; i++) {
            int rowY = y + 100 + i * 18;
            graphics.fill(x + 20, rowY, x + this.imageWidth - 20, rowY + 15, fade(0x0CFFFFFF, alpha));
            graphics.fill(x + 24, rowY, x + 25, rowY + 15, fade(RULE, alpha));
        }

        if (entries.isEmpty()) {
            int centerX = x + this.imageWidth / 2;
            centered(graphics, Component.translatable("gui.rotten_ruins.index_query.list.empty"),
                    centerX, y + 122, fade(TEXT_DIM, alpha));
            centered(graphics, Component.translatable("gui.rotten_ruins.index_query.list.empty.hint"),
                    centerX, y + 136, fade(TEXT_FAINT, alpha));
        }

        // 底栏
        graphics.fill(x + 16, y + 172, x + this.imageWidth - 16, y + 173, fade(RULE, alpha));
        graphics.drawString(this.font, Component.translatable("gui.rotten_ruins.index_query.footer.esc"),
                x + 16, y + 178, fade(TEXT_FAINT, alpha), false);
        String state = Component.translatable("gui.rotten_ruins.index_query.footer.state").getString();
        graphics.drawString(this.font, state, x + this.imageWidth - 16 - this.font.width(state), y + 180,
                fade(SUCCESS_DIM, alpha), false);
    }

    /** 一行条目：编号 / 标题 / 状态；悬停时整行提亮，左侧亮杠从灰变白。 */
    private void drawRow(GuiGraphics graphics, int x, int rowY, IndexEntry entry, float alpha, boolean hover) {
        graphics.fill(x + 20, rowY, x + this.imageWidth - 20, rowY + 15,
                fade(hover ? 0x1CFFFFFF : 0x0CFFFFFF, alpha));
        graphics.fill(x + 24, rowY, x + 25, rowY + 15, fade(hover ? ACCENT : RULE, alpha));
        graphics.drawString(this.font, entry.code(), x + 28, rowY + 4,
                fade(hover ? TEXT : TEXT_FAINT, alpha), false);
        graphics.drawString(this.font, Component.translatable(entry.titleKey()), x + 76, rowY + 4,
                fade(hover ? ACCENT : TEXT, alpha), false);
        Component state = Component.translatable(entry.stateKey());
        graphics.drawString(this.font, state, x + this.imageWidth - 20 - this.font.width(state), rowY + 4,
                fade(SUCCESS_DIM, alpha), false);
    }


    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** 鼠标落在第几行上；不在任何一行返回 -1。 */
    private int rowAt(double mouseX, double mouseY) {
        int rows = Math.min(IndexCatalog.entries().size(), MAX_ROWS);
        for (int i = 0; i < rows; i++) {
            int rowY = this.topPos + 100 + i * 18;
            if (inside(mouseX, mouseY, this.leftPos + 20, rowY, this.imageWidth - 40, 15)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * 阅读态的边框：只在正文区外画东西（编号 / 标题 / 状态一行、分隔线、底栏）。
     * 正文本身由嵌入的 {@link MarkdownView} 在控件绘制阶段画，这里不碰那块矩形。
     *
     * <p>顶栏第一格故意和列表页画同一行「查询索引」（同位置、同颜色）：切页时这行字不动，
     * 编号 / 标题 / 状态挂在它后面，所以进入和返回时都不会出现"文字淡出再淡入"的闪。
     * 只有正文区做展开遮罩——未扫到的部分用面板色盖住，扫描边缘留一条白线。</p>
     */
    private void renderEntryChrome(GuiGraphics graphics) {
        float reveal = this.readingScale;
        drawEmblem(graphics, 1F, 1F, 1F);
        int x = this.leftPos, y = this.topPos;
        drawHeader(graphics, 1F);

        Component section = Component.translatable("gui.rotten_ruins.index_query.list.title");
        graphics.drawString(this.font, section, x + 16, y + 62, ACCENT, false);
        int codeX = x + 16 + this.font.width(section) + 14;
        graphics.drawString(this.font, this.openEntry.code(), codeX, y + 62, TEXT_FAINT, false);
        int titleX = codeX + this.font.width(this.openEntry.code()) + 12;
        graphics.drawString(this.font, Component.translatable(this.openEntry.titleKey()), titleX, y + 62,
                ACCENT, false);
        Component state = Component.translatable(this.openEntry.stateKey());
        graphics.drawString(this.font, state, x + this.imageWidth - 16 - this.font.width(state), y + 62,
                SUCCESS_DIM, false);
        graphics.fill(x + 16, y + 74, x + this.imageWidth - 16, y + 75, RULE);

        int shown = Math.round(this.viewH * reveal);
        if (shown < this.viewH) {
            graphics.fill(this.viewX, this.viewY + shown, this.viewX + this.viewW,
                    this.viewY + this.viewH, ENTRY_MASK);
            if (shown > 0) {
                graphics.fill(this.viewX, this.viewY + shown - 1, this.viewX + this.viewW,
                        this.viewY + shown, fade(ACCENT, 0.85F));
                graphics.fill(this.viewX, this.viewY + shown - 4, this.viewX + this.viewW,
                        this.viewY + shown - 1, fade(0x33FFFFFF, 1F));
            }
        }

        int footerY = y + this.imageHeight - ENTRY_VIEW_BOTTOM_PAD + 6;
        graphics.fill(x + 16, footerY - 6, x + this.imageWidth - 16, footerY - 5, RULE);
        graphics.drawString(this.font, Component.translatable("gui.rotten_ruins.index_query.detail.back"),
                x + 16, footerY, TEXT_FAINT, false);
        String tag = "RRS // IX-01";
        graphics.drawString(this.font, tag, x + this.imageWidth - 16 - this.font.width(tag), footerY,
                SUCCESS_DIM, false);
    }

    // ══════════════════════════════════════════════════════════════
    // 组织徽记（格物院 · 六分）与它的动画
    // ══════════════════════════════════════════════════════════════

    /**
     * 画左上角的组织徽记。
     *
     * <p>贴图是 1:1 贴的（不缩放采样，避免糊边）；{@code bright} 通过 shader color 做提亮，
     * 大于 1 时纹样会先烧到纯白、外盘也会被抬亮 —— 这就是"通过"那一下的爆白。
     * {@code scale} 用 pose 绕徽记中心缩放，只弹几帧，弹完立刻复位。</p>
     *
     * @param alpha  整枚徽记的透明度（开屏淡入）
     * @param bright 亮度倍率：1 = 原色，>1 提亮
     * @param scale  缩放：1 = 原尺寸
     */
    private void drawEmblem(GuiGraphics graphics, float alpha, float bright, float scale) {
        int x = this.leftPos + EMBLEM_X;
        int y = this.topPos + EMBLEM_Y;
        float cx = x + EMBLEM_SIZE / 2F;
        float cy = y + EMBLEM_SIZE / 2F;

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(cx, cy, 0F);
        pose.scale(scale, scale, 1F);
        pose.translate(-cx, -cy, 0F);

        graphics.setColor(bright, bright, bright, alpha);
        graphics.blit(EMBLEM, x, y, 0, 0, EMBLEM_SIZE, EMBLEM_SIZE, EMBLEM_SIZE, EMBLEM_SIZE);
        graphics.setColor(1F, 1F, 1F, 1F);

        drawTickSweep(graphics, cx, cy, alpha);
        pose.popPose();
    }

    /**
     * 六向刻度上的追光：一道亮斑绕徽记中心转圈，经过哪根刻度哪根亮。
     *
     * <p>角度从正上方（-90°）开始、顺时针排；追光位置取刻度中段半径，落在贴图的
     * 刻度线上而不是圆环上。距离越近越亮，超过 45° 完全熄灭。</p>
     */
    private void drawTickSweep(GuiGraphics graphics, float cx, float cy, float alpha) {
        float sweep = (elapsed() % SWEEP_MS) / (float) SWEEP_MS * 360F;
        for (int i = 0; i < 6; i++) {
            float base = -90F + i * 60F;
            float distance = Math.abs(((sweep - base + 540F) % 360F) - 180F);
            float weight = Mth.clamp(1F - distance / 45F, 0F, 1F);
            if (weight <= 0F) continue;
            double rad = Math.toRadians(base);
            int px = Math.round(cx + (float) Math.cos(rad) * SWEEP_RADIUS);
            int py = Math.round(cy + (float) Math.sin(rad) * SWEEP_RADIUS);
            graphics.fill(px - 1, py - 1, px + 1, py + 1, fade(EMBLEM_INK, alpha * weight * 0.9F));
        }
        // 中心点跟着呼吸，让徽记在静止的列表页也还有一口气
        float pulse = 0.5F + 0.5F * Mth.sin(elapsed() / 260F);
        int dotX = Math.round(cx);
        int dotY = Math.round(cy);
        graphics.fill(dotX - 1, dotY - 1, dotX + 1, dotY + 1,
                fade(EMBLEM_INK, alpha * (0.10F + 0.22F * pulse)));
    }

    // ══════════════════════════════════════════════════════════════
    // 小零件
    // ══════════════════════════════════════════════════════════════

    private void drawHeader(GuiGraphics graphics, float alpha) {
        int textX = this.leftPos + EMBLEM_X + EMBLEM_SIZE + 8;
        // 组织名在上、系统名在下：徽记是"谁的系统"，标题是"哪个系统"
        graphics.drawString(this.font, Component.translatable("gui.rotten_ruins.index_query.org"),
                textX, this.topPos + 13, fade(EMBLEM_INK, alpha * 0.8F), false);
        graphics.drawString(this.font, Component.translatable(IndexQueryMenu.TITLE_KEY),
                textX, this.topPos + 25, fade(ACCENT, alpha), false);
        String tag = "RRS // IX-01";
        graphics.drawString(this.font, tag, this.leftPos + this.imageWidth - 16 - this.font.width(tag),
                this.topPos + 25, fade(TEXT_FAINT, alpha), false);
        graphics.fill(this.leftPos + 16, this.topPos + HEADER_H, this.leftPos + this.imageWidth - 16,
                this.topPos + HEADER_H + 1, fade(BORDER, alpha));
    }

    /**
     * 进度条：外框 + 轨道 + 分段填充 + 亮头 + 20 格刻度，下面带「校验进度 / 百分比」。
     *
     * @param passed 通过态整条拉到纯白，亮头也换成白色
     */
    private void drawProgressBar(GuiGraphics graphics, float ratio, float alpha, boolean passed) {
        int x = this.leftPos + 24;
        int y = this.topPos + BAR_Y;
        int w = this.imageWidth - 48;
        int h = BAR_H;

        graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, fade(BORDER, alpha));
        graphics.fill(x, y, x + w, y + h, fade(BAR_TRACK, alpha));

        int fill = Math.round(w * Mth.clamp(ratio, 0F, 1F));
        if (fill > 0) {
            graphics.fill(x, y, x + fill, y + h, fade(passed ? SUCCESS_DIM : BAR_LOW, alpha));
            graphics.fill(x, y, x + fill, y + h / 2, fade(passed ? SUCCESS : BAR_HIGH, alpha * 0.6F));
            int head = x + fill;
            graphics.fill(Math.max(x, head - 2), y - 2, head, y + h + 2, fade(0xFFFFFFFF, alpha * 0.9F));
        }

        for (int i = 1; i < 20; i++) {
            int tick = x + w * i / 20;
            graphics.fill(tick, y, tick + 1, y + h, fade(0x66000000, alpha));
        }

        graphics.drawString(this.font, Component.translatable("gui.rotten_ruins.index_query.progress"),
                x, y + h + 6, fade(TEXT_FAINT, alpha), false);
        String percent = Math.round(Mth.clamp(ratio, 0F, 1F) * 100F) + "%";
        graphics.drawString(this.font, percent, x + w - this.font.width(percent), y + h + 6,
                fade(passed ? SUCCESS : TEXT_DIM, alpha), false);
    }

    /** 从上往下扫的淡白色扫描带，校验阶段才有。 */
    private void drawScanBand(GuiGraphics graphics, long elapsed, float alpha) {
        int top = this.topPos + HEADER_H + 6;
        int bottom = this.topPos + this.imageHeight - 26;
        int span = Math.max(1, bottom - top);
        int y = top + (int) ((elapsed % 2200L) / 2200F * span);
        graphics.fill(this.leftPos + 8, y - 5, this.leftPos + this.imageWidth - 8, y, fade(0x0FFFFFFF, alpha));
        graphics.fill(this.leftPos + 8, y, this.leftPos + this.imageWidth - 8, y + 1, fade(0x33FFFFFF, alpha));
    }

    private static Component prefix(Component text) {
        return Component.literal("> ").append(text);
    }

    /** 居中且不要阴影：终端界面靠字色对比，不靠原版那层右下灰影。 */
    private void centered(GuiGraphics graphics, Component text, int centerX, int y, int color) {
        graphics.drawString(this.font, text, centerX - this.font.width(text) / 2, y, color, false);
    }

    private static void bracket(GuiGraphics graphics, int x, int y, int dx, int dy) {
        int armX = x + dx * 9;
        int armY = y + dy * 9;
        graphics.fill(Math.min(x, armX), y, Math.max(x, armX) + 1, y + 1, ACCENT);
        graphics.fill(x, Math.min(y, armY), x + 1, Math.max(y, armY) + 1, ACCENT);
    }

    /** 按比例削 alpha；底色里本来就带 alpha 的也照此处理。 */
    private static int fade(int argb, float multiplier) {
        int a = (int) (((argb >>> 24) & 0xFF) * Mth.clamp(multiplier, 0F, 1F));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    // ══════════════════════════════════════════════════════════════
    // 输入：点击跳过当前段；点条目进阅读器
    // ══════════════════════════════════════════════════════════════

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        long elapsed = elapsed();
        if (elapsed < BOOT_MS) {
            this.openedAt = Util.getMillis() - BOOT_MS;
            return true;
        }
        if (elapsed < BOOT_MS + ACK_MS) {
            this.openedAt = Util.getMillis() - BOOT_MS - ACK_MS;
            return true;
        }
        if (this.openEntry != null) {
            // 阅读态：点底栏那一条退回列表，其余交给 Markdown 视图（滚动条、链接）
            if (closing()) {
                return true;
            }
            int footerTop = this.topPos + this.imageHeight - ENTRY_VIEW_BOTTOM_PAD;
            if (mouseY >= footerTop) {
                beginClose();
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }
        int row = rowAt(mouseX, mouseY);
        if (row >= 0) {
            openEntry(IndexCatalog.entries().get(row));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.openEntry != null && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            beginClose();
            return true;
        }
        return (this.view != null && this.view.keyPressed(keyCode, scanCode, modifiers))
                || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return (this.view != null && this.view.mouseScrolled(mouseX, mouseY, scrollX, scrollY))
                || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && this.view != null && this.view.hasPointerCapture()) {
            // 默认的分发只到指针下方的控件，拖出滚动条就收不到松手
            setDragging(false);
            return this.view.mouseReleased(mouseX, mouseY, button);
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
