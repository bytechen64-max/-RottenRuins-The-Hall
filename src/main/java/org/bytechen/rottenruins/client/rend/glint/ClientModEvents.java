package org.bytechen.rottenruins.client.rend.glint;

import org.bytechen.rottenruins.HallMod;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

import java.io.IOException;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = HallMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    private ClientModEvents() {
    }

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        ShaderInstance heldItemOutlineShader = new ShaderInstance(
                event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "held_item_outline"),
                DefaultVertexFormat.POSITION_TEX
        );
        event.registerShader(heldItemOutlineShader, HeldItemOutlineShaderRegistry::setShader);

        ShaderInstance heldItemBloomBlurShader = new ShaderInstance(
                event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "held_item_bloom_blur"),
                DefaultVertexFormat.POSITION_TEX
        );
        event.registerShader(heldItemBloomBlurShader, HeldItemBloomBlurShaderRegistry::setShader);

        ShaderInstance heldItemBloomShader = new ShaderInstance(
                event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "held_item_bloom"),
                DefaultVertexFormat.POSITION_TEX
        );
        event.registerShader(heldItemBloomShader, HeldItemBloomShaderRegistry::setShader);
    }
}
