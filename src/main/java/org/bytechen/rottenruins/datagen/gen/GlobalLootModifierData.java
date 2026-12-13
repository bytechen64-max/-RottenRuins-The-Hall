package org.bytechen.rottenruins.datagen.gen;

import net.minecraft.advancements.critereon.EnchantmentPredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemEntityPropertyCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.predicates.MatchTool;
import net.neoforged.neoforge.common.data.GlobalLootModifierProvider;
import net.neoforged.neoforge.common.loot.LootTableIdCondition;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.loot.SourceChargeSandLootModifier;
import org.bytechen.rottenruins.overworld.loot.StructureSpellLootModifier;
import org.bytechen.rottenruins.overworld.registry.RegisterItem;

public final class GlobalLootModifierData extends GlobalLootModifierProvider {
    public static final float SOURCE_CHARGE_SAND_DROP_CHANCE = 0.40F;

    public GlobalLootModifierData(PackOutput output, java.util.concurrent.CompletableFuture<net.minecraft.core.HolderLookup.Provider> registries) {
        super(output, registries, HallMod.MODID);
    }

    @Override
    protected void start() {
        add("void_shard_from_enderman", new org.bytechen.rottenruins.overworld.loot.VoidShardLootModifier(new LootItemCondition[] {
                LootTableIdCondition.builder(EntityType.ENDERMAN.getDefaultLootTable().location()).build(),
                net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition.killedByPlayer().build(),
                LootItemRandomChanceCondition.randomChance(0.20F).build()
        }));
        add("source_charge_sand_from_gravel", new SourceChargeSandLootModifier(new LootItemCondition[] {
                LootTableIdCondition.builder(Blocks.GRAVEL.getLootTable().location()).build(),
                LootItemEntityPropertyCondition.hasProperties(LootContext.EntityTarget.THIS,
                        EntityPredicate.Builder.entity().of(EntityType.PLAYER)).build(),
                MatchTool.toolMatches(ItemPredicate.Builder.item().withSubPredicate(net.minecraft.advancements.critereon.ItemSubPredicates.ENCHANTMENTS, net.minecraft.advancements.critereon.ItemEnchantmentsPredicate.enchantments(java.util.List.of(
                        new EnchantmentPredicate(this.registries.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), MinMaxBounds.Ints.atLeast(1))))))
                        .invert().build(),
                LootItemRandomChanceCondition.randomChance(SOURCE_CHARGE_SAND_DROP_CHANCE).build()
        }));
        addStructureSpell("bastion_bridge", RegisterItem.FIRE_BALL.get(), 0.30F);
        addStructureSpell("bastion_hoglin_stable", RegisterItem.FIRE_BALL.get(), 0.30F);
        addStructureSpell("bastion_other", RegisterItem.FIRE_BALL.get(), 0.30F);
        addStructureSpell("bastion_treasure", RegisterItem.FIRE_BALL.get(), 0.50F);
        addStructureSpell("shipwreck_treasure", RegisterItem.TIDAL_PULSE.get(), 0.30F);
        addStructureSpell("jungle_temple", RegisterItem.BRIAR_SNARE.get(), 0.30F);
        addStructureSpell("desert_pyramid", RegisterItem.SPRINT.get(), 0.30F);
    }

    private void addStructureSpell(String chest, Item spell, float chance) {
        add("spell_from_" + chest, new StructureSpellLootModifier(new LootItemCondition[] {
                LootTableIdCondition.builder(ResourceLocation.fromNamespaceAndPath("minecraft", "chests/" + chest)).build(),
                LootItemRandomChanceCondition.randomChance(chance).build()
        }, spell));
    }
}
