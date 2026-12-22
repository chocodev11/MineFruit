package com.minefruit.client;

import com.minefruit.client.Ui.Size;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Button of the menu in one of five looks, with a short fade on hover and selection. */
public final class UiButton extends AbstractButton {
    public enum Look { TAB, PILL, TILE, SWITCH, DOT }

    private final Look look;
    private final Runnable action;
    private Supplier<Component> detail;
    private int accent = Ui.ACCENT;
    private BooleanSupplier selected = () -> false;
    private float hover;
    private float on;

    public UiButton(Look look, int x, int y, int w, int h, Component label, Runnable action) {
        super(x, y, w, h, label);
        this.look = look;
        this.action = action;
    }

    /** Second line of a tile. */
    public UiButton detail(Supplier<Component> detail) {
        this.detail = detail;
        return this;
    }

    public UiButton accent(int accent) {
        this.accent = accent;
        return this;
    }

    public UiButton selectedWhen(BooleanSupplier selected) {
        this.selected = selected;
        return this;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float step = Math.min(1.0f, Minecraft.getInstance().getTimer().getRealtimeDeltaTicks() * 0.45f);
        hover = Mth.lerp(step, hover, active && isHoveredOrFocused() ? 1 : 0);
        on = Mth.lerp(step, on, selected.getAsBoolean() ? 1 : 0);
        int x = getX();
        int y = getY();
        int middle = y + (height - 8) / 2;
        int color = !active ? Ui.FAINT : Ui.WHITE;
        switch (look) {
            case TAB -> {
                Ui.round(g, x, y, width, height, Ui.alpha(0xFFFFFF, 0.09f * hover * (1 - on)));
                Ui.round(g, x, y, width, height, Ui.alpha(accent, on));
                Ui.text(g, getMessage(), x + 9, middle, Size.NORMAL, color);
            }
            case PILL -> {
                Ui.round(g, x, y, width, height, active ? Ui.alpha(accent, 0.78f + 0.22f * hover) : 0x22FFFFFF);
                Ui.centered(g, getMessage(), x + width / 2, y + (height - 9) / 2, Size.SMALL, color);
            }
            case TILE -> {
                Ui.row(g, x, y, width, height);
                Ui.round(g, x, y, width, height, Ui.alpha(0xFFFFFF, 0.07f * hover));
                Ui.round(g, x, y, width, height, Ui.alpha(accent, on));
                Ui.fitted(g, getMessage(), x + 8, y + 9, width - 12, Size.NORMAL, color);
                Ui.fitted(g, detail.get(), x + 8, y + 20, width - 12, Size.SMALL, !active ? Ui.FAINT : on > 0.5f ? Ui.WHITE : Ui.MUTED);
            }
            case SWITCH -> {
                Ui.round(g, x, y, width, height, 0x33FFFFFF);
                Ui.round(g, x, y, width, height, Ui.alpha(accent, on));
                int knob = height - 4;
                Ui.round(g, x + 2 + Math.round((width - 4 - knob) * on), y + 2, knob, knob, active ? 0xFFFFFFFF : Ui.FAINT);
            }
            case DOT -> {
                Ui.round(g, x, y, width, height, Ui.alpha(0xFFFFFF, Math.max(on, 0.45f * hover)));
                Ui.round(g, x + 1, y + 1, width - 2, height - 2, Ui.INK);
                Ui.round(g, x + 2, y + 2, width - 4, height - 4, Ui.alpha(accent, active ? 1.0f : 0.3f));
            }
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
