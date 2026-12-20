package org.bytechen.rottenruins.compat.jade;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec2;
import org.bytechen.rottenruins.api.anomaly.AnomalyType;
import org.bytechen.rottenruins.client.gui.AnomalyHud;
import snownee.jade.api.ui.Element;

final class AnomalyIconElement extends Element {
    private final AnomalyType type;

    AnomalyIconElement(AnomalyType type) {
        this.type = type;
    }

    @Override
    public Vec2 getSize() {
        return new Vec2(6.0F, 7.0F);
    }

    @Override
    public void render(GuiGraphics graphics, float x, float y, float alpha, float z) {
        AnomalyHud.renderIcon(graphics, type, x, y + 1.0F, alpha);
    }
}
