package org.bytechen.rottenruins.datagen.gen;

import com.google.common.hash.Hashing;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import org.bytechen.rottenruins.HallMod;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

/** Temporary pixel sprite until the hand-painted icon is ready. */
public record CrystalRingTexture(PackOutput output) implements DataProvider {
    @Override
    public String getName() {
        return "Court Crystal Ring sprite";
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        Path path = output.getOutputFolder(PackOutput.Target.RESOURCE_PACK)
                .resolve(HallMod.MODID).resolve("textures/item/court_crystal_ring.png");
        try {
            byte[] png = sprite();
            cache.writeIfNeeded(path, png, Hashing.sha1().hashBytes(png));
            return CompletableFuture.completedFuture(null);
        } catch (IOException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    static byte[] sprite() throws IOException {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double radius = Math.hypot(x - 7.5, y - 7.5);
                if (radius < 4 || radius > 7.5) continue;
                int color = 0xFF500A20;
                if (radius >= 5 && radius < 6.6) {
                    color = x + y < 12 ? 0xFFFF9592 : 0xFFEF153B;
                    if (x + y > 19) color = 0xFFA00928;
                }
                image.setRGB(x, y, color);
            }
        }
        image.setRGB(4, 3, 0xFFFFF0DB);
        image.setRGB(11, 12, 0xFFFF897B);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return bytes.toByteArray();
    }
}
