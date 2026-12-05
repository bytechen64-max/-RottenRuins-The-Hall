package org.bytechen.rottenruins.client.gui.markdown;

import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

/** GitHub Dark-inspired colors for the document and its reader controls. */
final class MarkdownTheme {
    static final int CANVAS = 0xFF0D1117;
    static final int SURFACE = 0xFF161B22;
    static final int BORDER = 0xFF30363D;
    static final int CONTROL = 0xFF21262D;
    static final int CONTROL_HOVER = 0xFF30363D;
    static final int TEXT = 0xC9D1D9;
    static final int EMPHASIS = 0xF0F6FC;
    static final int MUTED = 0x8B949E;
    static final int LINK = 0x58A6FF;
    static final int ERROR = 0xFF7B72;

    // At the bundled font size, WenKai glyphs can extend 4.63 px above Minecraft's draw origin.
    static final int TEXT_ORIGIN_Y = 5;
    static final int TEXT_BOX_HEIGHT = 14;
    static final Style BODY = Style.EMPTY
            .withFont(ResourceLocation.fromNamespaceAndPath("rotten_ruins", "wenkai"))
            .withColor(TEXT);

    private MarkdownTheme() {}
}
