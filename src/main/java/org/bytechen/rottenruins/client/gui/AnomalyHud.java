package org.bytechen.rottenruins.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.overworld.registry.capability.anomaly.AnomalyCapability;
import org.bytechen.rottenruins.overworld.registry.capability.CapabilityAttacher;
import org.bytechen.rottenruins.overworld.registry.CapabilityRegistry;


@Mod.EventBusSubscriber(modid = HallMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class AnomalyHud {
    private static final AnomalyType[] ORDER = {
            AnomalyType.ACID, AnomalyType.HEAT, AnomalyType.COLLAPSE, AnomalyType.COLD
    };
    private static final ResourceLocation[] ICONS = {
            new ResourceLocation(HallMod.MODID, "textures/gui/anomaly/acid.png"),
            new ResourceLocation(HallMod.MODID, "textures/gui/anomaly/heat.png"),
            new ResourceLocation(HallMod.MODID, "textures/gui/anomaly/collapse.png"),
            new ResourceLocation(HallMod.MODID, "textures/gui/anomaly/cold.png")
    };
    private static final int WIDTH = 28;
    private static final int HEIGHT = 7;
    private static final int ICON_WIDTH = 6;
    private AnomalyHud() {
    }

    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "anomaly_hud",
                (gui, graphics, partialTick, width, height) -> render(graphics, width, height));
    }

    private static void render(GuiGraphics graphics, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || minecraft.screen != null) {
            return;
        }
        AnomalyCapability capability = CapabilityAttacher.getCapability(
                minecraft.player, CapabilityRegistry.ANOMALY_CAP, null);
        if (capability == null) {
            return;
        }
        int totalHeight = ORDER.length * HEIGHT + (ORDER.length - 1) * 2;
        int baseX = width / 2 - 91 - 6 - WIDTH;
        int baseY = Math.max(4, height - 3 - totalHeight);
        RenderSystem.enableBlend();
        for (int i = 0; i < ORDER.length; i++) {
            AnomalyType type = ORDER[i];
            float ratio = Math.min(1.0F, capability.getProgress(type) / (float) Math.max(1, type.getMaxProgress()));
            int y = baseY + i * (HEIGHT + 2);
            int filled = Math.max(1, Math.round(HEIGHT * ratio));
            float shade = 1.0F - 0.45F * ratio;
            graphics.setColor(1.0F, 1.0F, 1.0F, 0.35F);
            graphics.blit(ICONS[i], baseX, y, 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT);
            if (ratio > 0.0F) {
                graphics.setColor(shade, shade, shade, 1.0F);
                graphics.blit(ICONS[i], baseX, y + (HEIGHT - filled), 0, HEIGHT - filled, WIDTH, filled, WIDTH, HEIGHT);
            }
            graphics.setColor(1.0F, 1.0F, 1.0F, ratio > 0.0F ? 1.0F : 0.55F);
            graphics.blit(ICONS[i], baseX, y, 0, 0, ICON_WIDTH, HEIGHT, WIDTH, HEIGHT);
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
        RenderSystem.disableBlend();
    }

    public static void renderIcon(GuiGraphics graphics, AnomalyType type, float x, float y, float alpha) {
        for (int i = 0; i < ORDER.length; i++) {
            if (ORDER[i] != type) {
                continue;
            }
            graphics.setColor(1.0F, 1.0F, 1.0F, alpha);
            graphics.blit(ICONS[i], Math.round(x), Math.round(y), 0, 0, ICON_WIDTH, HEIGHT, WIDTH, HEIGHT);
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            return;
        }
    }
}
