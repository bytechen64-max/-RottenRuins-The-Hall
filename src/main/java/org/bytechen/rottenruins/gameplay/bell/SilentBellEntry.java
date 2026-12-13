package org.bytechen.rottenruins.gameplay.bell;

import org.jetbrains.annotations.Nullable;

import net.minecraft.resources.ResourceLocation;


/**
 * 缄默之钟的八条词条。
 *
 * <p>编号规则（对应材质文件夹）：{@code 0° 在正上方}，从正上方开始<b>顺时针</b>编号 1~8，
 * 也就是 {@link #index()} 0 是正上方那条，1 是右上，依次顺时针一圈。</p>
 *
 * <p>每条词条有两张贴图：激活 {@code a1.png~a8.png}、未激活 {@code u1.png~u8.png}。</p>
 */
public enum SilentBellEntry {

    DRIFT("迁行"),
    TAKING("索取"),
    MYRIAD("众生"),
    SEEKING("寻觅"),
    ECHO("回响"),
    REVEAL("揭示"),
    HUNT("追猎"),
    RIPOSTE("反击");

    private static final SilentBellEntry[] VALUES = values();

    private final String translationKey;

    SilentBellEntry(String translationKey) {
        this.translationKey = translationKey;
    }

    /** 0~7，0 在正上方，顺时针递增。 */
    public int index() {
        return ordinal();
    }

    /** 材质文件夹里的编号 1~8（与 {@link #index()} 差 1）。 */
    public int textureNumber() {
        return ordinal() + 1;
    }

    public String entryName() {
        return translationKey;
    }

    public String translationKey() {
        return "silent_bell.rotten_ruins." + name().toLowerCase(java.util.Locale.ROOT);
    }

    /** 屏幕上的角度：0 在正上方（12 点），顺时针递增。 */
    public float angleDegrees() {
        return ordinal() * 45.0F;
    }

    public ResourceLocation texture(boolean activated) {
        return ResourceLocation.fromNamespaceAndPath("rotten_ruins", "textures/gui/silent_bell/symbol/"
                + (activated ? "a" : "u") + textureNumber() + ".png");
    }

    @Nullable
    public static SilentBellEntry byIndex(int index) {
        if (index < 0 || index >= VALUES.length) {
            return null;
        }
        return VALUES[index];
    }

    public static int count() {
        return VALUES.length;
    }
}
