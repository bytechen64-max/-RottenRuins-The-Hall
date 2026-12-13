package org.bytechen.rottenruins.client.rend.glint;

import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;

public final class HeldItemOutlineCompat {
    private static final boolean EMBEDDIUM_LOADED = ModList.get().isLoaded("embeddium");
    private static final boolean OCULUS_LOADED = ModList.get().isLoaded("oculus");
    private HeldItemOutlineCompat() {}

    public static boolean isEmbeddiumLoaded() { return EMBEDDIUM_LOADED; }
    public static boolean isOculusLoaded() { return OCULUS_LOADED; }

    public static boolean shouldUseEmbeddiumOculusPipeline(Minecraft minecraft) {
        return EMBEDDIUM_LOADED && minecraft.level != null
                && isOculusShaderPackActive() && !isOculusShadowPass();
    }

    public static boolean isOculusShaderPackActive() { return ShaderPackDetector.isIrisShaderPackActive(); }
    public static boolean isOculusShadowPass() { return ShaderPackDetector.isShadowPass(); }
}
