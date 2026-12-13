package org.bytechen.rottenruins.client.gui.markdown;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;

/** A standalone reader. Other GUIs can embed {@link MarkdownView} directly. */
public final class MarkdownScreen extends Screen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_PANEL_WIDTH = 416;
    private static final int OUTER_MARGIN = 12;
    private static final int CONTENT_PADDING = 16;
    private static final int HEADER_HEIGHT = 28;
    private static final int ERROR_LINE_HEIGHT = MarkdownTheme.TEXT_BOX_HEIGHT + 3;

    private final Screen parent;
    private final ResourceLocation document;
    private MarkdownView view;
    private Component error;
    private List<FormattedCharSequence> errorLines = List.of();
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;

    public MarkdownScreen(Screen parent, ResourceLocation document) {
        super(Component.translatable("rotten_ruins.gui.markdown.title"));
        this.parent = parent;
        this.document = document;
    }

    public static void open(ResourceLocation document) {
        Minecraft.getInstance().setScreen(new MarkdownScreen(null, document));
    }

    @Override
    protected void init() {
        if (view == null && error == null) {
            try {
                view = MarkdownView.load(minecraft, document, this::handleComponentClicked);
            } catch (FileNotFoundException failure) {
                error = Component.translatable("rotten_ruins.gui.markdown.missing", document.toString());
            } catch (IOException failure) {
                LOGGER.warn("Could not load Markdown document {}", document, failure);
                error = Component.translatable("rotten_ruins.gui.markdown.unreadable", document.toString());
            }
        }
        panelWidth = Math.max(1, Math.min(MAX_PANEL_WIDTH, width - 2 * OUTER_MARGIN));
        panelLeft = (width - panelWidth) / 2;
        int contentWidth = Math.max(1, panelWidth - 2 * CONTENT_PADDING);
        int maxContentHeight = Math.max(1, height - 2 * OUTER_MARGIN - HEADER_HEIGHT - 2 * CONTENT_PADDING);
        int contentHeight;
        if (view != null) {
            view.fitToContent(contentWidth, maxContentHeight);
            contentHeight = view.getHeight();
        } else {
            errorLines = font.split(error.copy().withStyle(MarkdownTheme.BODY.withColor(MarkdownTheme.ERROR)), contentWidth);
            contentHeight = Math.min(maxContentHeight, Math.max(ERROR_LINE_HEIGHT, errorLines.size() * ERROR_LINE_HEIGHT));
        }
        panelHeight = HEADER_HEIGHT + 2 * CONTENT_PADDING + contentHeight;
        panelTop = (height - panelHeight) / 2;
        if (view != null) {
            view.setPosition(panelLeft + CONTENT_PADDING, panelTop + HEADER_HEIGHT + CONTENT_PADDING);
            addRenderableWidget(view);
        }
        Component done = CommonComponents.GUI_DONE.copy().withStyle(MarkdownTheme.BODY);
        int buttonWidth = Math.max(44, font.width(done) + 16);
        addRenderableWidget(new DoneButton(panelLeft + panelWidth - buttonWidth - 8, panelTop + 5, buttonWidth, done));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        int right = panelLeft + panelWidth;
        int bottom = panelTop + panelHeight;
        int headerBottom = panelTop + HEADER_HEIGHT;
        graphics.fill(panelLeft + 2, panelTop + 3, right + 2, bottom + 3, 0x50000000);
        graphics.fill(panelLeft, panelTop, right, bottom, MarkdownTheme.CANVAS);
        graphics.fill(panelLeft + 1, panelTop + 1, right - 1, headerBottom, MarkdownTheme.SURFACE);
        graphics.renderOutline(panelLeft, panelTop, panelWidth, panelHeight, MarkdownTheme.BORDER);
        graphics.fill(panelLeft + 1, headerBottom - 1, right - 1, headerBottom, MarkdownTheme.BORDER);
        if (!errorLines.isEmpty()) {
            int y = headerBottom + CONTENT_PADDING;
            for (FormattedCharSequence line : errorLines) {
                if (y + MarkdownTheme.TEXT_BOX_HEIGHT > bottom - CONTENT_PADDING) {
                    break;
                }
                graphics.drawString(font, line, panelLeft + CONTENT_PADDING,
                        y + MarkdownTheme.TEXT_ORIGIN_Y, MarkdownTheme.ERROR, false);
                y += ERROR_LINE_HEIGHT;
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && view != null && view.hasPointerCapture()) {
            // The default Screen release only reaches widgets still under the pointer.
            setDragging(false);
            return view.mouseReleased(mouseX, mouseY, button);
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return (view != null && view.keyPressed(keyCode, scanCode, modifiers))
                || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private final class DoneButton extends Button {
        private DoneButton(int x, int y, int width, Component label) {
            super(x, y, width, 18, label, button -> MarkdownScreen.this.onClose(), DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            graphics.fill(x, y, x + getWidth(), y + getHeight(),
                    isHoveredOrFocused() ? MarkdownTheme.CONTROL_HOVER : MarkdownTheme.CONTROL);
            graphics.renderOutline(x, y, getWidth(), getHeight(),
                    isFocused() ? 0xFF000000 | MarkdownTheme.LINK : MarkdownTheme.BORDER);
            Component label = getMessage();
            graphics.drawString(font, label, x + (getWidth() - font.width(label)) / 2,
                    y + (getHeight() - MarkdownTheme.TEXT_BOX_HEIGHT) / 2 + MarkdownTheme.TEXT_ORIGIN_Y,
                    MarkdownTheme.TEXT, false);
        }
    }
}
