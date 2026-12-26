package org.bytechen.rottenruins.client.gui;

/** Slot-local coordinates shared by the Forge HUD and offline preview. */
public final class WandSlot {
    private WandSlot() {}

    public interface Fill {
        void rect(int x, int y, int width, int height, int color);
    }

    public static WandHudGeometry.Target target(double x, double y) {
        if (x < 0 || y < 0 || y >= 22) return WandHudGeometry.Target.NONE;
        if (x < 22) return WandHudGeometry.Target.ICON;
        if (x < 26 || x >= 58 || y < 4 || y >= 18) return WandHudGeometry.Target.NONE;
        return y < 11 ? WandHudGeometry.Target.PLAYER : WandHudGeometry.Target.WAND;
    }

    /** Soft pixel steps outside the frame and a tinted backing behind the item. */
    public static void glow(Fill fill, int color, boolean hovered) {
        int rgb = color & 0xFFFFFF;
        for (int i = 1; i <= 3; i++) {
            int radius = 11 + i;
            int alpha = (hovered ? 32 : 20) >> (2 * (i - 1));
            fill.rect(-10, -radius, 20, 1, alpha << 24 | rgb);
            fill.rect(-10, radius - 1, 20, 1, alpha << 24 | rgb);
            fill.rect(-radius, -10, 1, 20, alpha << 24 | rgb);
            fill.rect(radius - 1, -10, 1, 20, alpha << 24 | rgb);
        }
        fill.rect(-8, -8, 16, 16, (hovered ? 0x48000000 : 0x30000000) | rgb);
        fill.rect(-6, -6, 12, 12, 0x30000000 | rgb);
    }

    public static void bars(Fill fill, float player, float reserve) {
        bar(fill, 5, player, 0xFF318CC8, 0xFF91E4FF);
        bar(fill, 12, reserve, 0xFFCE812D, 0xFFFFDA80);
    }

    private static void bar(Fill fill, int y, float fraction, int color, int highlight) {
        fill.rect(26, y, 32, 5, 0xFF101010);
        fill.rect(27, y + 1, 30, 3, 0xFF393939);
        int width = Math.round(30 * fraction);
        if (width > 0) {
            fill.rect(27, y + 1, width, 3, color);
            fill.rect(27, y + 1, width, 1, highlight);
        }
    }

    public static void cooldown(Fill fill, float remaining) {
        int height = Math.round(16 * remaining);
        if (height > 0) fill.rect(3, 19 - height, 16, height, 0x99050912);
    }
}
