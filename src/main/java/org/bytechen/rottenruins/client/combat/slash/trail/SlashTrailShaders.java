package org.bytechen.rottenruins.client.combat.slash.trail;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import java.io.IOException;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "rotten_ruins", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SlashTrailShaders {
    /**
     * 1.21.1 删掉了 {@code DefaultVertexFormat.POSITION_COLOR_TEX}（原版只留 POSITION_COLOR_TEX_LIGHTMAP）。
     * 这里按 1.20.1 的元素顺序（Position → Color → UV0）重建同一格式，shader 结构不受影响。
     */
    private static final com.mojang.blaze3d.vertex.VertexFormat POSITION_COLOR_TEX_FMT =
            com.mojang.blaze3d.vertex.VertexFormat.builder()
                    .add("Position", com.mojang.blaze3d.vertex.VertexFormatElement.POSITION)
                    .add("Color", com.mojang.blaze3d.vertex.VertexFormatElement.COLOR)
                    .add("UV0", com.mojang.blaze3d.vertex.VertexFormatElement.UV0)
                    .build();

    public static ShaderInstance shader;
    public static ShaderInstance air;
    @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath("rotten_ruins", "slash_trail"), POSITION_COLOR_TEX_FMT),
                value -> shader = value);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                ResourceLocation.fromNamespaceAndPath("rotten_ruins", "slash_air"), POSITION_COLOR_TEX_FMT),
                value -> air = value);
    }
}
