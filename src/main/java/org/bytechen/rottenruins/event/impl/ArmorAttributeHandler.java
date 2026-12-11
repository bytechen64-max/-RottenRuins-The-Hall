package org.bytechen.rottenruins.event.impl;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.content.armor.ModArmorItem;
import org.bytechen.rottenruins.content.armor.ModArmorMaterial;
import org.bytechen.rottenruins.overworld.registry.RegisterAttributes;

/**
 * 只保留当前身上这几件盔甲该有的修饰器，其余 {@code rotten_ruins.armor.*} 一律移除。
 */
@Mod.EventBusSubscriber(modid = HallMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ArmorAttributeHandler {

    private static final String PREFIX = "rotten_ruins.armor.";
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final class Watched {
        private static final List<Attribute> ALL = List.of(
                Attributes.MOVEMENT_SPEED, Attributes.ATTACK_DAMAGE, Attributes.KNOCKBACK_RESISTANCE,
                Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS,
                RegisterAttributes.SPELL_POWER.get(), RegisterAttributes.MAGIC_SLOTS.get(),
                RegisterAttributes.COOLDOWN_REDUCTION.get());
    }

    private ArmorAttributeHandler() {
    }

    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getEntity().level().isClientSide || !isArmorSlot(event.getSlot())) {
            return;
        }
        sweep(event.getEntity());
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

    public static void sweep(Player player) {
        sweep((LivingEntity) player);
    }

    private static void sweep(LivingEntity entity) {
        Set<UUID> expected = new HashSet<>();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (stack.getItem() instanceof ModArmorItem armor) {
                for (ModArmorItem.Extra extra : armor.extras()) {
                    expected.add(uuidOf(armor, extra));
                }
            }
        }
        for (Attribute attribute : Watched.ALL) {
            AttributeInstance instance = entity.getAttribute(attribute);
            if (instance == null) {
                continue;
            }
            for (AttributeModifier modifier : List.copyOf(instance.getModifiers())) {
                if (modifier.getName().startsWith(PREFIX) && !expected.contains(modifier.getId())) {
                    instance.removeModifier(modifier.getId());
                }
            }
        }
    }

    private static boolean isArmorSlot(EquipmentSlot slot) {
        for (EquipmentSlot armor : ARMOR_SLOTS) {
            if (armor == slot) {
                return true;
            }
        }
        return false;
    }

    public static UUID uuidOf(ModArmorItem armor, ModArmorItem.Extra extra) {
        String name = PREFIX + ModArmorMaterial.key(armor.getMaterial()) + "." + armor.getType().getName()
                + "." + extra.attribute().getDescriptionId();
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }
}
