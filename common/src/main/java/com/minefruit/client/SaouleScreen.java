package com.minefruit.client;

import com.minefruit.client.Ui.Size;
import com.minefruit.client.UiButton.Look;
import com.minefruit.net.SaouleAnswerPayload;
import com.minefruit.net.SaouleLinePayload;
import dev.architectury.networking.NetworkManager;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;

import java.util.List;

/** Talk with Femme Saoule: her line writes itself above the answers, the world stays visible. */
public final class SaouleScreen extends Screen {
    private static final int WINE = 0xD93A7F;
    private static final int WIDTH = 260;
    private static final int HEIGHT = 74;
    private static final int LETTERS_PER_SECOND = 45;

    private final int entityId;
    private Component line;
    private int price;
    private List<FormattedCharSequence> rows = List.of();
    private long saidAt;
    private int left;
    private int top;
    private UiButton buy;

    private SaouleScreen(SaouleLinePayload payload) {
        super(Component.translatable("entity.minefruit.femme_saoule"));
        entityId = payload.entityId();
        hear(payload);
    }

    public static void show(SaouleLinePayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof SaouleScreen open && open.entityId == payload.entityId()) {
            open.hear(payload);
            open.layout();
        } else if (mc.screen == null) {
            mc.setScreen(new SaouleScreen(payload));
        }
    }

    private void hear(SaouleLinePayload payload) {
        line = payload.line();
        price = payload.price();
        saidAt = Util.getMillis();
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = height - HEIGHT - 50;
        int y = top + HEIGHT - 24;
        addRenderableWidget(new UiButton(Look.PILL, left + 10, y, 56, 16, Component.translatable("saoule.minefruit.answer.talk"), () -> answer(false)).accent(WINE));
        buy = addRenderableWidget(new UiButton(Look.PILL, left + 70, y, 120, 16, Component.empty(), () -> answer(true)).accent(WINE));
        buy.setTooltip(Tooltip.create(Component.translatable("tooltip.minefruit.oblivion_wine")));
        addRenderableWidget(new UiButton(Look.PILL, left + 194, y, 56, 16, Component.translatable("saoule.minefruit.answer.leave"), this::onClose).accent(WINE));
        layout();
    }

    private void layout() {
        rows = font.split(Ui.styled(line, Size.NORMAL), WIDTH - 24);
        buy.setMessage(Component.translatable("saoule.minefruit.answer.buy", price));
    }

    private void answer(boolean buy) {
        NetworkManager.sendToServer(new SaouleAnswerPayload(entityId, buy));
    }

    @Override
    public void tick() {
        Entity npc = minecraft.level.getEntity(entityId);
        if (npc == null || !minecraft.player.canInteractWithEntity(npc.getBoundingBox(), 3.0)) {
            onClose();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        saidAt = 0;                                             // a click beside the answers shows the whole line
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Ui.card(g, left, top, WIDTH, HEIGHT);
        g.fill(left + 10, top + 9, left + 12, top + 19, 0xFF000000 | WINE);
        Ui.text(g, title, left + 17, top + 10, Size.NORMAL, Ui.WHITE);
        int letters = (int) Math.min(Integer.MAX_VALUE, (Util.getMillis() - saidAt) * LETTERS_PER_SECOND / 1000);
        for (int i = 0; i < rows.size() && letters > 0; i++) {
            int[] rest = {letters};
            FormattedCharSequence row = rows.get(i);
            g.drawString(font, (FormattedCharSequence) sink -> row.accept((at, style, letter) -> rest[0]-- > 0 && sink.accept(at, style, letter)),
                    left + 12, top + 26 + i * 11, Ui.WHITE, false);
            letters = rest[0];
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
