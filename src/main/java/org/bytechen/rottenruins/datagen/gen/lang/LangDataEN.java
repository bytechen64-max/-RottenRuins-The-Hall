package org.bytechen.rottenruins.datagen.gen.lang;

import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.datagen.gen.AdvancementProviderData;
import org.bytechen.rottenruins.overworld.registry.AnomalyMetals;
import org.bytechen.rottenruins.overworld.registry.EntityTypeRegistry;
import org.bytechen.rottenruins.overworld.registry.RegisterBlock;
import org.bytechen.rottenruins.overworld.registry.RegisterEffect;
import org.bytechen.rottenruins.overworld.registry.RegisterItem;
import org.bytechen.rottenruins.overworld.registry.corruption.CorruptionBlocks;
import org.bytechen.rottenruins.overworld.registry.corruption.CorruptionEffects;
import org.bytechen.rottenruins.overworld.registry.corruption.CorruptionEntityTypes;
import org.bytechen.rottenruins.overworld.registry.corruption.CorruptionItems;
import org.bytechen.rottenruins.utils.TranslateUtils;
import net.minecraft.data.PackOutput;
import net.minecraftforge.common.data.LanguageProvider;

public class LangDataEN extends LanguageProvider {
    public LangDataEN(PackOutput output, String locale) {
        super(output, HallMod.MODID, locale);
    }

