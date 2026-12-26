package org.bytechen.rottenruins.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.Holder;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;

/**
 * 缄默之钟的客户端状态：一份服务端同步来的快照 + 抽取动画的播放进度。
 *
 * <p>客户端不做任何判定，只负责"显示成什么样"和"听起来是什么样"。</p>
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = HallMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class SilentBellClientState {

    /** 转盘每转过 1/8 圈响一下，这里记录上一次响过的扇区。 */
    private static int lastTickSector = -1;
    /** 动画结束时播过一次收尾音，避免同一帧重复播。 */
    private static boolean settlePlayed;

    private static int mask;
    private static int rings;
    private static int pity;
    private static int lastActivated = -1;

    private static boolean drawing;
    private static int drawIndex = -1;
    private static int drawAge;
    private static int drawTicks = 60;
    private static int maskAfterDraw;
    /** ???????"??????"?????????????????????? */
    private static boolean drawOwner;

    private SilentBellClientState() {
    }

    public static int mask() {
        return drawing ? maskAfterDraw : mask;
    }

    public static int rings() {
        return rings;
    }

    public static int pity() {
        return pity;
    }

    public static int lastActivated() {
        return lastActivated;
    }

    public static boolean isDrawing() {
        return drawing;
    }

    public static int drawIndex() {
        return drawIndex;
    }

    /** 0~1 的动画进度，已做缓出（给"收敛"用）。 */
    public static float drawProgress(float partialTick) {
        if (!drawing) {
            return 1.0F;
        }
        float raw = drawProgressLinear(partialTick);
        return 1.0F - (1.0F - raw) * (1.0F - raw) * (1.0F - raw);
    }

    /** 0~1 的线性进度：转盘和指针都按它匀速转。 */
    public static float drawProgressLinear(float partialTick) {
        if (!drawing) {
            return 1.0F;
        }
        return Math.min(1.0F, (drawAge + partialTick) / (float) Math.max(1, drawTicks));
    }

    public static void applySync(int newMask, int newRings, int newPity, int last) {
        boolean freshRing = newRings > rings;
        mask = newMask & 0xFF;
        rings = newRings;
        pity = newPity;
        if (last >= 0) {
            lastActivated = last;
        }
        if (drawing) {
            maskAfterDraw = mask;
        }
        // 空响：没有转盘动画，只响一声高一点的钟，和"选中"的低沉钟声区分开。
        if (freshRing && last < 0 && !drawing) {
            play(SoundEvents.BELL_BLOCK, 0.9F, 1.35F);
        }
    }

    public static void beginDraw(int index, int maskAfter, int ticks, boolean owner) {
        drawing = true;
        drawIndex = Math.max(0, Math.min(7, index));
        drawAge = 0;
        drawTicks = Math.max(10, ticks);
        maskAfterDraw = maskAfter & 0xFF;
        drawOwner = owner;
        lastActivated = drawIndex;
        lastTickSector = -1;
        settlePlayed = false;
        // 起手的钟声：低沉一下，提示"要开始摇了"
        play(SoundEvents.BELL_BLOCK, 0.9F, 1.35F);
        play(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.35F, 1.8F);
    }

    /** 在本地玩家耳边播一个音效（只在客户端，不打扰服务器判定）。 */
    private static void play(Holder<SoundEvent> sound, float volume, float pitch) {
        play(sound.value(), volume, pitch);
    }

    private static void play(SoundEvent sound, float volume, float pitch) {
        var player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        player.playSound(sound, volume, pitch);
    }

    /**
     * 旋转过程中的"哒、哒、哒"：每转过 1/8 圈响一次，音高随着减速往下掉，
     * 这样听感上能和指针一起慢下来。
     */
    private static void playSpinTick(float progress) {
        int sector = (int) Math.floor(progress * 8.0F);
        if (sector == lastTickSector) {
            return;
        }
        lastTickSector = sector;
        float pitch = 1.75F - 0.85F * Math.min(1.0F, progress);
        play(SoundEvents.UI_BUTTON_CLICK, 0.55F, pitch);
    }

    /** 停稳的那一下：两种结果都是钟声，选中的那声更低沉。 */
    private static void playSettle() {
        if (settlePlayed) {
            return;
        }
        settlePlayed = true;
        if (drawIndex >= 0) {
            play(SoundEvents.BELL_RESONATE, 0.9F, 0.68F);
            play(SoundEvents.BELL_BLOCK, 0.75F, 0.85F);
        } else {
            play(SoundEvents.BELL_BLOCK, 0.9F, 1.35F);
        }
    }

    public static void clear() {
        mask = 0;
        rings = 0;
        pity = 0;
        lastActivated = -1;
        drawing = false;
        drawOwner = false;
        drawIndex = -1;
        drawAge = 0;
        maskAfterDraw = 0;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (Minecraft.getInstance().level == null) {
            clear();
            return;
        }
        if (!drawing) {
            return;
        }
        drawAge++;
        playSpinTick(drawProgress(0.0F));
        if (drawAge >= drawTicks) {
            if (drawOwner) {
                mask = maskAfterDraw;
            }
            drawing = false;
            drawAge = drawTicks;
            playSettle();
        }
    }
}
