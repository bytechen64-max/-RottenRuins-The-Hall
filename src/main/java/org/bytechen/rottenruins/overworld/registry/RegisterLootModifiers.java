package org.bytechen.rottenruins.overworld.registry;

import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.loot.SourceChargeSandLootModifier;
import org.bytechen.rottenruins.overworld.loot.StructureSpellLootModifier;

public final class RegisterLootModifiers {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, HallMod.MODID);

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<SourceChargeSandLootModifier>> SOURCE_CHARGE_SAND =
            SERIALIZERS.register("source_charge_sand", () -> SourceChargeSandLootModifier.CODEC);
    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<StructureSpellLootModifier>> STRUCTURE_SPELL =
            SERIALIZERS.register("structure_spell", () -> StructureSpellLootModifier.CODEC);
    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<org.bytechen.rottenruins.overworld.loot.VoidShardLootModifier>> VOID_SHARD =
            SERIALIZERS.register("void_shard", () -> org.bytechen.rottenruins.overworld.loot.VoidShardLootModifier.CODEC);

    private RegisterLootModifiers() {}
}
