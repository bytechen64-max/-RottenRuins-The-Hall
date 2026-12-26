import java.nio.file.*;
import java.util.zip.ZipFile;

final class WandWidgets {
    static PreviewTexture load(PreviewCanvas c) throws java.io.IOException {
        Path jar = Path.of(System.getProperty("user.home"),
                ".gradle/caches/forge_gradle/minecraft_repo/versions/1.20.1/client.jar");
        Path widgets = c.outDir().resolve("widgets.png");
        try (ZipFile zip = new ZipFile(jar.toFile());
             var input = zip.getInputStream(zip.getEntry("assets/minecraft/textures/gui/widgets.png"))) {
            Files.copy(input, widgets, StandardCopyOption.REPLACE_EXISTING);
        }
        return c.textureFromFile(widgets);
    }
}
