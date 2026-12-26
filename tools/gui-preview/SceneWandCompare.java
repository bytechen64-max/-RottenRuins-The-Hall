import org.bytechen.rottenruins.client.gui.WandSlot;

/** Render at 360 x 210 logical pixels. */
final class SceneWandCompare {
    public static void render(PreviewCanvas c, float time) throws Exception {
        PreviewTexture slots = WandWidgets.load(c);
        PreviewTexture fire = c.texture("textures/item/fire_ball.png");
        c.clear(0xFF263630);
        String[] titles = {"Current", "A   Slot", "B   Ring"};
        for (int i = 0; i < 3; i++) {
            int y = 35 + 70 * i;
            c.fillGradientV(0, y - 34, 360, 68, 0xFF526451, 0xFF293B34);
            c.text(titles[i], 9, y - 4, 0xFFFFFFFF, true);
            c.blit(slots, 71, y - 11, 182, 22, 0, 0, 182f/256, 22f/256);
            c.blit(slots, 70, y - 12, 24, 22, 0, 22f/256, 24f/256, 44f/256);
            if (i == 0) {
                var motion = new org.bytechen.rottenruins.client.gui.WandHudMotion();
                motion.update(0, org.bytechen.rottenruins.client.gui.WandHudGeometry.Target.NONE,
                        .78f, .68f, time, "fire", "staff");
                SceneWandHud.draw(c, motion, 293, y, 1, 2, 0, time);
            } else if (i == 1) {
                drawSlot(c, slots, fire, 260, y, time);
            } else {
                c.blit(fire, 282, y - 16, 16, 16);
                for (int x = -13; x <= 13; x++) {
                    for (int dy = -13; dy <= 13; dy++) {
                        double radius = Math.hypot(x, dy);
                        if (radius < 10 || radius >= 14) continue;
                        double angle = (Math.atan2(x, -dy) / (2 * Math.PI) + 1) % 1;
                        int color = 0xFF171819;
                        if (radius >= 11 && radius < 13 && Math.floorMod(Math.round(angle * 80), 5) != 0)
                            color = angle < 1 - time ? 0xFFFFCB72 : 0xFF515151;
                        c.fill(290 + x, y - 8 + dy, 1, 1, color);
                    }
                }
                bars(c, 274, y + 8);
            }
        }
        c.save(time > 0 ? "cooldown" : "ready");
        c.clear(0xFF263630);
        for (int row = 0; row < 2; row++) {
            int y = 30 + row * 60;
            c.fillGradientV(0, y - 29, 360, 59, 0xFF526451, 0xFF293B34);
            c.text(row == 0 ? "Ready" : "50%", 9, y - 4, 0xFFFFFFFF, true);
            c.blit(slots, 89, y - 11, 182, 22, 0, 0, 182f/256, 22f/256);
            c.blit(slots, 88, y - 12, 24, 22, 0, 22f/256, 24f/256, 44f/256);
            drawSlot(c, slots, fire, 278, y, row * .5f);
        }
        c.save("wand_slot");
    }

    private static void drawSlot(PreviewCanvas c, PreviewTexture slots, PreviewTexture fire,
                                 int left, int y, float remaining) {
        c.blit(slots, left, y - 11, 11, 22, 0, 0, 11f/256, 22f/256);
        c.blit(slots, left + 11, y - 11, 11, 22, 171f/256, 0, 182f/256, 22f/256);
        c.blit(fire, left + 3, y - 8, 16, 16);
        WandSlot.Fill fill = (x, top, w, h, color) -> c.fill(left + x, y - 11 + top, w, h, color);
        WandSlot.cooldown(fill, remaining);
        WandSlot.bars(fill, .78f, .68f);
    }

    private static void bars(PreviewCanvas c, int x, int y) {
        for (int i = 0; i < 2; i++) {
            c.fill(x, y, 32, 5, 0xFF101010);
            c.fill(x + 1, y + 1, 30, 3, 0xFF393939);
            int width = i == 0 ? 23 : 20;
            c.fill(x + 1, y + 1, width, 3, i == 0 ? 0xFF318CC8 : 0xFFCE812D);
            c.fill(x + 1, y + 1, width, 1, i == 0 ? 0xFF91E4FF : 0xFFFFDA80);
            y += 7;
        }
    }
}
