package org.bytechen.rottenruins.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.client.gui.wheel.WheelClientState;
import org.bytechen.rottenruins.client.gui.wheel.WheelData;
import org.bytechen.rottenruins.client.gui.wheel.WheelRenderer;
import org.bytechen.rottenruins.client.gui.wheel.WheelI18n;
import org.bytechen.rottenruins.gameplay.magic.stats.MagicStats;
import org.bytechen.rottenruins.gameplay.magic.inventory.SpellInventory;
import org.bytechen.rottenruins.content.magic.WandItem;
import org.bytechen.rottenruins.gameplay.magic.casting.MagicHandle;
import org.bytechen.rottenruins.gameplay.magic.spell.IMagicBaseItem;
import org.bytechen.rottenruins.platform.forge.magic.network.c2s.MagicPoolActionPacket;

/**
 * 持杖时显示玩家法力、法杖储能和当前技能；聊天界面呼出鼠标后可直接调整布局。
 *
 * <p>{@code KEEP}（按住持续）类法术（例如抑制场）在起手时轮盘就已经关闭，
 * 此时"正在维持"这件事只能由 {@link WheelClientState#phase()} 表达，所以这个
 * 相位是 {@link WheelClientState.Phase#MAINTAINING} 时，用共享的
 * {@link WheelRenderer#renderMaintainBar} 把底部维持条画出来。</p>
 *
 * <h3>挂载点</h3>
 * <p>{@code RenderGuiOverlayEvent.Post} + {@link VanillaGuiOverlay#HOTBAR}：
 * 每帧只在快捷栏画完之后执行一次，和 {@code GuiShaderRenderer} 同一种写法。</p>
 *
 * <p>F1 隐藏 GUI（{@code mc.options.hideGui}）时整条跳过；
 * 没有玩家 / 不在世界里的情况也跳过。</p>
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = HallMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class WheelHudOverlay {

    private enum Drag { NONE, MOVE, RESIZE }
    private static Drag drag = Drag.NONE;
    private static double dragStartX, dragStartY;
    private static int startX, startY;
    private static float startWidthScale, startHeightScale;
    private static long lastFrameMs;
    private static WandHudMotion.Spring hudSize = new WandHudMotion.Spring();
    private static Object lastWorld;
    private static final net.minecraft.resources.ResourceLocation WIDGETS =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("minecraft", "textures/gui/widgets.png");
    private static boolean pickerOpen;
    private static int pickerPage;
    private static WandHudMotion.Spring pickerExpansion = new WandHudMotion.Spring();
    private static float renderedCx, renderedCy, renderedScale = 1;
    private static ItemStack pickerWand = ItemStack.EMPTY;


    private WheelHudOverlay() {
    }

    @SubscribeEvent
    public static void onRenderGuiOverlayPost(RenderGuiOverlayEvent.Post event) {
        // HOTBAR 每帧只过一次：用它当"这帧 HUD 已经画完"的锚点。
        if (!VanillaGuiOverlay.HOTBAR.id().equals(event.getOverlay().id())) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.level == null) {
            pickerOpen = false;
            return;
        }
        if (!(mc.screen instanceof ChatScreen) || mc.options.hideGui
                || !(mc.player.getMainHandItem().getItem() instanceof WandItem)) pickerOpen = false;
        GuiGraphics gui = event.getGuiGraphics();
        WandHudLayout layout = WandHudLayout.get();
        if (!layout.hidden() && mc.screen == null
                && mc.player.getMainHandItem().getItem() instanceof WandItem wand) {
            renderWandStatus(gui, wand, false, false, -1, -1);
        }
        if (WheelClientState.phase() != WheelClientState.Phase.MAINTAINING) {
            return;
        }
        WheelRenderer.renderMaintainBar(gui,
                mc.getWindow().getGuiScaledWidth(),
                mc.getWindow().getGuiScaledHeight(),
                WheelData.manaFrac(),
                WheelClientState.maintainingSeconds());
    }

    @SubscribeEvent
    public static void onChatRender(ScreenEvent.Render.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(event.getScreen() instanceof ChatScreen) || mc.options.hideGui
                || mc.player == null || !(mc.player.getMainHandItem().getItem() instanceof WandItem wand)) return;
        WandHudLayout layout = WandHudLayout.get();
        int sw = event.getGuiGraphics().guiWidth(), sh = event.getGuiGraphics().guiHeight();
        if (layout.hidden()) {
            drawRestoreButton(event.getGuiGraphics(), layout, sw, sh,
                    event.getMouseX(), event.getMouseY());
            return;
        }
        boolean hovered = contains(layout, event.getMouseX(), event.getMouseY(), sw, sh);
        renderWandStatus(event.getGuiGraphics(), wand, true, hovered || drag != Drag.NONE,
                event.getMouseX(), event.getMouseY());
        Rect hide = hideButtonRect(layout, sw, sh);
        if (!pickerOpen && pickerExpansion.value < 0.05F) drawHideButton(event.getGuiGraphics(), hide,
                hide.contains(event.getMouseX(), event.getMouseY()));
        if (!pickerOpen && hide.contains(event.getMouseX(), event.getMouseY())) {
            event.getGuiGraphics().renderTooltip(mc.font,
                    Component.literal(WheelI18n.tr("rotten_ruins.wand_hud.hide")),
                    event.getMouseX(), event.getMouseY());
        }
    }

    @SubscribeEvent
    public static void onChatMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!canEdit(event.getScreen())) return;
        WandHudLayout layout = WandHudLayout.get();
        Minecraft mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        if (layout.hidden()) {
            if (event.getButton() == 0 && restoreButtonRect(layout, sw, sh)
                    .contains(event.getMouseX(), event.getMouseY())) {
                layout.setHidden(false);
                layout.save();
                event.setCanceled(true);
            }
            return;
        }
        if (!pickerOpen && hideButtonRect(layout, sw, sh).contains(event.getMouseX(), event.getMouseY())) {
            if (event.getButton() == 0) {
                drag = Drag.NONE;
                pickerOpen = false;
                layout.setHidden(true);
                layout.save();
            }
            event.setCanceled(true);
            return;
        }
        double localX = (event.getMouseX() - renderedCx) / renderedScale;
        double localY = (event.getMouseY() - renderedCy) / renderedScale;
        if (event.getButton() == 1 && Math.abs(localX) <= 11 && Math.abs(localY) <= 11) {
            pickerOpen = !pickerOpen;
            if (pickerOpen) {
                pickerPage = WheelClientState.page();
                pickerWand = mc.player.getMainHandItem();
                MagicPoolActionPacket.sendSyncRequest();
            }
            drag = Drag.NONE;
            event.setCanceled(true);
            return;
        }
        if (pickerOpen) {
            WheelData.Slot[] slots = pickerSlots();
            int hit = WandHudPicker.hit(localX, localY, pickerIndices(slots), pickerExpansion.value);
            if (event.getButton() == 0 && hit >= 0) {
                // Existing SELECT only changes the prepared spell; it never begins a cast.
                MagicPoolActionPacket.sendSelect(slots[hit].poolSlot());
                pickerOpen = false;
            } else if (Math.hypot(localX, localY) > WandHudPicker.MARGIN || event.getButton() == 1) {
                pickerOpen = false;
            }
            event.setCanceled(true);
            return;
        }
        if (!contains(layout, event.getMouseX(), event.getMouseY(), sw, sh)) return;
        if (event.getButton() == 1) {
            layout.reset();
            layout.save();
            event.setCanceled(true);
        } else if (event.getButton() == 0) {
            int x = layout.x(sw, sh), y = layout.y(sw, sh);
            int w = layout.width(sw, sh), h = layout.height(sw, sh);
            drag = event.getMouseX() >= x + w - 6 && event.getMouseY() >= y + h - 6
                    ? Drag.RESIZE : Drag.MOVE;
            dragStartX = event.getMouseX();
            dragStartY = event.getMouseY();
            startX = x;
            startY = y;
            startWidthScale = layout.requestedWidthScale();
            startHeightScale = layout.requestedHeightScale();
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onChatMouseDragged(ScreenEvent.MouseDragged.Pre event) {
        if (drag == Drag.NONE || event.getMouseButton() != 0 || !canEdit(event.getScreen())
                || WandHudLayout.get().hidden()) return;
        Minecraft mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        WandHudLayout layout = WandHudLayout.get();
        if (drag == Drag.MOVE) {
            layout.moveTo(startX + (int) Math.round(event.getMouseX() - dragStartX),
                    startY + (int) Math.round(event.getMouseY() - dragStartY), sw, sh);
        } else {
            float dx = (float) ((event.getMouseX() - dragStartX) / WandHudLayout.WIDTH);
            float dy = (float) ((event.getMouseY() - dragStartY) / WandHudLayout.HEIGHT);
            float delta = Math.abs(dx) > Math.abs(dy) ? dx : dy;
            layout.resize(startWidthScale + delta, startHeightScale + delta);
        }
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onChatMouseReleased(ScreenEvent.MouseButtonReleased.Pre event) {
        if (drag == Drag.NONE || event.getButton() != 0 || !canEdit(event.getScreen())) return;
        drag = Drag.NONE;
        WandHudLayout.get().save();
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onChatMouseScrolled(ScreenEvent.MouseScrolled.Pre event) {
        if (!canEdit(event.getScreen())) return;
        WandHudLayout layout = WandHudLayout.get();
        if (layout.hidden()) return;
        Minecraft mc = Minecraft.getInstance();
        int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        if (pickerOpen && Math.hypot((event.getMouseX() - renderedCx) / renderedScale,
                (event.getMouseY() - renderedCy) / renderedScale) <= WandHudPicker.MARGIN) {
            event.setCanceled(true);
            return;
        }
        if (!contains(layout, event.getMouseX(), event.getMouseY(), sw, sh)) return;
        float step = (float) Math.signum(event.getScrollDelta()) * 0.05F;
        layout.resize(layout.requestedWidthScale() + step, layout.requestedHeightScale() + step);
        layout.save();
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onChatClosed(ScreenEvent.Closing event) {
        if (event.getScreen() instanceof ChatScreen) pickerOpen = false;
        if (event.getScreen() instanceof ChatScreen && drag != Drag.NONE) {
            drag = Drag.NONE;
            WandHudLayout.get().save();
        }
    }

    private static boolean canEdit(net.minecraft.client.gui.screens.Screen screen) {
        Minecraft mc = Minecraft.getInstance();
        return screen instanceof ChatScreen && mc.player != null
                && mc.player.getMainHandItem().getItem() instanceof WandItem;
    }

    private static boolean contains(WandHudLayout layout, double mx, double my, int sw, int sh) {
        int x = layout.x(sw, sh), y = layout.y(sw, sh);
        return mx >= x && mx < x + layout.width(sw, sh)
                && my >= y && my < y + layout.height(sw, sh);
    }

    private record Rect(int x, int y, int width, int height) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + width && my >= y && my < y + height;
        }
    }

    private static Rect hideButtonRect(WandHudLayout layout, int sw, int sh) {
        int size = Math.max(13, Math.min(18, Math.round(18 * Math.min(
                layout.width(sw, sh) / (float) WandHudLayout.WIDTH,
                layout.height(sw, sh) / (float) WandHudLayout.HEIGHT))));
        return new Rect(layout.x(sw, sh) + layout.width(sw, sh) - size - 5,
                layout.y(sw, sh) >= size + 2 ? layout.y(sw, sh) - size - 2 : layout.y(sw, sh) + layout.height(sw, sh) + 2, size, size);
    }

    private static Rect restoreButtonRect(WandHudLayout layout, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        String label = fit(mc, WheelI18n.tr("rotten_ruins.wand_hud.show"), sw - 28);
        int width = mc.font.width(label) + 18;
        int right = layout.x(sw, sh) + layout.width(sw, sh);
        return new Rect(Math.max(4, Math.min(sw - width - 4, right - width)),
                layout.y(sw, sh), width, 18);
    }

    private static void drawButton(GuiGraphics gui, Rect rect, boolean hovered, String text) {
        gui.blitNineSliced(WIDGETS, rect.x, rect.y, rect.width, rect.height,
                2, 3, 200, 20, 0, hovered ? 86 : 66);
        gui.drawCenteredString(Minecraft.getInstance().font, text,
                rect.x + rect.width / 2, rect.y + (rect.height - 8) / 2, 0xFFFFFFFF);
    }

    private static void drawHideButton(GuiGraphics gui, Rect rect, boolean hovered) {
        drawButton(gui, rect, hovered, "-");
    }

    private static void drawRestoreButton(GuiGraphics gui, WandHudLayout layout,
                                          int sw, int sh, double mouseX, double mouseY) {
        Rect rect = restoreButtonRect(layout, sw, sh);
        drawButton(gui, rect, rect.contains(mouseX, mouseY),
                "+ " + fit(Minecraft.getInstance(), WheelI18n.tr("rotten_ruins.wand_hud.show"), sw - 28));
    }

    private static void renderWandStatus(GuiGraphics gui, WandItem wand,
                                         boolean chatControls, boolean editing,
                                         double mouseX, double mouseY) {
        Minecraft mc = Minecraft.getInstance();
        WandHudLayout layout = WandHudLayout.get();
        int sw = gui.guiWidth(), sh = gui.guiHeight();
        int x = layout.x(sw, sh), y = layout.y(sw, sh);
        int size = layout.width(sw, sh);
        long now = Util.getMillis();
        boolean fresh = lastFrameMs == 0 || now - lastFrameMs > 750 || lastWorld != mc.level;
        float dt = fresh ? 1 / 60.0F : Math.min(0.1F, (now - lastFrameMs) / 1000.0F);
        if (fresh) {
            hudSize = new WandHudMotion.Spring();
            hudSize.value = size;
            pickerOpen = false;
            pickerExpansion = new WandHudMotion.Spring();
        }
        lastFrameMs = now;
        lastWorld = mc.level;
        if (drag == Drag.RESIZE) hudSize.value = size;
        else hudSize.step(size, dt);
        float scale = hudSize.value / WandHudLayout.WIDTH;
        if (!chatControls || mc.player.getMainHandItem() != pickerWand) pickerOpen = false;
        pickerExpansion.step(pickerOpen ? 1 : 0, dt);
        float cx = WandHudPicker.safeCenter(x + 11 * scale, sw, scale, pickerExpansion.value);
        float cy = WandHudPicker.safeCenter(y + 11 * scale, sh, scale, pickerExpansion.value);
        renderedCx = cx; renderedCy = cy; renderedScale = scale;
        WandHudGeometry.Target target = chatControls && !pickerOpen && drag == Drag.NONE
                && !hideButtonRect(layout, sw, sh).contains(mouseX, mouseY)
                ? WandSlot.target((mouseX - cx) / scale + 11, (mouseY - cy) / scale + 11)
                : WandHudGeometry.Target.NONE;
        ItemStack held = mc.player.getMainHandItem();
        int playerMana = WheelData.mana(), maxMana = WheelData.maxMana();
        int wandMana = wand.mana(held), capacity = wand.capacity();
        SpellInventory pool = MagicHandle.getPool(mc.player);
        ItemStack selected = MagicHandle.selectedSpell(mc.player);
        if (pool != null && WheelClientState.phase() == WheelClientState.Phase.MAINTAINING
                && pool.isValidSlot(WheelClientState.poolSlot())) {
            selected = pool.getStackInSlot(WheelClientState.poolSlot());
        }
        IMagicBaseItem spell = MagicStats.spellOf(selected);
        float playerFraction = maxMana > 0 ? Math.min(1.0F, Math.max(0, playerMana / (float) maxMana)) : 0;
        float reserveFraction = capacity > 0 ? Math.min(1.0F, Math.max(0, wandMana / (float) capacity)) : 0;
        float cooldown = spell == null ? 0 : cooldownFraction(mc, pool, selected);
        WheelData.Slot[] quickSlots = chatControls && (pickerOpen || pickerExpansion.value > 0.02F)
                ? pickerSlots() : new WheelData.Slot[0];
        int quickHover = pickerOpen ? WandHudPicker.hit((mouseX - cx) / scale, (mouseY - cy) / scale,
                pickerIndices(quickSlots), pickerExpansion.value) : -1;
        gui.pose().pushPose();
        gui.pose().translate(cx - 11 * scale, cy - 11 * scale, 0);
        gui.pose().scale(scale, scale, 1);
        gui.pose().pushPose();
        gui.pose().translate(11, 11, 0);
        drawSlot(gui, spell == null ? 0 : WheelData.argb(spell.getMagicType(), 1),
                target == WandHudGeometry.Target.ICON);
        gui.pose().popPose();
        WandSlot.Fill fill = (left, top, width, height, color) ->
                gui.fill(left, top, left + width, top + height, color);
        // The east quick-select node occupies the resource bars while expanded.
        if (!pickerOpen && pickerExpansion.value < 0.02F) {
            WandSlot.bars(fill, playerFraction, reserveFraction);
        }
        if (spell != null) {
            gui.renderItem(selected, 3, 3);
            gui.pose().translate(0, 0, 200);
            WandSlot.cooldown(fill, cooldown);
        } else {
            gui.drawString(mc.font, "?", 8, 7, WheelRenderer.TEXT_FAINT, false);
        }
        gui.pose().popPose();
        if (chatControls && pickerExpansion.value > 0.02F) {
            renderPicker(gui, quickSlots, quickHover, cx, cy, scale);
        }
        if (editing && !pickerOpen && pickerExpansion.value < 0.02F) {
            gui.fill(x + size - 11, y + layout.height(sw, sh) - 4, x + size - 3, y + layout.height(sw, sh) - 3, 0xFFFFFFFF);
            gui.fill(x + size - 4, y + layout.height(sw, sh) - 11, x + size - 3, y + layout.height(sw, sh) - 3, 0xFFFFFFFF);
        }
        String readoutDetail = "";
        if (quickHover >= 0) {
            readoutDetail = WheelI18n.tr("rotten_ruins.wand_hud.picker_select", quickSlots[quickHover].name());
        } else if (pickerOpen && pickerIndices(quickSlots).length == 0) {
            readoutDetail = WheelI18n.tr("rotten_ruins.wand_hud.picker_empty");
        } else if (pickerOpen) {
            readoutDetail = spell == null ? WheelI18n.tr("rotten_ruins.wand_hud.no_skill")
                    : selected.getHoverName().getString();
        } else if (target != WandHudGeometry.Target.NONE) {
            readoutDetail = switch (target) {
                case ICON -> spell != null ? selected.getHoverName().getString()
                        : WheelI18n.tr("rotten_ruins.wand_hud.no_skill");
                case PLAYER -> WheelI18n.tr("rotten_ruins.wand_hud.player_mana", playerMana, maxMana);
                case WAND -> capacity > 0 ? WheelI18n.tr("rotten_ruins.wand_hud.element_mana",
                        capacity == WandItem.COMMON_CAPACITY ? WheelI18n.tr("rotten_ruins.wand_hud.common")
                                : WheelData.schoolLabel(wand.getMagicType()), wandMana, capacity)
                        : WheelI18n.tr("rotten_ruins.wand_hud.no_reserve");
                default -> "";
            };
        }
        if (chatControls && !readoutDetail.isEmpty()) {
            drawReadout(gui, cx, cy, scale, readoutDetail);
        }
    }

    private static void drawReadout(GuiGraphics gui, float cx, float cy, float scale, String detail) {
        Minecraft mc = Minecraft.getInstance();
        String hint = WheelI18n.tr(pickerOpen ? "rotten_ruins.wand_hud.picker_hint"
                : "rotten_ruins.wand_hud.chat_hint");
        int width = Math.min(gui.guiWidth() - 20, Math.max(mc.font.width(detail), mc.font.width(hint)));
        int gap = Math.round((pickerOpen ? 76 : 48) * scale) + 6;
        int x = Math.round(cx) + gap;
        if (x + width > gui.guiWidth() - 6) x = Math.round(cx) - gap - width;
        int y = Math.round(cy) - 10;
        if (x < 6) {
            x = Math.round(cx) - width / 2;
            int offset = pickerOpen ? gap : Math.round(11 * scale) + 8;
            y = Math.round(cy) - offset - 24;
            if (y < 6) y = Math.round(cy) + offset;
        }
        x = Math.max(6, Math.min(gui.guiWidth() - width - 6, x));
        y = Math.max(6, Math.min(gui.guiHeight() - 30, y));
        gui.renderTooltip(mc.font, java.util.List.of(Component.literal(fit(mc, detail, width)),
                Component.literal(fit(mc, hint, width)).withStyle(net.minecraft.ChatFormatting.GRAY)),
                java.util.Optional.empty(), x - 12, y + 12);
    }

    private static WheelData.Slot[] pickerSlots() {
        return WheelData.page(pickerPage);
    }

    private static int[] pickerIndices(WheelData.Slot[] slots) {
        Minecraft mc = Minecraft.getInstance();
        SpellInventory pool = mc.player == null ? null : MagicHandle.getPool(mc.player);
        int selected = pool == null ? -1 : pool.getSelectedSlot();
        return java.util.stream.IntStream.range(0, slots.length)
                .filter(i -> slots[i].occupied() && slots[i].active() && slots[i].poolSlot() != selected).toArray();
    }

    private static void renderPicker(GuiGraphics gui, WheelData.Slot[] slots, int hovered,
                                     float cx, float cy, float scale) {
        for (int index : pickerIndices(slots)) {
            WandHudPicker.Point point = WandHudPicker.position(index, pickerExpansion.value);
            int x = Math.round(cx + point.x() * scale);
            int y = Math.round(cy + point.y() * scale);
            gui.pose().pushPose();
            gui.pose().translate(x, y, 0);
            gui.pose().scale(scale, scale, 1);
            drawSlot(gui, WheelData.argb(slots[index].type(), 1), index == hovered);
            if (index == hovered) gui.blit(WIDGETS, -12, -12, 0, 22, 24, 22);
            gui.renderItem(slots[index].stack(), -8, -8);
            gui.pose().translate(0, 0, 200);
            WandSlot.cooldown((left, top, w, h, color) ->
                    gui.fill(left - 11, top - 11, left + w - 11, top + h - 11, color),
                    slots[index].cooldownFrac());
            gui.pose().popPose();
        }
    }

    private static void drawSlot(GuiGraphics gui, int tint, boolean hovered) {
        gui.blit(WIDGETS, -11, -11, 0, 0, 11, 22);
        gui.blit(WIDGETS, 0, -11, 171, 0, 11, 22);
        if (tint != 0) {
            WandSlot.glow((x, y, w, h, color) -> gui.fill(x, y, x + w, y + h, color), tint, hovered);
        }
    }

    private static float cooldownFraction(Minecraft mc, SpellInventory pool, ItemStack selected) {
        if (pool == null) return 0;
        int remaining = pool.getCooldownRemaining(MagicStats.magicId(selected));
        if (remaining <= 0) return 0;
        int duration = MagicStats.cooldownTicks(mc.player, selected);
        return Math.min(1, Math.max(0, (remaining - mc.getFrameTime()) / Math.max(1.0F, duration)));
    }

    private static String fit(Minecraft mc, String text, int maxWidth) {
        maxWidth = Math.max(mc.font.width("…") + 1, maxWidth);
        return mc.font.width(text) <= maxWidth ? text
                : mc.font.plainSubstrByWidth(text, maxWidth - mc.font.width("…")) + "…";
    }

}
