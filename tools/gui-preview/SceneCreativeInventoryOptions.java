import java.nio.file.Path;

/** Compare the live atlases with four offline proposals. Logical canvas 423 x 354. */
public final class SceneCreativeInventoryOptions {
    private static final Path ROOT = Path.of("docs/proposals/creative-inventory/options");
    private static final String[] GEAR = {
        "hall_tendon infection_bone bonecrusher_core domite_crystal domerite_ingot hard_fragments live_meat void_rune acid_sac",
        "host_meat death_star true_copper raw_light_anomaly_metal light_anomaly_steel raw_heavy_anomaly_metal heavy_anomaly_steel hall_ice_crystal magic_cata",
        "crimson_vow crude_sword domerite_sword silent_daylight syringe light_anomaly_boomerang heavy_anomaly_boomerang withered_blade crude_pickaxe"
    };
    private static final String[] MAGIC = {
        "wand_common wand_fire wand_water wand_nature wand_light wand_void wand_death wand_mysterious void_shard",
        "fire_ball tidal_pulse briar_snare purifying_light black_hole soul_drink arcane_step flame_slash freezing_rain",
        "source_mana_plate fire_mana_plate water_mana_plate nature_mana_plate light_mana_plate void_mana_plate death_mana_plate mysterious_mana_plate magic_cata",
        "mana_bottle fire_mana_bottle water_mana_bottle nature_mana_bottle light_mana_bottle void_mana_bottle death_mana_bottle mysterious_mana_bottle shield_ward"
    };
    private record Style(String id, String label, int title, int section, boolean shadow, int accent) {
        PreviewTexture atlas(PreviewCanvas c, String name) {
            return id.equals("current") ? c.texture("textures/gui/creative_inventory/" + name + ".png")
                    : c.textureFromFile(ROOT.resolve(id).resolve(name + ".png"));
        }
    }
    private static final Style CURRENT = new Style("current", "Current", 0xFF303E4C, 0xFF303E4C, false, 0xFFB6E2ED);
    private static final Style[] OPTIONS = {
        new Style("A", "Pearl", 0xFF303E4C, 0xFF303E4C, false, 0xFFB6E2ED),
        new Style("B", "Garnet", 0xFF563328, 0xFFFFEAC0, true, 0xFFFFBD8F),
        new Style("C", "Grove", 0xFF254B3A, 0xFF214635, false, 0xFFB4E8AE),
        new Style("D", "Astral", 0xFF39315F, 0xFFFFF3DC, true, 0xFFD9BCFF)
    };

    private static Style pearl(String id, String name) {
        return new Style(id, name, 0xFF303E4C, 0xFF303E4C, false, 0xFFB6E2ED);
    }

    public static void render(PreviewCanvas c, float time) {
        if (time == 1) {
            Style a = OPTIONS[0], a1 = pearl("A1", "Satin"), a2 = pearl("A2", "Silverwing"), a3 = pearl("A3", "Inlay");
            for (Style style : new Style[]{a1, a2, a3}) {
                c.clear(0xFF191D28);
                pair(c, a, style, 8, false);
                pair(c, a, style, 182, true);
                c.save("compare-" + style.id);
            }
            c.clear(0xFF191D28);
            pair(c, a, a1, 8, false);
            pair(c, a2, a3, 182, false);
            c.save("pearl");
            c.clear(0xFF191D28);
            pair(c, a, a1, 8, true);
            pair(c, a2, a3, 182, true);
            c.save("pearl-magic");
        }
        for (Style style : OPTIONS) {
            c.clear(0xFF191D28);
            pair(c, CURRENT, style, 8, false);
            pair(c, CURRENT, style, 182, true);
            c.save("compare-" + style.id);
        }
        c.clear(0xFF191D28);
        pair(c, OPTIONS[0], OPTIONS[1], 8, false);
        pair(c, OPTIONS[2], OPTIONS[3], 182, false);
    }

    private static void pair(PreviewCanvas c, Style left, Style right, int y, boolean magic) {
        panel(c, left, 11, y + 28, magic);
        panel(c, right, 217, y + 28, magic);
    }

    private static void panel(PreviewCanvas c, Style s, int x, int y, boolean magic) {
        c.pushTransform();
        c.translate(x, y);
        String label = s == CURRENT ? s.label : s.id + "  /  " + s.label;
        c.text(label, 33, -16, s.accent, false);
        PreviewTexture tabs = s.atlas(c, "tabs");
        crop(c, tabs, 0, -28, 26, 32, 0, 32);
        item(c, "example_item", 5, -19);
        crop(c, s.atlas(c, "tab_items"), 0, 0, 195, 136, 0, 0);
        c.text("Rotten Ruins", 8, 6, s.title, false);
        crop(c, tabs, 175, magic ? 83 : 35, 12, 15, 232, 0);
        section(c, s, 17, magic ? "Magic" : "Materials");
        if (!magic) section(c, s, 71, "Weapons & Tools");
        String[] rows = magic ? MAGIC : GEAR;
        for (int i = 0; i < rows.length; i++)
            row(c, rows[i], !magic && i == 2 ? 90 : 36 + 18 * i);
        row(c, "crude_sword crimson_vow domerite_pickaxe wand_void fire_ball", 112);
        c.fill(135, 112, 16, 16, 0x55FFFFFF);
        c.popTransform();
    }

    private static void row(PreviewCanvas c, String names, int y) {
        int x = 9;
        for (String name : names.split(" ")) {
            item(c, name, x, y);
            x += 18;
        }
    }

    private static void item(PreviewCanvas c, String name, int x, int y) {
        c.blit(c.texture("textures/item/" + name + ".png"), x, y, 16, 16);
    }

    private static void section(PreviewCanvas c, Style s, int y, String title) {
        crop(c, s.atlas(c, "dividers"), 8, y, 162, 18, 0, 0);
        c.text(title, 8 + (162 - c.textWidth(title)) / 2, y + 4, s.section, s.shadow);
    }

    private static void crop(PreviewCanvas c, PreviewTexture tex, int x, int y, int w, int h, int u, int v) {
        c.blit(tex, x, y, w, h, u/256f, v/256f, (u+w)/256f, (v+h)/256f);
    }
}
