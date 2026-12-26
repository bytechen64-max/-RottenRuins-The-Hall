import org.bytechen.rottenruins.client.gui.WandSlot;
import org.bytechen.rottenruins.client.gui.WandHudPicker;

/** Vanilla hotbar slots in the same eight directions used by the HUD. */
final class SceneWandPicker {
    public static void render(PreviewCanvas c, float time) throws Exception {
        PreviewTexture widgets = WandWidgets.load(c);
        c.fillGradientV(0, 0, 320, 180, 0xFF526451, 0xFF293B34);
        int cx = 226, cy = 90;
        slot(c, widgets, cx, cy, "fire_ball", false, 0xFFFF762C);
        String[] icons = {"arcane_step", "briar_snare", "spear_of_judgment", "purifying_light",
                "tidal_pulse", "suppression_field", "fire_ball", "arcane_step"};
        int[] colors = {0xFFA678FF, 0xFF81DD53, 0xFFFFB838, 0xFFFFED80,
                0xFF46D4FF, 0xFFD88DFF, 0xFFFF762C, 0xFFA678FF};
        for (int i = 0; i < icons.length; i++) {
            if (i == 6) continue;
            var p = WandHudPicker.position(i, 1);
            slot(c, widgets, cx + Math.round(p.x()), cy + Math.round(p.y()), icons[i], i == 2, colors[i]);
        }
        c.fill(10, 73, 130, 34, 0xF0100010);
        c.fill(11, 74, 128, 32, 0xFF280958);
        c.fill(12, 75, 126, 30, 0xFF100010);
        c.text("Spear of Judgment", 16, 80, 0xFFFFFFFF, true);
        c.text("LMB select / RMB close", 16, 93, 0xFFAAAAAA, true);
        c.save("wand_picker");
    }

    private static void slot(PreviewCanvas c, PreviewTexture widgets, int x, int y,
                             String item, boolean hover, int tint) {
        c.blit(widgets, x - 11, y - 11, 11, 22, 0, 0, 11f/256, 22f/256);
        c.blit(widgets, x, y - 11, 11, 22, 171f/256, 0, 182f/256, 22f/256);
        WandSlot.glow((dx, dy, w, h, color) -> c.fill(x + dx, y + dy, w, h, color), tint, hover);
        if (hover) c.blit(widgets, x - 12, y - 12, 24, 22, 0, 22f/256, 24f/256, 44f/256);
        c.blit(c.texture("textures/item/" + item + ".png"), x - 8, y - 8, 16, 16);
    }
}