    @Override
    protected void addTranslations() {
        add("biome.rotten_ruins.shattered_lands", "Shattered Lands");
        add("biome.rotten_ruins.folded_fields", "Folded Fields");
        add("biome.rotten_ruins.pierced_continent", "Pierced Continent");

        add("tooltip.rotten_ruins.boomerang.damage", "Throw damage: %s");
        add("tooltip.rotten_ruins.boomerang.cooldown", "Throw cooldown: %s s");
        add(RegisterItem.HALL_BOOMERANG.get(), "Hall Boomerang");
        add(RegisterItem.LIGHT_ANOMALY_BOOMERANG.get(), "Light Anomaly Metal Boomerang");
        add(RegisterItem.HEAVY_ANOMALY_BOOMERANG.get(), "Heavy Anomaly Metal Boomerang");
        add(RegisterItem.COLLAPSAR_BADGE.get(), "Collapsar Prism Badge");
        add("item.rotten_ruins.collapsar_badge.desc", "§[rrs:astral]After the Great Collapse, the stars left their colors to you.§[/]");
        add("item.rotten_ruins.collapsar_badge.passive", "Damage taken is reduced by a flat 2 points (including direct health writes).");
        add(RegisterItem.COSMIC_BOOMERANG.get(), "Cosmic Boomerang");
        add("tooltip.rotten_ruins.cosmic_boomerang.hit", "Range %s blocks · Black Flash sets the target’s health to zero");
        add(EntityTypeRegistry.BOOMERANG.get(), "Hall Boomerang");
        add("gui.rotten_ruins.potential_crafting.start", "Craft");
        add("gui.rotten_ruins.potential_crafting.crafting", "Crafting…");
        add(RegisterItem.SOUL_DRINK.get(), "Soul Drink");
        add("staff_grade.rotten_ruins.common", "Grade: Common");
        add("staff_grade.rotten_ruins.epic", "Grade: Epic");
        add("staff_grade.rotten_ruins.legendary", "Grade: Legendary");
        add("tooltip.rotten_ruins.staff_grade_bonus", "+%s spell damage of the same school");
        add("effect.rotten_ruins.arcane_mark", "Arcane Mark");
        add("effect.rotten_ruins.corrosion", "Corrosion");
        add("effect.rotten_ruins.lethargy", "Lethargy");
        add("effect.rotten_ruins.frailty", "Frailty");
        add("effect.rotten_ruins.shield", "Shield");
        add("effect.rotten_ruins.bark_armor", "Bark Armor");
        add("effect.rotten_ruins.holy_wings", "Holy Wings");
        add("effect.rotten_ruins.flame_slash", "Flame Cleave");
        add("effect.rotten_ruins.stun", "Stunned");
        add("effect.rotten_ruins.ethereal", "Ethereal");
        add("message.rotten_ruins.knowledge_exhausted", "This knowledge has nothing left to teach you");
        add("message.rotten_ruins.knowledge.gained.mortal", "You have grasped the knowledge of the mortal realm");
        add("message.rotten_ruins.knowledge.gained.infernal", "You have grasped the knowledge of the Inferno");
        add("message.rotten_ruins.knowledge.gained.end", "You have grasped the knowledge of the End");
        add("tooltip.rotten_ruins.knowledge.desc.mortal",
                "§9The knowledge of §[rrs:grad:#F5E05A:#3FBF5F:speed=0.4]the mortal realm§[/]§9 will carry you onward");
        add("tooltip.rotten_ruins.knowledge.desc.infernal",
                "§9The knowledge of §[rrs:grad:#FF5A3C:#861414:speed=0.4]the Inferno§[/]§9 will carry you onward");
        add("tooltip.rotten_ruins.knowledge.desc.end",
                "§9The knowledge of §[rrs:grad:#B26BFF:#341040:speed=0.4]the End§[/]§9 will carry you onward");
        add("gui.rotten_ruins.jade.crafting", "Crafting %s%% · ~%s s");

        // ── Index Query Array / Silent Index System ──
        add("gui.rotten_ruins.index_query.title", "Silent Index System");
        add("gui.rotten_ruins.index_query.boot.booting", "Verifying");
        add("gui.rotten_ruins.index_query.boot.success", "Verification passed — welcome to the Silent Index System");
        add("gui.rotten_ruins.index_query.boot.line.1", "Linking index core");
        add("gui.rotten_ruins.index_query.boot.line.2", "Reading entry signatures");
        add("gui.rotten_ruins.index_query.boot.line.3", "Opening query channel");
        add("gui.rotten_ruins.index_query.boot.skip", "Click to skip verification");
        add("gui.rotten_ruins.index_query.boot.loading", "Loading index");
        add("gui.rotten_ruins.index_query.progress", "Verification");
        add("gui.rotten_ruins.index_query.ack.state", "Status: passed");
        add("gui.rotten_ruins.index_query.list.title", "Query Index");
        add("gui.rotten_ruins.index_query.org", "Gewuyuan");
        add("gui.rotten_ruins.index_query.list.count", "Entries %s / %s");
        add("gui.rotten_ruins.index_query.list.col.id", "ID");
        add("gui.rotten_ruins.index_query.list.col.entry", "Entry");
        add("gui.rotten_ruins.index_query.list.col.state", "State");
        add("gui.rotten_ruins.index_query.list.empty", "Index empty — no entries recorded");
        add("gui.rotten_ruins.index_query.list.empty.hint", "Query entries arrive in a later build");
        add("gui.rotten_ruins.index_query.footer.esc", "ESC · Disconnect");
        add("gui.rotten_ruins.index_query.footer.state", "Status: passed");

        // ── Entry: Source Charge (body lives in assets/rotten_ruins/markdown/en_us/index/source_charge.md) ──
        add("gui.rotten_ruins.index_query.detail.back", "ESC · Back to index");
        add("gui.rotten_ruins.index_query.entry.source_charge.title", "Source Charge");
        add("gui.rotten_ruins.index_query.entry.source_charge.state", "Filed");

        add("rotten_ruins.story.unknown", "Unknown story: %s");
        add("rotten_ruins.story.missing_ritual", "Ritual story unavailable. Check the fleshbed_start rule and its clocked story in the data pack.");
        add("rotten_ruins.story.respawn.first.0", "...You're back.\nDon't worry. See what's missing.");
        add("rotten_ruins.story.respawn.normal.0", "Welcome back. Need a moment to rest?");
        add("rotten_ruins.story.respawn.normal.1", "That road we just took.\nLet's walk it again.");
        add("rotten_ruins.story.respawn.normal.2", "At least this time, you know where the danger is.");
        add("rotten_ruins.story.respawn.normal.3", "Take it slow.\nWe'll set off when you're ready.");
        add("rotten_ruins.story.respawn.rapid.0", "Slow down. We still have time.");
        add("rotten_ruins.story.respawn.rapid.1", "You're back again");
        add("rotten_ruins.story.respawn.fall.0", "Next time, take a look down before you step.");
        add("rotten_ruins.story.respawn.fall.1", "Try to find a steadier path.");
        add("rotten_ruins.story.respawn.drown.0", "Now,\nyou're safe.");
        add("rotten_ruins.story.respawn.drown.1", "That was close.\nThis time, surface in time.");
        add("rotten_ruins.story.respawn.mob.0", "It's still waiting for you there.\nGo back when you're ready.");
        add("rotten_ruins.story.respawn.mob.1", "That one's tough.\nLet's try another approach.");
        add(RegisterItem.VOID_SHARD.get(), "Void Shard");
        add("rotten_ruins.story.fleshbed.1", "All things return to decay. The ending is already written...");
        add("rotten_ruins.story.fleshbed.2", "Still, some things can change. You can choose to stop.");
        add("rotten_ruins.story.fleshbed.3", "Watch out for them.");
        add("rotten_ruins.story.fleshbed.4", "Opportunity in the challenge...");
        add("rotten_ruins.fleshbed.feed", "Fleshbed: fed %s/%s rotten flesh");
        add("rotten_ruins.fleshbed.ready", "Fed %s/%s rotten flesh. Right-click again to begin the ritual.");
        add("rotten_ruins.fleshbed.started", "The ritual has begun...");
        add("rotten_ruins.fleshbed.running", "The ritual is in progress.");
        add("rotten_ruins.fleshbed.complete", "The ritual is complete.");
        add("rotten_ruins.fleshbed.space", "Not enough room. Leave clear, solid ground around all four sides of the fleshbed.");
        add("rotten_ruins.fleshbed.catalyst", "Fleshbed: %s/%s magic catalysts inserted");
        add("rotten_ruins.fleshbed.catalyst_ready", "%s/%s magic catalysts inserted. Right-click again to begin the hall summoning.");
        add("rotten_ruins.fleshbed.hall_started", "The Hall is descending...");
        add("rotten_ruins.fleshbed.hall_running", "The hall summoning is in progress.");
        add("rotten_ruins.fleshbed.hall_complete", "The Hall has taken root here.");
        add("rotten_ruins.story.opening", "Hi there, welcome to this time.\nYou might be a bit confused...\nI'll guide you! Try some gravel?");
        add(RegisterItem.TRUE_COPPER.get(), "§[rrs:grad:#B87333:#FFD1A3]True Copper Shortsword§[/]");
        add(RegisterItem.DEATH_DAGGER.get(), "Death Dagger");
        add(RegisterEffect.APOPTOSIS.get(), "Apoptosis");
        add("tooltip.rotten_ruins.death_dagger", "25% chance on hit to inflict Apoptosis I for 8 seconds");
        add(RegisterItem.WITHERED_BLADE.get(), "Withered Blade");
        add("tooltip.rotten_ruins.withered_blade", "30% chance on hit to inflict Wither I for 3 seconds");
        add("tooltip.rotten_ruins.withered_blade.skulls", "Every 5th swing hurls a blue wither skull forward");
        // Anomaly long gun: two chambers, right-click to load, left-click to fire
        add(RegisterItem.ANOMALY_LONG_GUN.get(), "Anomaly Long Gun");
        add(EntityTypeRegistry.ANOMALY_LONG_GUN_PROJECTILE.get(), "Anomaly Slug");
        add("tooltip.rotten_ruins.anomaly_long_gun.usage",
                "Right-click with an anomaly extract in the off hand to load one round (mixing is allowed)");
        add("tooltip.rotten_ruins.anomaly_long_gun.fire",
                "Left-click to fire; the slug applies the anomaly loaded into it");
        add("tooltip.rotten_ruins.anomaly_long_gun.chamber", "Chamber %s: %s");
        add("tooltip.rotten_ruins.anomaly_long_gun.ammo.empty", "Empty");
        add("tooltip.rotten_ruins.anomaly_long_gun.ammo.heat", "Heat anomaly");
        add("tooltip.rotten_ruins.anomaly_long_gun.ammo.cold", "Cold anomaly");
        add("tooltip.rotten_ruins.anomaly_long_gun.ammo.acid", "Acid anomaly");
        add("message.rotten_ruins.anomaly_long_gun.empty", "Both chambers are empty");
        add("message.rotten_ruins.anomaly_long_gun.full", "Both chambers are full");
        add("tooltip.rotten_ruins.index_query_array.use", "Right-click to open the Silent Index System");
        add("death.attack.apoptosis", "%1$s died of apoptosis");
        add("death.attack.apoptosis.player", "%1$s died of apoptosis while fighting %2$s");
        add("death.attack.anomaly_true", "%1$s died of anomalous damage");
        add("death.attack.anomaly_true.player", "%1$s died of anomalous damage while fighting %2$s");

        // RegisterTab sets the creative panel title color.
        add("itemGroup." + HallMod.MODID + ".main",
                "Rotten Ruins");
        // Section header rows inside the creative tab (see SectionedCreativeModeTab / RegisterTab)
        add("itemGroup." + HallMod.MODID + ".main.section.creatures", "Spawn Eggs");
        add("itemGroup." + HallMod.MODID + ".main.section.materials", "Materials");
        add("itemGroup." + HallMod.MODID + ".main.section.magic", "Magic");
        add("itemGroup." + HallMod.MODID + ".main.section.gear", "Weapons & Tools");
        add("itemGroup." + HallMod.MODID + ".main.section.blocks", "Blocks");
        add("itemGroup." + HallMod.MODID + ".main.section.misc", "Miscellaneous");
        add(RegisterItem.EXAMPLE_ITEM.get(), "Example Item");
        add(RegisterItem.INTRODUCTION.get(), "Mod Introduction");
        add(RegisterItem.SIMPLE_FIELD_METER.get(), "Simple Field Meter");
        add(RegisterItem.VOID_SWORD.get(), "Void Sword");
        add(RegisterItem.CRIMSON_VOW.get(), "Crimson Vow");
        add(RegisterItem.SILENT_DAYLIGHT.get(), "Silent Daylight");
        add(RegisterItem.HALL_BONE_FRAGMENTS.get(), "Hall Bone Fragments");
        add(RegisterItem.HALL_TENDON.get(), "Hall Tendon");
        // 补充缺失条目：畸骸末影珍珠
        add(RegisterItem.INF_ENDER_PEAR.get(), "§[rrs:glitch:amp=2.0]Infected Ender Pearl§[/]");
        add(RegisterItem.DOMITE_ORE.get(), "Domite Ore");
        add(RegisterItem.DOMERITE_ORE.get(), "Domerite Ore");
        add(RegisterItem.DOMITE_CRYSTAL.get(), "Domite Crystal");
        add(RegisterItem.DOMERITE_INGOT.get(), "Domerite Ingot");
        add(RegisterItem.DOMERITE_SWORD.get(), "Domerite Sword");
        add(RegisterItem.DOMERITE_PICKAXE.get(), "Domerite Pickaxe");
        add(RegisterItem.DOMERITE_AXE.get(), "Domerite Axe");
        add(RegisterItem.DOMERITE_SHOVEL.get(), "Domerite Shovel");
        add(RegisterItem.DOMERITE_HOE.get(), "Domerite Hoe");
        add(RegisterItem.ACID_ANOMALY_EXTRACT.get(), "Acid Anomaly Extract");
        add(RegisterItem.COLD_ANOMALY_EXTRACT.get(), "Cold Anomaly Extract");
        add(RegisterItem.HEAT_ANOMALY_EXTRACT.get(), "Heat Anomaly Extract");
        add(RegisterItem.HALL_ICE_CRYSTAL.get(), "Hall Ice Crystal");
        add(RegisterItem.HALL_HOLLOW_FLAME.get(), "Hall Hollow Flame");
        add(RegisterItem.HALL_ACID_CARAPACE.get(), "Hall Acid-Rotted Carapace");
        add(RegisterItem.INF_PLAYER_SPAWN_EGG.get(), "Infected Player Spawn Egg");
        add(RegisterItem.INF_ENDERMAN_SPAWN_EGG.get(), "Infected Enderman Spawn Egg");
        add(RegisterItem.INF_SKELETON_SPAWN_EGG.get(), "Infected Skeleton Spawn Egg");
        add(RegisterItem.BONECRUSHER_SPAWN_EGG.get(), "Hall Shell Spawn Egg");
        // 补充缺失条目：王庭重型轰炸刷怪蛋
        add(RegisterItem.HEAVY_BOMB_SPAWN_EGG.get(), "Heavy Bomb Spawn Egg");
        add(RegisterItem.RAMPART_SPAWN_EGG.get(), "Rampart Spawn Egg");
        add(RegisterItem.COLLAPSAR_SPAWN_EGG.get(), "Collapsar Spawn Egg");
        add(RegisterItem.WINDING_COLUMN_SPAWN_EGG.get(), "Winding Column Spawn Egg");
// 物品：补缺失条目
        add(RegisterItem.BONECRUSHER_CORE.get(), "Bonecrusher Core");
        add(RegisterItem.DOMERITE_STICK.get(), "Domerite Stick");
        add(RegisterItem.DOMERITE_LONGSWORD.get(), "Skyfall Verdict");

        add(RegisterItem.SCOUT_SPAWN_EGG.get(), "Ulcerated Scout Spawn Egg");
        add(RegisterItem.ABNORMAL_SQUID_SPAWN_EGG.get(), "Abnormal Squid Spawn Egg");
        add(RegisterItem.PURSUER_SPAWN_EGG.get(), "Ulcerated Pursuer Spawn Egg");
        add(RegisterItem.MONOLITH_SPAWN_EGG.get(), "Ulcerated Monolith Spawn Egg");

// 实体：补缺失条目
        add(EntityTypeRegistry.COLLAPSAR.get(), "Collapsar");
        // Defensive creature: the Winding Column (immobile · grab · damage transfer · burrow ambush)
        add(EntityTypeRegistry.WINDING_COLUMN.get(), "Winding Column");
        // 方块
        add(RegisterBlock.HALL_GRASS_BLOCK.get(), "Hall Grass Block");
        add(RegisterBlock.HALL_DIRT.get(), "Hall Dirt");
        add(RegisterBlock.HALL_STONE.get(), "Hall Stone");
        add(RegisterBlock.HALL_LOG.get(), "Hall Log");
        add(RegisterBlock.HALL_LEAVES.get(), "Hall Leaves");
        add(RegisterBlock.HALL_PILLAR.get(), "Hall Pillar");
        add(RegisterBlock.HALL_PLANKS.get(), "Hall Planks");
        add(RegisterBlock.HALL_STAIRS.get(), "Hall Stairs");
        add(RegisterBlock.HALL_SLAB.get(), "Hall Slab");
        add(RegisterBlock.HALL_FENCE.get(), "Hall Fence");
        add(RegisterBlock.HALL_FENCE_GATE.get(), "Hall Fence Gate");
        add(RegisterBlock.HALL_DOOR.get(), "Hall Wooden Door");
        add(RegisterBlock.HALL_TRAPDOOR.get(), "Hall Wooden Trapdoor");
        add(RegisterBlock.HALL_BUTTON.get(), "Hall Button");
        add(RegisterBlock.HALL_PRESSURE_PLATE.get(), "Hall Pressure Plate");
        add(RegisterBlock.HALL_STONE_STAIRS.get(), "Hall Stone Stairs");
        add(RegisterBlock.HALL_STONE_SLAB.get(), "Hall Stone Slab");
        add(RegisterBlock.HALL_STONE_WALL.get(), "Hall Stone Wall");
        add(RegisterBlock.HALL_STONE_BUTTON.get(), "Hall Stone Button");
        add(RegisterBlock.HALL_STONE_PRESSURE_PLATE.get(), "Hall Stone Pressure Plate");
        add(RegisterBlock.DOMITE_MINERAL.get(), "Domite Ore Block");
        add(RegisterBlock.DOMERITE_MINERAL.get(), "Domerite Ore Block");
        add(AnomalyMetals.LIGHT_ORE.get(), "Light Anomaly Metal Ore");
        add(AnomalyMetals.DEEPSLATE_LIGHT_ORE.get(), "Deepslate Light Anomaly Metal Ore");
        add(AnomalyMetals.RAW_LIGHT_METAL.get(), "Raw Light Anomaly Metal");
        add(AnomalyMetals.LIGHT_STEEL.get(), "Light Anomaly Steel");
        add(AnomalyMetals.LIGHT_STEEL_BLOCK.get(), "Block of Light Anomaly Steel");
        add(AnomalyMetals.LIGHT_GRATE.get(), "Light Anomaly Steel Grate");
        add(AnomalyMetals.HEAVY_ORE.get(), "Heavy Anomaly Metal Ore");
        add(AnomalyMetals.DEEPSLATE_HEAVY_ORE.get(), "Deepslate Heavy Anomaly Metal Ore");
        add(AnomalyMetals.RAW_HEAVY_METAL.get(), "Raw Heavy Anomaly Metal");
        add(AnomalyMetals.HEAVY_STEEL.get(), "Heavy Anomaly Steel");
        add(AnomalyMetals.HEAVY_STEEL_BLOCK.get(), "Block of Heavy Anomaly Steel");
        add(AnomalyMetals.HEAVY_FRAME.get(), "Heavy Anomaly Steel Frame");
        add(RegisterBlock.HALL_VINE.get(), "Hall Vine");
        add(RegisterBlock.HALL_FLOWER.get(), "Hall Flower");
        add(RegisterBlock.HALL_GRASS.get(), "Hall Grass");
        add(RegisterBlock.HALL_SANDSTONE.get(), "Collapsed Hall Sandstone");
        add(RegisterBlock.HALL_ASH_SAND.get(), "Hall Ash Sand");
        add(RegisterBlock.HALL_ASH_CUT_SANDSTONE.get(), "Cut Collapsed Hall Sandstone");
        add(RegisterBlock.HALL_ASH_SMOOTH_SANDSTONE.get(), "Smooth Collapsed Hall Sandstone");
        add(RegisterBlock.HALL_ASH_COLLAPSED_CHISELED_SANDSTONE.get(), "Chiseled Collapsed Hall Sandstone");
        add(RegisterBlock.HALL_ASH_CACTUS.get(), "Hall Ash Cactus");
        add(RegisterBlock.HALL_ASH_DEAD_BUSH.get(), "Hall Ash Dead Bush");

        // 实体
        add(EntityTypeRegistry.INF_PLAYER.get(), "Infected Player");
        add(EntityTypeRegistry.INF_ENDERMAN.get(), "Infected Enderman");
        add(EntityTypeRegistry.INF_SKELETON.get(), "Infected Skeleton");
        add(EntityTypeRegistry.INF_SKELETON_ARROW.get(), "Infected Skeleton Arrow");
        add(EntityTypeRegistry.HEAVY_BOMB.get(), "Heavy Bomb");
        add(EntityTypeRegistry.RAMPART.get(), "Rampart");
        add(EntityTypeRegistry.HEAVY_BOMB_TNT.get(), "Heavy Bomb TNT");
        add(EntityTypeRegistry.HEARTHSTONE.get(), "Hearthstone");
        add(EntityTypeRegistry.DEATH_HUNTER.get(), "Death Hunter");
        add(EntityTypeRegistry.BONECRUSHER.get(), "Hall Shell");
        add(EntityTypeRegistry.SHOCKWAVE.get(), "Shockwave");
        add(EntityTypeRegistry.METEORITE.get(), "Meteorite");
        // Skyfall Verdict: the field's descending blade (a pure-VFX skill entity,
        // but it still gets a readable name for debugging)
        add(EntityTypeRegistry.VERDICT_SWORD_DROP.get(), "Verdict Blade");
        // Skill / projectile entities: not listed as mobs, but damage-death messages and
        // third-party overlays (Jade/TOP) read entity.<namespace>.<id>; a missing key
        // prints the raw key into the player's screen.
        add(EntityTypeRegistry.FIRE_BALL.get(), "Fireball");
        add(EntityTypeRegistry.SPEAR_OF_JUDGMENT.get(), "Spear of Judgment");
        add(EntityTypeRegistry.BLACK_HOLE.get(), "Black Hole");
        add(EntityTypeRegistry.STORM_MANTA.get(), "Banishment Pod");
        add(EntityTypeRegistry.STORM_WHIRLPOOL.get(), "Storm Surge");
        add(EntityTypeRegistry.COLLAPSE.get(), "Collapse");
        add(EntityTypeRegistry.SWORD_AURA.get(), "Sword Aura");
        add(EntityTypeRegistry.METEOR_EVENT.get(), "Cataclysm Meteor");
        add(EntityTypeRegistry.OLYMPIAD_CUBE.get(), "Olympiad Cube");
        add(EntityTypeRegistry.VERDICT_BEAM.get(), "Verdict Beam");
        add(EntityTypeRegistry.VERDICT_FIELD.get(), "Verdict Field");
        add(EntityTypeRegistry.CRIMSON_VOW_CHARGE.get(), "Crimson Vow Charge");
        add(EntityTypeRegistry.CRIMSON_VOW_FIELD.get(), "Crimson Vow Field");
        add(EntityTypeRegistry.SCOUT.get(), "Ulcerated Scout");
        add(EntityTypeRegistry.ABNORMAL_SQUID.get(), "Abnormal Squid");
        add(EntityTypeRegistry.PURSUER.get(), "Ulcerated Pursuer");
        add(EntityTypeRegistry.MONOLITH.get(), "Ulcerated Monolith");

        // 状态效果
        add(RegisterEffect.ACID_ANOMALY_ADAPTATION.get(), "Acid Anomaly Adaptation");
        add(RegisterEffect.COLD_ANOMALY_ADAPTATION.get(), "Cold Anomaly Adaptation");
        add(RegisterEffect.HEAT_ANOMALY_ADAPTATION.get(), "Heat Anomaly Adaptation");
        add(RegisterEffect.VERDICT.get(), "Verdict");
        add(RegisterEffect.MANIC_DISCOMFORT.get(), "Manic Discomfort");
        // Skyfall Verdict: action-bar hint when right-clicking during cooldown
        add("item.rotten_ruins.domerite_longsword.cooldown", "Verdict not ready (%s s)");
        // Skyfall Verdict: pitch too low for the beam (this used to be completely silent)
        add("item.rotten_ruins.domerite_longsword.no_aim", "Not aimed — look up to bring down the verdict");
        // Skyfall Verdict: the skill hit nothing (a whiff only records a short cooldown)
        add("item.rotten_ruins.domerite_longsword.missed", "Whiff — cooldown refunded");

        // 难度选择 UI
        add(TranslateUtils.DIFFICULTY_EASY, "Easy");
        add(TranslateUtils.DIFFICULTY_NORMAL, "Normal");
        add(TranslateUtils.DIFFICULTY_HARD, "Hard");
        // The "Incomprehensible" tier name is drawn as a single Component by
        // DifficultySelectScreen, so effect markers are safe here (and degrade to plain text).
        add(TranslateUtils.DIFFICULTY_INCOMPREHENSIBLE, "§[rrs:glitch:amp=1.4]Incomprehensible§[/]");
        add(TranslateUtils.DIFFICULTY_EASY_TOOLTIP, "For new players — weaker anomalous creatures, abundant resources");
        add(TranslateUtils.DIFFICULTY_NORMAL_TOOLTIP, "Standard experience — balanced anomaly threats and resource distribution");
        // Difficulty tooltip lines are drawn as a single Component (DifficultySelectScreen), so they may
        // carry markers. Do NOT add markers to lore lines that go through FlowingNameColors / TooltipLines:
        // their per-character rebuild would split the markers across sibling components and show them raw.
        add(TranslateUtils.DIFFICULTY_HARD_TOOLTIP, "§[rrs:shake:amp=1.0]Higher damage, faster spread — for those who seek a real challenge§[/]");
        add(TranslateUtils.DIFFICULTY_INCOMPREHENSIBLE_TOOLTIP, "§[rrs:glitch:amp=2.0]All laws collapse, all order dissolves. Are you sure you can comprehend this?§[/]");
        add(TranslateUtils.GUI_DIFFICULTY_SELECT_TITLE, "Select Difficulty");
        add(TranslateUtils.GUI_DIFFICULTY_SELECT_HINT, "Choose the world difficulty (can be changed later via commands)");

        // Tooltip copy
        // Shared mechanic lines live once (several blocking weapons share them);
        // each item only owns its own flavour. A "label + body" line is split into
        // two keys because the per-character gradient flattens a line via getString()
        // (see client.rend.text.TooltipLines).
        // %% is vanilla TranslatableContents' escape (see its FORMAT_PATTERN block).
        add(TranslateUtils.TOOLTIP_LABEL_BLOCK, "Block");
        add(TranslateUtils.TOOLTIP_BLOCK, "Hold right-click to raise the blade · frontal attacks only");
        add(TranslateUtils.TOOLTIP_TRAIT, "Unbreakable · Fireproof · Returned after crafting");
        add(TranslateUtils.TOOLTIP_BAR_LABEL, "Block mitigation");
        add(TranslateUtils.TOOLTIP_BAR_VALUE, "%s%%");

        add(TranslateUtils.CRIMSON_VOW_TOOLTIP_LORE, "\"By blood I vow: this blade shall not break.\"");
        add(TranslateUtils.CRIMSON_VOW_TOOLTIP_LABEL_TRAIT, "Vow");
        add(TranslateUtils.CRIMSON_VOW_TOOLTIP_LABEL_SIGIL, "Oath");
        add(TranslateUtils.CRIMSON_VOW_TOOLTIP_SIGIL,
                "Sneak + right-click to raise the blade · when fully charged, unfurl a crimson sigil where you look (20s)");
        add(TranslateUtils.CRIMSON_VOW_COOLDOWN, "The oath is not yet ready (%s s)");
        add(TranslateUtils.CRIMSON_VOW_TOOLTIP_DEBUG,
                "Debug · block resolves x%s%% · frontal only %s · use duration %s ticks · entity reach +%s");

        add(TranslateUtils.SILENT_DAYLIGHT_TOOLTIP_LORE, "\"Noon is silent; only cold water remains.\"");
        // Death message for the SilentDaylight damage type (damage_type/silent_daylight_ice.json)
        // %1$s = victim, %2$s = killer; the killer is intentionally not printed
        add("death.attack.rotten_ruins.silent_daylight_ice", "%1$s was frozen to death, teammate turn off the CDU");
        add("death.attack.rotten_ruins.silent_daylight_ice.item", "%1$s was frozen to death, teammate turn off the CDU");
        add("death.attack.rotten_ruins.silent_daylight_ice.player", "%1$s was frozen to death, teammate turn off the CDU");
        add(TranslateUtils.SILENT_DAYLIGHT_TOOLTIP_LABEL_TIDE, "Tide");
        add(TranslateUtils.SILENT_DAYLIGHT_TOOLTIP_TIDE, "The blade lies under a layer of flowing water");
        add(TranslateUtils.SILENT_DAYLIGHT_TOOLTIP_LABEL_TRAIT, "Daylight");
        add(TranslateUtils.SILENT_DAYLIGHT_TOOLTIP_LABEL_SLASH, "Slash");
        add(TranslateUtils.SILENT_DAYLIGHT_TOOLTIP_SLASH,
                "Any left-click hit adds %s long blue-white slashes · each deals %s frost damage + %s%% of max health to everything within %s blocks");
        add(TranslateUtils.SILENT_DAYLIGHT_TOOLTIP_LABEL_WARD, "Frost");
        add(TranslateUtils.SILENT_DAYLIGHT_TOOLTIP_WARD,
                "Raising the blade opens a %s-block frost field · heals you, freezes creatures and sweeps projectiles away");
        add(TranslateUtils.SILENT_DAYLIGHT_TOOLTIP_DEBUG,
                "Debug · block resolves x%s%% · frontal only %s · use duration %s ticks");

        // 血肉庭园维度 (hall:heall)
        // 地形复用现有王庭方块，因此这里只有通道方块的译名
        add(RegisterBlock.FLESH_RIFT.get(), "Flesh Rift");
        // Death core: the first block that renders a mask shader layer via a BER
        add(RegisterBlock.DEATH_CORE.get(), "Death Core");
        add("dimension." + HallMod.MODID + ".heall", "Carrion Marrow");
        add("biome." + HallMod.MODID + ".flesh_marrow", "Carrion Marrow");
        add("biome." + HallMod.MODID + ".hall_ocean", "Hall Ocean");
        add(RegisterBlock.FLESH_RIFT.get().getDescriptionId() + ".no_dimension", "The other end of the rift has not yet formed...");

        // ---- Magic attributes (see RegisterAttributes) ----
        // ---- Magic: school names + item tooltips (see MagicType / MagicTooltips) ----
        add("magic_type." + HallMod.MODID + ".water", "Water");
        add("magic_type." + HallMod.MODID + ".fire", "Fire");
        add("magic_type." + HallMod.MODID + ".death", "Death");
        add("magic_type." + HallMod.MODID + ".nature", "Nature");
        add("magic_type." + HallMod.MODID + ".light", "Light");
        add("magic_type." + HallMod.MODID + ".void", "Void");
        add("magic_type." + HallMod.MODID + ".mysterious", "Mysterious");
        add("tooltip." + HallMod.MODID + ".magic.type", "Spell Type: %s");
        add("tooltip." + HallMod.MODID + ".magic.cooldown", "Cooldown: %s s");
        add("tooltip." + HallMod.MODID + ".magic.cooldown.none", "Cooldown: none");
        add("tooltip." + HallMod.MODID + ".magic.mana", "Mana Cost: %s");
        add("tooltip." + HallMod.MODID + ".magic.mana.none", "Mana Cost: none");
        add("tooltip." + HallMod.MODID + ".magic.keep_cost", "Drains: %s mana/s");
        add("tooltip." + HallMod.MODID + ".magic.charge", "Charge Time: %s s");
        add("tooltip." + HallMod.MODID + ".magic.shift_hint", "Hold %s for more info");
        add("tooltip." + HallMod.MODID + ".magic.shift_key", "Shift");
        // Armor: purple intro; *keyword* spans in the Shift details render gold
        add("item." + HallMod.MODID + ".armor.crude_living.desc", "The workmanship is not exactly fine");
        add("item." + HallMod.MODID + ".armor.crude_living.detail.1", "While not at full health, spend *food* to restore *health*");
        add("item." + HallMod.MODID + ".armor.crude_living.detail.2", "Restored *health* percentage equals the *food* percentage spent");
        add("item." + HallMod.MODID + ".armor.crude_living.detail.3", "*Saturation* heals more effectively");
        add("item." + HallMod.MODID + ".armor.crude_living.detail.4", "Kills restore *food* and *health*");
        add("item." + HallMod.MODID + ".armor.dreamlike.desc", "Fades away like a dream");
        add("item." + HallMod.MODID + ".armor.dreamlike.detail.1", "Based on *Luck*, you may dodge when hurt");
        add("item." + HallMod.MODID + ".armor.dreamlike.detail.2", "Dodge chance is *3%* x current *Luck*");
        add("item." + HallMod.MODID + ".armor.dreamlike.dodge", "Current dodge: %s");

        // Keys must match the strings hard-coded in the RangedAttribute constructors exactly.
        add("attribute.name." + HallMod.MODID + ".max_mana", "Max Mana");        add("attribute.name." + HallMod.MODID + ".mana_regeneration", "Mana Regeneration");
        add("attribute.name." + HallMod.MODID + ".mana_restore", "Mana Restored");
        add("attribute.name." + HallMod.MODID + ".spell_power", "Spell Power");
        add("attribute.name." + HallMod.MODID + ".magic_slots", "Magic Slots");
        add("attribute.name." + HallMod.MODID + ".cooldown_reduction", "Cooldown Reduction");
        add("attribute.name." + HallMod.MODID + ".life_steal", "Life Steal");
        // Per-school spell power: ADDS to the general spell power (default 0).
        // Keys must match RegisterAttributes.spellPowerOf(String) exactly.
        add("attribute.name." + HallMod.MODID + ".spell_power_water", "Water Spell Power");
        add("attribute.name." + HallMod.MODID + ".spell_power_fire", "Fire Spell Power");
        add("attribute.name." + HallMod.MODID + ".spell_power_death", "Death Spell Power");
        add("attribute.name." + HallMod.MODID + ".spell_power_nature", "Nature Spell Power");
        add("attribute.name." + HallMod.MODID + ".spell_power_light", "Light Spell Power");
        add("attribute.name." + HallMod.MODID + ".spell_power_void", "Void Spell Power");
        add("attribute.name." + HallMod.MODID + ".spell_power_mysterious", "Mysterious Spell Power");

        // ---- Magic system · items ----
        // Mana plates: one per school.
        add(RegisterItem.DEATH_MANA_PLATE.get(), "Death Mana Plate");
        add(RegisterItem.SOURCE_MANA_PLATE.get(), "Source Mana Plate");
        add(RegisterItem.FIRE_MANA_PLATE.get(), "Fire Mana Plate");
        add(RegisterItem.LIGHT_MANA_PLATE.get(), "Light Mana Plate");
        add(RegisterItem.NATURE_MANA_PLATE.get(), "Nature Mana Plate");
        add(RegisterItem.VOID_MANA_PLATE.get(), "Void Mana Plate");
        add(RegisterItem.WATER_MANA_PLATE.get(), "Water Mana Plate");
        add(RegisterItem.MYSTERIOUS_MANA_PLATE.get(), "Mysterious Mana Plate");
        add(RegisterItem.MAGIC_CATA.get(), "Magic Catalyst");
        add(RegisterItem.VOID_RUNE.get(), "Void Rune");
        add(RegisterItem.MANA_BOTTLE.get(), "Mana Bottle");
        add(RegisterItem.LIGHT_MANA_BOTTLE.get(), "Mana Bottle [Light]");
        add(RegisterItem.FIRE_MANA_BOTTLE.get(), "Mana Bottle [Fire]");
        add(RegisterItem.WATER_MANA_BOTTLE.get(), "Mana Bottle [Water]");
        add(RegisterItem.NATURE_MANA_BOTTLE.get(), "Mana Bottle [Nature]");
        add(RegisterItem.VOID_MANA_BOTTLE.get(), "Mana Bottle [Void]");
        add(RegisterItem.DEATH_MANA_BOTTLE.get(), "Mana Bottle [Death]");
        add(RegisterItem.MYSTERIOUS_MANA_BOTTLE.get(), "Mana Bottle [Mysterious]");
        add(RegisterItem.SOURCE_CHARGE_SAND.get(), "Source Charge Sand");
        add(RegisterItem.CHIP_NULL.get(), "Blank Chip");
        add(RegisterItem.CHIP_ENHANCED.get(), "Enhanced Chip");
        add(RegisterItem.CHIP_SCAN.get(), "Scanning Chip");
        add(RegisterItem.CHIP_EXTRACT.get(), "Extraction Chip");
        add(RegisterItem.INDEX_QUERY_ARRAY.get(), "Index Query Array");
        add(RegisterBlock.GROUNDING_STAKE.get(), "Grounding Stake");
        add(RegisterBlock.SOURCE_WIRE.get(), "Source Wire");
        add(RegisterBlock.SOURCE_FILTER.get(), "Source Charge Filter");
        add(RegisterBlock.SOURCE_COLLECTOR.get(), "Charge Collector");
        add(RegisterBlock.POTENTIAL_CRAFTING_TABLE.get(), "Arcane Instrument Altar");
        add("block.rotten_ruins.potential_crafting_table.hint",
                "15 slots around one central output slot. Press Craft to validate ingredients; ingredients are not refunded once crafting starts.");
        add("block.rotten_ruins.potential_crafting_table.hint_power",
                "Needs potential from a source wire circuit (high-potential zone to grounding stake). More potential = faster, down to half the time.");
        add("gui.rotten_ruins.potential_crafting.power", "Potential %s / %s");
        add("gui.rotten_ruins.potential_crafting.remaining", "%s s left");
        add("gui.rotten_ruins.potential_crafting.needs_power", "Requires potential");
        add("gui.rotten_ruins.potential_crafting.idle", "Place ingredients to begin");
        add("gui.rotten_ruins.potential_crafting.no_recipe", "No matching recipe");
        add("gui.rotten_ruins.potential_crafting.time", "%s s");
        add("gui.rotten_ruins.potential_crafting.missing", "Missing ingredients in your inventory");
        add(RegisterBlock.ANALYZER.get(), "Analyzer");
        add("gui.rotten_ruins.source.reference", "Bands");
        add("gui.rotten_ruins.source.mode.0", "Manual");
        add("gui.rotten_ruins.source.mode.1", "Quick tune");
        add("gui.rotten_ruins.source.mode.2", "Band table");
        add("gui.rotten_ruins.source.fine_tune", "Fine tune");
        add("gui.rotten_ruins.source.preset_hint", "Tune to %s: fc %s / B %s / G %s / φ %s. A powered source circuit is still required.");
        add("gui.rotten_ruins.source.param.0.short", "Frequency fc");
        add("gui.rotten_ruins.source.param.1.short", "Bandwidth B");
        add("gui.rotten_ruins.source.param.2.short", "Gain G");
        add("gui.rotten_ruins.source.param.3.short", "Phase φ");
        add("gui.rotten_ruins.source.ports_hint", "Blue IN, orange OUT. Sneak-use with an empty hand to rotate.");
        add("gui.rotten_ruins.source.reference_hint", "Inclusive windows; 0.1 steps; blue IN, orange OUT");
        add("gui.rotten_ruins.source.spectrum", "FIELD OSCILLOSCOPE");
        add("gui.rotten_ruins.source.unmatched", "No matching element window");
        add("gui.rotten_ruins.source.tuned", "Element: %s");
        add("gui.rotten_ruins.source.power", "Power %s/15");
        add("gui.rotten_ruins.source.input_bottle", "Empty");
        add("gui.rotten_ruins.source.output_bottle", "Filled");
        add("gui.rotten_ruins.source.no_power", "No powered circuit");
        add("gui.rotten_ruins.source.no_filter", "No upstream filter");
        add("gui.rotten_ruins.source.invalid_band", "Outside element window");
        add("gui.rotten_ruins.source.conflict", "Upstream filter conflict");
        add("gui.rotten_ruins.source.output_full", "Clear the output slot");
        add("gui.rotten_ruins.source.charging", "Charging bottle");
        add("gui.rotten_ruins.source.insert_bottle", "Insert a blank mana bottle");
        add("gui.rotten_ruins.source.param.0", "Center frequency fc: %s");
        add("gui.rotten_ruins.source.param.1", "Bandwidth B: %s");
        add("gui.rotten_ruins.source.param.2", "Gain G: %s");
        add("gui.rotten_ruins.source.param.3", "Phase φ: %s");
        add("gui.rotten_ruins.source.param.0.hint", "Main frequency of potential discharge. Range 0–10, step 0.1.");
        add("gui.rotten_ruins.source.param.1.hint", "Passband width and coherence. Range 0–10, step 0.1.");
        add("gui.rotten_ruins.source.param.2.hint", "Output amplitude and conversion strength. Range 0–10; higher valid gain charges faster.");
        add("gui.rotten_ruins.source.param.3.hint", "Field polarity: positive (+) or inverted (−). Void requires inversion.");
        add("gui.rotten_ruins.source.element.light", "Light");
        add("gui.rotten_ruins.source.element.fire", "Fire");
        add("gui.rotten_ruins.source.element.water", "Water");
        add("gui.rotten_ruins.source.element.nature", "Nature");
        add("gui.rotten_ruins.source.element.death", "Death");
        add("gui.rotten_ruins.source.element.void", "Void");
        add("gui.rotten_ruins.source.element.mysterious", "Mysterious");
        add(RegisterItem.WAND.get(), "Empty Wand");
        add(RegisterItem.WAND_NATURE.get(), "Nature Wand");
        add(RegisterItem.WAND_FIRE.get(), "Fire Wand");
        add(RegisterItem.WAND_DEATH.get(), "Death Wand");
        add(RegisterItem.WAND_LIGHT.get(), "Light Wand");
        add(RegisterItem.WAND_VOID.get(), "Void Wand");
        add(RegisterItem.WAND_WATER.get(), "Water Wand");
        add(RegisterItem.WAND_MYSTERIOUS.get(), "Mysterious Wand");
        add(RegisterItem.WAND_COMMON.get(), "Common Spell Wand");
        add("enchantment.rotten_ruins.mana_efficiency", "Mana Efficiency");
        add("tooltip.rotten_ruins.wand_mana", "Wand Mana: %s / %s");
        // Spells (upstream 1.20.1forge "magic update")
        add(RegisterItem.FIRE_BALL.get(), "Fireball");
        add(RegisterItem.SPEAR_OF_JUDGMENT.get(), "Spear of Judgment");
        add(RegisterItem.SUPPRESSION_FIELD.get(), "Suppression Field");
        add(RegisterItem.TIDAL_PULSE.get(), "Tidal Pulse");
        add(RegisterItem.BRIAR_SNARE.get(), "Briar Snare");
        add(RegisterItem.PURIFYING_LIGHT.get(), "Purifying Light");
        add(RegisterItem.ARCANE_STEP.get(), "Arcane Step");
        add(RegisterItem.SPRINT.get(), "Sprint");
        add(RegisterItem.OLYMPIAD_CUBE.get(), "Olympiad Cube");
        add("item.rotten_ruins.tidal_pulse.desc", "Pushes creatures back; extinguishes you and grants fire and water protection");
        add("item.rotten_ruins.briar_snare.desc", "Entangles creatures near your crosshair with weakness and poison");
        add("item.rotten_ruins.purifying_light.desc", "Heals, cleanses and shields allies; harms hostiles, especially undead");
        add("item.rotten_ruins.arcane_step.desc", "Blink to solid ground near your crosshair and gain a short speed boost");
        add("item.rotten_ruins.sprint.desc", "Dashes along your view direction in a burst of sparks");
        add("item.rotten_ruins.fire_ball.desc", "Hurls a fireball that explodes on contact");
        add("item.rotten_ruins.olympiad_cube.desc", "Hurls an arcane solid; every cube takes a different form");
        add("item.rotten_ruins.soul_drink.desc", "Hold to drain life from nearby creatures and heal yourself; release to fling a skull");
        add("item.rotten_ruins.spear_of_judgment.desc", "When fully charged, spears descend from behind and above you, piercing blocks and creatures");
        add("item.rotten_ruins.suppression_field.desc", "Hold to crush the space around you, damaging and slamming airborne targets down");
        // Spells added in 1.0.0beta13
        add(RegisterItem.SHIELD_WARD.get(), "Shield Ward");
        add(RegisterItem.BARK_ARMOR.get(), "Bark Armor");
        add(RegisterItem.FREEZING_RAIN.get(), "Freezing Rain");
        add(RegisterItem.FLAME_SLASH.get(), "Flame Cleave");
        add(RegisterItem.HOLY_WINGS.get(), "Holy Wings");
        add(RegisterItem.BLACK_HOLE.get(), "Black Hole");
        add(RegisterItem.STORM_SURGE.get(), "Storm Surge");
        add("item.rotten_ruins.storm_surge.desc",
                "Hurl a weightless banishment pod; it bursts into a 3x3 vortex after 10 blocks, slowing and wounding whatever it passes");
        add("item.rotten_ruins.storm_surge.detail.1", "So you are top tier too?");
        // Grave Warbler: a skeletal songbird that spits acid bolts
        add("entity.rotten_ruins.grave_warbler", "Grave Warbler");
        add("entity.rotten_ruins.acid_bolt", "Acid Bolt");
        add("item.rotten_ruins.grave_warbler_spawn_egg", "Grave Warbler Spawn Egg");
        add("item.rotten_ruins.hearthstone_spawn_egg", "Hearthstone Spawn Egg");
        // Null: stands still, silent, shows up on screen as a black rectangle
        add("entity.rotten_ruins.null", "Null");
        add("item.rotten_ruins.null_spawn_egg", "Null Spawn Egg");
        add("block.rotten_ruins.cold_anomaly_crystal", "Cold Unstable Crystal Ore");
        add("block.rotten_ruins.heat_anomaly_crystal", "Heat Unstable Crystal Ore");
        add("block.rotten_ruins.acid_anomaly_crystal", "Acid Unstable Crystal Ore");
        add("item.rotten_ruins.cold_unstable_crystal", "Cold Unstable Solid Crystal");
        add("item.rotten_ruins.heat_unstable_crystal", "Heat Unstable Solid Crystal");
        add("item.rotten_ruins.acid_unstable_crystal", "Acid Unstable Solid Crystal");
        // Corrupted ore vein (the Hall): these eight names were only ever written straight into
        // the generated lang json, so re-running datagen wiped them. They live here now, all
        // wearing the same corruption section-code markup as the Infected Ender Pearl
        // (hall_ender_pear) — §[rrs:glitch:amp=2.0]…§[/], same amp.
        add("block.rotten_ruins.corrupted_coal_ore", "§[rrs:glitch:amp=2.0]Corrupted Coal Ore§[/]");
        add("block.rotten_ruins.corrupted_iron_ore", "§[rrs:glitch:amp=2.0]Corrupted Iron Ore§[/]");
        add("block.rotten_ruins.corrupted_copper_ore", "§[rrs:glitch:amp=2.0]Corrupted Copper Ore§[/]");
        add("block.rotten_ruins.corrupted_gold_ore", "§[rrs:glitch:amp=2.0]Corrupted Gold Ore§[/]");
        add("block.rotten_ruins.corrupted_emerald_ore", "§[rrs:glitch:amp=2.0]Corrupted Emerald Ore§[/]");
        add("block.rotten_ruins.corrupted_lapis_ore", "§[rrs:glitch:amp=2.0]Corrupted Lapis Ore§[/]");
        add("block.rotten_ruins.collapse_diamond_ore", "§[rrs:glitch:amp=2.0]Collapse Diamond Ore§[/]");
        add("block.rotten_ruins.compiled_dust_ore", "§[rrs:glitch:amp=2.0]Compiled Dust Ore§[/]");
        // The same vein's eleven products: also json-only before, same corruption markup, so the
        // whole chain (ore -> raw/gem -> ingot) reads as one family.
        add("item.rotten_ruins.corrupted_coal", "§[rrs:glitch:amp=2.0]Corrupted Coal§[/]");
        add("item.rotten_ruins.corrupted_raw_iron", "§[rrs:glitch:amp=2.0]Corrupted Raw Iron§[/]");
        add("item.rotten_ruins.corrupted_raw_copper", "§[rrs:glitch:amp=2.0]Corrupted Raw Copper§[/]");
        add("item.rotten_ruins.corrupted_raw_gold", "§[rrs:glitch:amp=2.0]Corrupted Raw Gold§[/]");
        add("item.rotten_ruins.corrupted_emerald", "§[rrs:glitch:amp=2.0]Corrupted Emerald§[/]");
        add("item.rotten_ruins.corrupted_lapis", "§[rrs:glitch:amp=2.0]Corrupted Lapis§[/]");
        add("item.rotten_ruins.collapse_diamond", "§[rrs:glitch:amp=2.0]Collapse Diamond§[/]");
        add("item.rotten_ruins.compiled_redstone_dust", "§[rrs:glitch:amp=2.0]Compiled Redstone Dust§[/]");
        add("item.rotten_ruins.corrupted_iron_ingot", "§[rrs:glitch:amp=2.0]Corrupted Iron Ingot§[/]");
        add("item.rotten_ruins.corrupted_copper_ingot", "§[rrs:glitch:amp=2.0]Corrupted Copper Ingot§[/]");
        add("item.rotten_ruins.corrupted_gold_ingot", "§[rrs:glitch:amp=2.0]Corrupted Gold Ingot§[/]");
        add(RegisterItem.VOID_ESSENCE.get(), "Void Essence");
        add(RegisterItem.RAMPART_SHIELD_SHARD.get(), "Wall Shield Shard");
        add(RegisterItem.KNOWLEDGE_MORTAL.get(), "§[rrs:grad:#F5E05A:#3FBF5F:speed=0.4]Mortal Knowledge§[/]");
        add(RegisterItem.KNOWLEDGE_INFERNAL.get(), "§[rrs:grad:#FF5A3C:#861414:speed=0.4]Infernal Knowledge§[/]");
        add(RegisterItem.KNOWLEDGE_END.get(), "§[rrs:grad:#B26BFF:#341040:speed=0.4]Final Knowledge§[/]");
        add(RegisterItem.COURT_CRYSTAL_RING.get(), "Court Crystal Ring");
        add(RegisterItem.CRUDE_LIVING_HELMET.get(), "Crude Living Helmet");
        add(RegisterItem.CRUDE_LIVING_CHESTPLATE.get(), "Crude Living Chestplate");
        add(RegisterItem.CRUDE_LIVING_LEGGINGS.get(), "Crude Living Leggings");
        add(RegisterItem.CRUDE_LIVING_BOOTS.get(), "Crude Living Boots");
        add(RegisterItem.DREAMLIKE_HELMET.get(), "Dreamlike Helmet");
        add(RegisterItem.DREAMLIKE_CHESTPLATE.get(), "Dreamlike Chestplate");
        add(RegisterItem.DREAMLIKE_LEGGINGS.get(), "Dreamlike Leggings");
        add(RegisterItem.DREAMLIKE_BOOTS.get(), "Dreamlike Boots");
        add(RegisterItem.INSCRIBED_BELL.get(), "Inscribed Bell");
        add("tooltip.rotten_ruins.inscribed_bell.cooldown", "Cooldown Reduction %s");
        add("item.rotten_ruins.inscribed_bell.desc", "Cherish the beauty of this moment...");
        add(RegisterItem.CHARGE_GATHERING_NECKLACE.get(), "Charge Gathering Necklace");
        add("tooltip.rotten_ruins.charge_gathering_necklace.mana_recovery", "Mana Recovery Speed %s");
        add("item.rotten_ruins.charge_gathering_necklace.desc", "Gathers drifting mana back, thread by thread.");
        add("item.rotten_ruins.shield_ward.desc", "Raise a shield that absorbs a few hits before shattering");
        add("item.rotten_ruins.bark_armor.desc", "Wear bark armor: immune to all but lightning and fire, yet weak to fire");
        add("item.rotten_ruins.freezing_rain.desc", "Hold to summon freezing rain, chilling and slowing targets in range");
        add("item.rotten_ruins.flame_slash.desc", "Sweep out red sword waves while holding a blade, a few swings per cast");
        add("item.rotten_ruins.holy_wings.desc", "Grow holy wings: glide in the air, double-tap jump to dash");
        add("item.rotten_ruins.black_hole.desc", "Tear a black hole ahead of you and drag everything toward it");
        // Detail lines for the Shift fold (item.<id>.detail.1..N, contiguous from 1)
        add("item.rotten_ruins.briar_snare.detail.1", "Blue silver cage!");
        add("item.rotten_ruins.briar_snare.detail.2", "You already have a way to die");
        add("item.rotten_ruins.suppression_field.detail.1", "Mamba out");
        add("item.rotten_ruins.fire_ball.detail.1", "Blazing sun! Tear the sky!");
        add("item.rotten_ruins.sprint.detail.1", "Mourn the crystal of my charge");
        add("item.rotten_ruins.tidal_pulse.detail.1", "Splash splash");
        add("item.rotten_ruins.purifying_light.detail.1", "Hikari yo!");
        add("item.rotten_ruins.arcane_step.detail.1", "Blink! Young people don't play fair");
        add("item.rotten_ruins.soul_drink.detail.1", "Nom nom nom");
        add("item.rotten_ruins.olympiad_cube.detail.1", "It's magic. I added magic.");
        add("item.rotten_ruins.shield_ward.detail.1", "Steady your breath. Get ready.");
        add("item.rotten_ruins.bark_armor.detail.1", "The bark fungus has no rival! Ugh, so hot!");
        add("item.rotten_ruins.freezing_rain.detail.1", "Brrr. Cold. Cold. Cold.");
        add("item.rotten_ruins.flame_slash.detail.1", "Fight for all that is beautiful in the world!");
        add("item.rotten_ruins.holy_wings.detail.1", "Yes, we can fly~");
        add("item.rotten_ruins.black_hole.detail.1", "Witness the stars being crushed");
        // Detail lines for the Shift fold are authored separately: item.<id>.detail.1..N, contiguous from 1.
        // Death Star: nether star + wither roses
        add(RegisterItem.DEATH_STAR.get(), "Death Star");

        // ---- Spell constellation GUI / key bind ----
        add("key.categories." + HallMod.MODID, "Rotten Ruins");
        add("key." + HallMod.MODID + ".open_magic", "Open Spell Constellation");
        add("rotten_ruins.gui.magic.title", "Spell Constellation");
        add("rotten_ruins.gui.magic.inventory", "Spells in Inventory");
        add("rotten_ruins.gui.magic.empty", "No spells");
        add("rotten_ruins.gui.magic.hint", "Drag a spell into a slot · Click a slot to select");
        add("rotten_ruins.gui.magic.slots", "Slots %s / %s");
        add("rotten_ruins.gui.magic.kind.active", "Active spell");
        add("rotten_ruins.gui.magic.kind.passive", "Passive spell");
        add("rotten_ruins.gui.magic.mana", "Mana %s");
        add("rotten_ruins.gui.magic.cooldown", "Cooldown %ss");
        add("rotten_ruins.gui.magic.charge", "Charge %ss");
        // ---- Spell wheel HUD / loadout ----
        add("key." + HallMod.MODID + ".cast_wheel", "Open/Close Spell Wheel");
        add("key." + HallMod.MODID + ".open_loadout", "Spell Loadout");
        add("rotten_ruins.gui.wheel.title", "Spell Wheel");
        add("rotten_ruins.gui.wheel.loadout.title", "Spell Loadout");
        add("rotten_ruins.wheel.hint.hold_staff", "Hold a staff to cast from the wheel");
        add("rotten_ruins.wheel.hint.no_spells",
                "No active spells on wheel I - press V to configure");
        add("rotten_ruins.wheel.begin.sustaining", "SUSTAINING - RMB / R to end");
        add("rotten_ruins.wheel.result.success", "Cast");
        add("rotten_ruins.wheel.result.invalid_staff", "Hold a staff");
        add("rotten_ruins.wheel.result.no_spell", "No spell selected - cast failed");
        add("rotten_ruins.wheel.result.passive_spell", "Passive spells cannot be cast");
        add("rotten_ruins.wheel.result.on_cooldown", "On cooldown");
        add("rotten_ruins.wheel.result.not_enough_mana", "Not enough mana - cast failed");
        add("rotten_ruins.wheel.result.not_charged", "Not charged");
        add("rotten_ruins.wheel.result.no_target", "No target");
        add("rotten_ruins.wheel.result.cancelled", "Cancelled");
        add("rotten_ruins.wheel.result.rejected", "Rejected");
        add("rotten_ruins.wheel.result.invalid_slot", "Invalid socket");
        add("rotten_ruins.wheel.result.not_active", "No wheel session");
        // 轮盘 HUD / 装载界面（datagen 生成 en_us/zh_cn；代码里全部走 WheelI18n.tr）
        add("rotten_ruins.wheel.title", "ARCANE WHEEL");
        add("rotten_ruins.wheel.subtitle", "%s: OPEN/CLOSE  |  CLICK A SIGIL TO CAST");
        add("rotten_ruins.wheel.active_sigils", "ACTIVE SIGILS  %s / %s");
        add("rotten_ruins.wheel.mana", "MANA  %s / %s");
        add("rotten_ruins.wand_hud.player_mana", "PLAYER MANA  %s / %s");
        add("rotten_ruins.wand_hud.element_mana", "WAND %s  %s / %s");
        add("rotten_ruins.wand_hud.common", "COMMON");
        add("rotten_ruins.wand_hud.no_reserve", "NO WAND RESERVE");
        add("rotten_ruins.wand_hud.skill", "SELECTED  %s");
        add("rotten_ruins.wand_hud.no_skill", "NONE");
        add("rotten_ruins.wand_hud.picker_hint", "LMB prepare spell · RMB / click outside to close");
        add("rotten_ruins.wand_hud.picker_select", "PREPARE: %s");
        add("rotten_ruins.wand_hud.picker_empty", "No other spells loaded on this page");
        add("rotten_ruins.wand_hud.chat_hint", "RMB icon: spells · Wheel scale · Drag move");
        add("rotten_ruins.wand_hud.hide", "HIDE WAND HUD");
        add("rotten_ruins.wand_hud.show", "SHOW WAND HUD");
        add("rotten_ruins.wheel.release_to_cast", "CLICK A SIGIL TO CAST");
        add("rotten_ruins.wheel.rmb_cancel", "RMB  CLOSE");
        add("rotten_ruins.wheel.page", "WHEEL  %s");
        add("rotten_ruins.wheel.ready", "READY");
        add("rotten_ruins.wheel.maintain", "SUSTAINING %s s");
        add("rotten_ruins.wheel.maintain_end", "RMB / R TO END");
        add("rotten_ruins.wheel.center.wheel", "WHEEL");
        add("rotten_ruins.wheel.center.aim", "AIM A SIGIL");
        add("rotten_ruins.wheel.center.no_active", "NO ACTIVE SIGILS");
        add("rotten_ruins.wheel.center.sockets", "8 SOCKETS");
        add("rotten_ruins.wheel.center.release_hint", "click to cast");
        add("rotten_ruins.wheel.center.bind_hint", "bind active spells in the loadout");
        add("rotten_ruins.wheel.center.drag_hint", "drag spells onto sockets");
        add("rotten_ruins.wheel.center.cooldown", "COOLDOWN %s");
        add("rotten_ruins.wheel.center.not_enough_mana", "NOT ENOUGH MANA");
        add("rotten_ruins.wheel.center.charging", "CHARGING %s s");
        add("rotten_ruins.wheel.center.ready", "READY  |  %s MANA");
        add("rotten_ruins.wheel.center.selected", "SELECTED");
        add("rotten_ruins.wheel.school.water", "WATER");
        add("rotten_ruins.wheel.school.fire", "FIRE");
        add("rotten_ruins.wheel.school.death", "DEATH");
        add("rotten_ruins.wheel.school.nature", "NATURE");
        add("rotten_ruins.wheel.school.light", "LIGHT");
        add("rotten_ruins.wheel.school.void", "VOID");
        add("rotten_ruins.wheel.school.mysterious", "MYSTERIOUS");
        add("rotten_ruins.wheel.using.instant", "INSTANT");
        add("rotten_ruins.wheel.using.charge", "CHARGE");
        add("rotten_ruins.wheel.using.channel", "CHANNEL");
        add("rotten_ruins.wheel.loadout.subtitle", "WHEEL CONFIGURATION  -  PAGE %s");
        add("rotten_ruins.wheel.loadout.close", "ESC  CLOSE");
        add("rotten_ruins.wheel.loadout.preview", "WHEEL PREVIEW");
        add("rotten_ruins.wheel.loadout.preview_summary",
                "WHEEL %s  |  %s / %s SOCKETS");
        add("rotten_ruins.wheel.loadout.drag_hint", "Drag a spell onto a socket");
        add("rotten_ruins.wheel.loadout.unbind_hint", "Right-click a socket to unbind");
        add("rotten_ruins.wheel.loadout.save_hint", "Changes apply when you press SAVE");
        add("rotten_ruins.wheel.loadout.codex", "SPELL CODEX");
        add("rotten_ruins.wheel.loadout.count_active", "%s ACTIVE");
        add("rotten_ruins.wheel.loadout.count_passive", "%s PASSIVE");
        add("rotten_ruins.wheel.loadout.tab.active", "ACTIVE");
        add("rotten_ruins.wheel.loadout.tab.passive", "PASSIVE");
        add("rotten_ruins.wheel.loadout.no_active", "NO ACTIVE SPELLS");
        add("rotten_ruins.wheel.loadout.no_passive", "NO PASSIVE SPELLS");
        add("rotten_ruins.wheel.loadout.passive_hint", "Passives appear here once learned");
        add("rotten_ruins.wheel.loadout.equip_hint", "Equip spells in the magic constellation");
        add("rotten_ruins.wheel.loadout.footer_readonly", "READ ONLY");
        add("rotten_ruins.wheel.loadout.footer_active", "ACTIVE SPELLS");
        add("rotten_ruins.wheel.loadout.total", "%s TOTAL");
        add("rotten_ruins.wheel.loadout.scroll", "%s-%s / %s  -  SCROLL");
        add("rotten_ruins.wheel.loadout.slot_badge", "SLOT %s");
        add("rotten_ruins.wheel.loadout.passive_always", "PASSIVE  -  ALWAYS ON");
        add("rotten_ruins.wheel.loadout.card_sub", "%s   %s MANA   %s");
        add("rotten_ruins.wheel.loadout.details", "DETAILS");
        add("rotten_ruins.wheel.loadout.type", "TYPE");
        add("rotten_ruins.wheel.loadout.mana", "MANA");
        add("rotten_ruins.wheel.loadout.cooldown", "COOLDOWN");
        add("rotten_ruins.wheel.loadout.charge", "CHARGE");
        add("rotten_ruins.wheel.loadout.sustain", "SUSTAIN");
        add("rotten_ruins.wheel.loadout.assigned", "ASSIGNED");
        add("rotten_ruins.wheel.loadout.always_on", "ALWAYS ON");
        add("rotten_ruins.wheel.loadout.not_assigned", "NOT ASSIGNED");
        add("rotten_ruins.wheel.loadout.assigned_at", "WHEEL %s - SLOT %s");
        add("rotten_ruins.wheel.loadout.description", "DESCRIPTION");
        add("rotten_ruins.wheel.loadout.passive_warn1", "PASSIVE SPELLS CANNOT");
        add("rotten_ruins.wheel.loadout.passive_warn2", "BE PLACED ON THE WHEEL");
        add("rotten_ruins.wheel.loadout.passive_lore",
                "Passive spells are always active while equipped and can never be placed on the wheel.");
        add("rotten_ruins.wheel.loadout.desc.instant",
                "Releases the instant it is cast: no wind-up, the effect lands immediately.");
        add("rotten_ruins.wheel.loadout.desc.charge",
                "Hold to charge, then release. A longer charge means a stronger cast; releasing too early can fail.");
        add("rotten_ruins.wheel.loadout.desc.keep",
                "Starts on dwell and keeps running while held, draining mana over time. Release to end it.");
        add("rotten_ruins.wheel.loadout.socket", "SOCKET %s");
        add("rotten_ruins.wheel.loadout.empty_socket", "EMPTY SOCKET");
        add("rotten_ruins.wheel.loadout.drag_here", "Drag a spell here");
        add("rotten_ruins.wheel.loadout.no_selection", "NO SPELL SELECTED");
        add("rotten_ruins.wheel.loadout.click_hint", "Click a spell or a socket");
        add("rotten_ruins.wheel.loadout.wheel_page", "WHEEL PAGE");
        add("rotten_ruins.wheel.loadout.button.clear", "CLEAR SLOT");
        add("rotten_ruins.wheel.loadout.button.autofill", "AUTO FILL");
        add("rotten_ruins.wheel.loadout.button.save", "SAVE");
        add("rotten_ruins.wheel.loadout.hint",
                "Drag a spell onto a socket   |   RMB unbinds   |   SAVE applies to WHEEL %s");
        add("rotten_ruins.wheel.loadout.hint_short",
                "Drag to bind   |   RMB unbind   |   SAVE applies to this page");
        add("rotten_ruins.wheel.loadout.hint_tiny", "Drag to bind   |   SAVE applies");
        add("rotten_ruins.wheel.loadout.per_second", "%s / s");
        add("rotten_ruins.wheel.loadout.bind_to_slot", "BIND TO SLOT %s");
        add("rotten_ruins.wheel.loadout.release_on_socket", "RELEASE ON A SOCKET");
        // ---- Section-code text effects · preview screen / command ----
        add("rotten_ruins.gui.textfx.title", "§[rrs:grad:#6FBF4A:#8B1E2D]Section-Code Text Effects§[/]");
        add("rotten_ruins.gui.textfx.hint", "Each row animates live; press ESC to close; type /rrsfx for more");
        add("rotten_ruins.command.rrsfx.enabled", "§aText effects: ON");
        add("rotten_ruins.command.rrsfx.disabled", "§cText effects: OFF");
        add("rotten_ruins.gui.markdown.title", "Document Reader");
        add("rotten_ruins.gui.markdown.missing", "Document %s was not found");
        add("rotten_ruins.gui.markdown.unreadable", "Could not read document %s");
        add("rotten_ruins.gui.markdown.invalid", "Invalid document ID %s");

        // ---- Sound subtitles (see SoundData) ----
        add("subtitles." + HallMod.MODID + ".black_flash", "Black Flash erupts");
        // White Nova detonation (collapse skill), played by CollapseEntity on SPAWN -> MAINTAIN.
        add("subtitles." + HallMod.MODID + ".collapse_burst", "Collapse detonates");
        // Body-explosion sound: same subtitle text as corruption's rip_body, hall namespace.
        add("subtitles." + HallMod.MODID + ".rip_body", "Body rips apart");

        // ====================================================================
        // ---- Simplified corruption content (migrated from the corruption mod) ----
        // Blocks / items / entities / effects are referenced through their registry
        // objects (CorruptionBlocks / CorruptionItems / CorruptionEntityTypes /
        // CorruptionEffects); keys are derived from registry ids, so a rename is a
        // compile error instead of a silently-missing translation.
        // ====================================================================

        // ---- A. Blocks: block.rotten_ruins.<id> (21) ----
        add(CorruptionBlocks.SPREAD_DIRT.get(), "Corrupted Dirt");
        add(CorruptionBlocks.SPREAD_STONE.get(), "Corrupted Stone");
        add(CorruptionBlocks.INFECTION_COBBLESTONE_BLOCK.get(), "Corrupted Cobblestone");
        add(CorruptionBlocks.SPREAD_INFECTION_LEAVES.get(), "Corrupted Leaves");
        // corruption registers this block as spread_infection_wood but names it in neither lang file
        add(CorruptionBlocks.SPREAD_INFECTION_WOOD.get(), "Corrupted Log");
        add(CorruptionBlocks.CORRUPTION_GRASS.get(), "Corrupted Short Grass");
        add(CorruptionBlocks.CORRUPTION_TRACHEA.get(), "Respiratory Tract");
        add(CorruptionBlocks.CONNECT_BLOCK.get(), "Connective Tissue Block");
        add(CorruptionBlocks.DECIDUAL_TISSUE_BLOCK.get(), "Decidual Tissue Block");
        // corruption has no English name for fleshbed either
        add(CorruptionBlocks.FLESHBED.get(), "Fleshbed");
        add(CorruptionBlocks.DEGENERATE_REMAINS_SMALL.get(), "Small Degenerate Remains");
        add(CorruptionBlocks.DEGENERATE_REMAINS_MEDIUM.get(), "Medium Degenerate Remains");
        add(CorruptionBlocks.DEGENERATE_REMAINS_LARGE.get(), "Large Degenerate Remains");
        add(CorruptionBlocks.HOST_REMAINS_SMALL.get(), "Small Assimilated Remains");
        add(CorruptionBlocks.HOST_REMAINS_MEDIUM.get(), "Medium Assimilated Remains");
        add(CorruptionBlocks.HOST_REMAINS_LARGE.get(), "Large Assimilated Remains");
        add(CorruptionBlocks.REFACTORED_REMAINS_SMALL.get(), "Small Refactored Remains");
        add(CorruptionBlocks.REFACTORED_REMAINS_MEDIUM.get(), "Medium Refactored Remains");
        add(CorruptionBlocks.REFACTORED_REMAINS_LARGE.get(), "Large Refactored Remains");
        add(CorruptionBlocks.VARIABLE_HEIGHT_CROP.get(), "Corrupted Meridian");
        add(CorruptionBlocks.SPIRACLE_BLOCK.get(), "Living Spiracle");

        // ---- B. Items: item.rotten_ruins.<id> (42 = 14 materials + 5 tools + 23 spawn eggs) ----
        // Materials
        add(CorruptionItems.INFECTION_BONE.get(), "Infected Bone");
        add(CorruptionItems.HARD_FRAGMENTS.get(), "Hardened Fragments");
        // corruption has no English name for chitin_polymer either
        add(CorruptionItems.CHITIN_POLYMER.get(), "Chitin Polymer");
        add(CorruptionItems.LIVE_MEAT.get(), "Living Flesh");
        add(CorruptionItems.HOST_MEAT.get(), "Assimilated Flesh");
        add(CorruptionItems.HOST_CARAPACE.get(), "Assimilated Carapace");
        add(CorruptionItems.HOST_TOOTH.get(), "Assimilated Tooth");
        add(CorruptionItems.DEGENERATE_HEART.get(), "Degenerate Heart");
        add(CorruptionItems.LONG_ARM_BEAST_HEAD.get(), "Longibrachiate Head");
        add(CorruptionItems.LONG_ARM_BEAST_TOOTH.get(), "Longibrachiate Tooth");
        add(CorruptionItems.ACID_SAC.get(), "Acid Sac");
        add(CorruptionItems.ACID_BALL.get(), "Acid Ball");
        add(CorruptionItems.SYRINGE.get(), "Syringe");
        add(CorruptionItems.SYRINGE_BLOODY_CONCENTRATE.get(), "Concentrated Blood Syringe");
        // Tools
        add(CorruptionItems.CRUDE_AXE.get(), "Crude Axe");
        add(CorruptionItems.CRUDE_HOE.get(), "Crude Hoe");
        add(CorruptionItems.CRUDE_PICKAXE.get(), "Crude Pickaxe");
        add(CorruptionItems.CRUDE_SHOVEL.get(), "Crude Shovel");
        add(CorruptionItems.CRUDE_SWORD.get(), "Crude Sword");
        // Spawn eggs (key follows the entity id, value is "<entity name> Spawn Egg")
        add(CorruptionItems.CORRUPTION_ZOMBIE_SPAWN_EGG.get(), "Assimilated Zombie Spawn Egg");
        add(CorruptionItems.CORRUPTION_PLAYER_SPAWN_EGG.get(), "Assimilated Player Spawn Egg");
        add(CorruptionItems.CORRUPTION_COW_SPAWN_EGG.get(), "Assimilated Cow Spawn Egg");
        add(CorruptionItems.CORRUPTION_SHEEP_SPAWN_EGG.get(), "Assimilated Sheep Spawn Egg");
        add(CorruptionItems.CORRUPTION_PIG_SPAWN_EGG.get(), "Assimilated Pig Spawn Egg");
        add(CorruptionItems.CORRUPTION_BAT_SPAWN_EGG.get(), "Assimilated Bat Spawn Egg");
        add(CorruptionItems.CORRUPTION_SKELETON_SPAWN_EGG.get(), "Assimilated Skeleton Spawn Egg");
        add(CorruptionItems.CORRUPTION_BONE_RUINS_SPAWN_EGG.get(), "Skeletal Remains Spawn Egg");
        add(CorruptionItems.CORRUPTION_VILLAGER_SPAWN_EGG.get(), "Assimilated Villager Spawn Egg");
        add(CorruptionItems.CORRUPTION_WOLF_SPAWN_EGG.get(), "Assimilated Wolf Spawn Egg");
        add(CorruptionItems.CORRUPTION_CHICKEN_SPAWN_EGG.get(), "Assimilated Chicken Spawn Egg");
        add(CorruptionItems.DEGENERATE_PIG_SPAWN_EGG.get(), "Degenerate Pig Spawn Egg");
        add(CorruptionItems.DEGENERATE_ZOMBIE_SPAWN_EGG.get(), "Degenerate Zombie Spawn Egg");
        add(CorruptionItems.DEGENERATE_VILLAGER_SPAWN_EGG.get(), "Degenerate Villager Spawn Egg");
        add(CorruptionItems.DEGENERATE_COW_SPAWN_EGG.get(), "Degenerate Cow Spawn Egg");
        add(CorruptionItems.GROVELER_SPAWN_EGG.get(), "Crawlfex Spawn Egg");
        add(CorruptionItems.ATTACKER_SPAWN_EGG.get(), "Attacker Spawn Egg");
        add(CorruptionItems.BEARER_SPAWN_EGG.get(), "Gestaltomb Spawn Egg");
        add(CorruptionItems.LONG_ARM_BEAST_SPAWN_EGG.get(), "Longibrachiate Spawn Egg");
        add(CorruptionItems.SHOCKER_SPAWN_EGG.get(), "Shocker Spawn Egg");
        add(CorruptionItems.HUMUS_COLUMN_SPAWN_EGG.get(), "Stage I Humus Column Spawn Egg");
        add(CorruptionItems.SUMMONING_PILLAR_SPAWN_EGG.get(), "Stage I Summoning Pillar Spawn Egg");
        add(CorruptionItems.ORIGINAL_BUG_SPAWN_EGG.get(), "Primordial Worm Spawn Egg");

        // ---- C. Entities: entity.rotten_ruins.<id> (23) ----
        add(CorruptionEntityTypes.CORRUPTION_ZOMBIE.get(), "Assimilated Zombie");
        add(CorruptionEntityTypes.CORRUPTION_PLAYER.get(), "Assimilated Player");
        add(CorruptionEntityTypes.CORRUPTION_COW.get(), "Assimilated Cow");
        add(CorruptionEntityTypes.CORRUPTION_SHEEP.get(), "Assimilated Sheep");
        // corruption has no entity name for the pig/skeleton, only their spawn eggs
        add(CorruptionEntityTypes.CORRUPTION_PIG.get(), "Assimilated Pig");
        add(CorruptionEntityTypes.CORRUPTION_BAT.get(), "Assimilated Bat");
        add(CorruptionEntityTypes.CORRUPTION_SKELETON.get(), "Assimilated Skeleton");
        add(CorruptionEntityTypes.CORRUPTION_BONE_RUINS.get(), "Skeletal Remains");
        add(CorruptionEntityTypes.CORRUPTION_VILLAGER.get(), "Assimilated Villager");
        add(CorruptionEntityTypes.CORRUPTION_WOLF.get(), "Assimilated Wolf");
        add(CorruptionEntityTypes.CORRUPTION_CHICKEN.get(), "Assimilated Chicken");
        add(CorruptionEntityTypes.DEGENERATE_PIG.get(), "Degenerate Pig");
        add(CorruptionEntityTypes.DEGENERATE_ZOMBIE.get(), "Degenerate Zombie");
        add(CorruptionEntityTypes.DEGENERATE_VILLAGER.get(), "Degenerate Villager");
        add(CorruptionEntityTypes.DEGENERATE_COW.get(), "Degenerate Cow");
        add(CorruptionEntityTypes.GROVELER.get(), "Crawlfex");
        add(CorruptionEntityTypes.ATTACKER.get(), "Attacker");
        add(CorruptionEntityTypes.BEARER.get(), "Gestaltomb");
        add(CorruptionEntityTypes.LONG_ARM_BEAST.get(), "Longibrachiate");
        add(CorruptionEntityTypes.SHOCKER.get(), "Shocker");
        add(CorruptionEntityTypes.HUMUS_COLUMN.get(), "Stage I Humus Column");
        add(CorruptionEntityTypes.SUMMONING_PILLAR.get(), "Stage I Summoning Pillar");
        add(CorruptionEntityTypes.ORIGINAL_BUG.get(), "Primordial Worm");
        // Corruption skill projectiles: same reason as above — readable names for
        // death messages and third-party overlays.
        add(CorruptionEntityTypes.BONE_SPIKE.get(), "Bone Spike");
        add(CorruptionEntityTypes.ACID_BALL.get(), "Acid Ball");
        add(CorruptionEntityTypes.POISON_ARROW.get(), "Poison Arrow");
        add(CorruptionEntityTypes.CORRUPTION_DART.get(), "Corruption Dart");
        add(CorruptionEntityTypes.CORRUPTION_POOL.get(), "Corruption Pool");
        add(CorruptionEntityTypes.CUBOID.get(), "Flesh Wall");
        add(CorruptionEntityTypes.SHIELD.get(), "Flesh Shield");

        // ---- D. Effects: effect.rotten_ruins.<id> (6) ----
        add(CorruptionEffects.CORRUPTION.get(), "Corruption");
        add(CorruptionEffects.LYSIS.get(), "Lysis");
        add(CorruptionEffects.MIASMA.get(), "Despair");
        add(CorruptionEffects.SCLEROSIS.get(), "Sclerosis");
        add(CorruptionEffects.BLEEDING.get(), "Bleeding");
        add(CorruptionEffects.FEAR.get(), "Fear");

        // ---- E. Advancements: advancements.rotten_ruins.<path> ----
        // Keys come from AdvancementProviderData so the display JSON and lang stay in sync.
        // Advancement titles/descriptions are drawn as single Components (advancement GUI / toast),
        // so effect markers are safe here.
        add(AdvancementProviderData.titleKey(AdvancementProviderData.ROOT_PATH),
                "§[rrs:grad:#6FBF4A:#8B1E2D:speed=0.5]Rotten Ruins§[/]");
        add(AdvancementProviderData.descriptionKey(AdvancementProviderData.ROOT_PATH),
                "As a god, experience yourself as a human");
        // Death branch: triggered when the player obtains the Death Star.
        add(AdvancementProviderData.titleKey(AdvancementProviderData.DEATH_PATH), "Death");
        add(AdvancementProviderData.descriptionKey(AdvancementProviderData.DEATH_PATH),
                "§[rrs:glitch:amp=1.5]Obtain the Death Star§[/]");
        add(AdvancementProviderData.titleKey(AdvancementProviderData.MAGIC_PATH), "Magic, a Piece of Cake!");
        add(AdvancementProviderData.descriptionKey(AdvancementProviderData.MAGIC_PATH), "A discipline of mastering nature");
        sourceAdvancement("field_meter","Invisible, Yet Measurable","Obtain a Simple Field Meter and start looking for potential differences");
        sourceAdvancement("high_potential","A Promising Field","Enter a high-potential chunk while carrying a Simple Field Meter");
        sourceAdvancement("grounding_stake","Feet on the Ground","Obtain a Grounding Stake to anchor the flow");
        sourceAdvancement("source_wire","This Time It Is Not Redstone","Obtain Source Wire to connect high and low potential");
        sourceAdvancement("source_filter","Order from Chaos","Obtain a Source Charge Filter");
        sourceAdvancement("tuned_filter","On the Right Wavelength","Tune a filter into any valid element window");
        sourceAdvancement("void_tuning","Think in Reverse","Tune a filter to the Void band with inverted phase");
        sourceAdvancement("source_collector","Catch What You Can","Obtain a Charge Collector to fill mana bottles");
        sourceAdvancement("powered_circuit","What Goes Around","Open a source machine connected to a valid high-to-low potential circuit");
        sourceAdvancement("element_bottle","Flow in a Bottle","Obtain any elemental mana bottle");
        sourceAdvancement("all_bottles","Seven Colors, One Collection","Obtain all seven elemental mana bottles over time");
        sourceAdvancement("source_plate","A Foundation for Magic","Obtain a Source Mana Plate");
        sourceAdvancement("element_plate","Magic Takes Shape","Obtain any elemental mana plate");
        sourceAdvancement("all_plates","All Elements Accounted For","Obtain all seven elemental mana plates over time");
        add(AdvancementProviderData.titleKey(AdvancementProviderData.VOID_ESSENCE_PATH), "Big Flavor, No Extra Salt");
        add(AdvancementProviderData.descriptionKey(AdvancementProviderData.VOID_ESSENCE_PATH), "Mmh. Strong stuff.");

        add("command.rotten_ruins.bell.empty", "§8%1$s's bell rang hollow §7(ring %2$s, %3$s active, cap %4$s)");
        add("command.rotten_ruins.bell.activated", "§b%2$s §7was lit by the bell §8(%1$s, §b%3$s§8/8 active)");
        add("command.rotten_ruins.bell.reset", "§7Reset the Silent Bell of §f%1$s");
    }

    private void sourceAdvancement(String name,String title,String description) {
        String path=AdvancementProviderData.sourcePath(name);
        add(AdvancementProviderData.titleKey(path),title);
        add(AdvancementProviderData.descriptionKey(path),description);
    }
}
