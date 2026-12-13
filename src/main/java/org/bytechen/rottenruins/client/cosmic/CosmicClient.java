package org.bytechen.rottenruins.client.cosmic;

import org.bytechen.rottenruins.client.cosmic.render.CosmicShaders;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.IEventBus;

/**
 * Client-side registration for the cosmic starfield shader system,
 * matching {@code mystery_buding.live.client.CosmicClient} exactly.
 *
 * <p>Registers:
 * <ul>
 *   <li>The {@code "rotten_ruins:cosmic"} model loader</li>
 *   <li>The cosmic shader program</li>
 *   <li>Texture atlas stitching (captures cosmic sprite UVs)</li>
 *   <li>Screen render events (toggle cosmicInventoryRender flag)</li>
 * </ul>
 */
public class CosmicClient {

    /**
     * Initialize all cosmic rendering subsystems.  Must be called from
     * the mod constructor on the client dist only.
     */
    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(CosmicClient::onRegisterGeometryLoaders);
        modEventBus.addListener(CosmicClient::onRegisterShaders);
        modEventBus.addListener(CosmicClient::onTextureAtlasStitched);

        NeoForge.EVENT_BUS.addListener(CosmicClient::onScreenRenderPre);
        NeoForge.EVENT_BUS.addListener(CosmicClient::onScreenRenderPost);
    }

    public static void onRegisterGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("rotten_ruins", "cosmic"), new GeometryLoaderCosmic());
    }

    public static void onRegisterShaders(RegisterShadersEvent event) {
        CosmicShaders.onRegisterShaders(event);
    }

    public static void onTextureAtlasStitched(TextureAtlasStitchedEvent event) {
        CosmicShaders.onTextureAtlasStitched(event);
    }

    /** Flag set during GUI rendering — cosmic stars don't follow camera rotation. */
    public static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        CosmicShaders.cosmicInventoryRender = true;
    }

    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        CosmicShaders.cosmicInventoryRender = false;
    }
}
