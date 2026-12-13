package org.bytechen.rottenruins.event.impl;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.overworld.registry.RegisterAttributes;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = HallMod.MODID)
public final class ArmorAttributeHandler {
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private ArmorAttributeHandler() {}

    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (!event.getEntity().level().isClientSide() && event.getSlot().isArmor()) sweep(event.getEntity());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        sweep(event.getEntity());
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        sweep(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        sweep(event.getEntity());
    }

    private static void sweep(LivingEntity entity) {
        Set<ResourceLocation> expected = new HashSet<>();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            entity.getItemBySlot(slot).forEachModifier(slot, (attribute, modifier) -> expected.add(modifier.id()));
        }
        for (Holder<Attribute> attribute : List.of(Attributes.MOVEMENT_SPEED, Attributes.ATTACK_DAMAGE,
                Attributes.KNOCKBACK_RESISTANCE, Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS,
                RegisterAttributes.SPELL_POWER, RegisterAttributes.MAGIC_SLOTS, RegisterAttributes.COOLDOWN_REDUCTION)) {
            AttributeInstance instance = entity.getAttribute(attribute);
            if (instance == null) continue;
            for (AttributeModifier modifier : instance.getModifiers()) {
                ResourceLocation id = modifier.id();
                if (id.getNamespace().equals(HallMod.MODID) && id.getPath().startsWith("armor.")
                        && !expected.contains(id)) {
                    instance.removeModifier(id);
                }
            }
        }
    }
}
