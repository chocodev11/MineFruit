package com.minefruit.client;

import com.minefruit.client.Ui.Size;
import com.minefruit.client.UiButton.Look;
import com.minefruit.client.render.HakiLooks;
import com.minefruit.haki.HakiColor;
import com.minefruit.haki.HakiManager;
import com.minefruit.level.StatMath;
import com.minefruit.net.AllocateStatPayload;
import com.minefruit.net.BountyTopPayload;
import com.minefruit.net.RequestBountyTopPayload;
import com.minefruit.net.SetHakiColorPayload;
import com.minefruit.net.SetStylePayload;
import com.minefruit.net.ToggleHakiPayload;
import com.minefruit.net.TogglePvpPayload;
import com.minefruit.style.StyleId;
import dev.architectury.networking.NetworkManager;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Window with a side bar: stats, fighting styles, auras and the bounty board. */
public class MineFruitMenuScreen extends Screen {
    private static final String[] TABS = {"stats", "styles", "haki", "bounty"};
    private static final String[] STAT_KEYS = {"melee", "defense", "sword", "ranged", "fruit"};
    private static final String[] AURA_KEYS = {"armor", "sense", "dominion"};
    private static final int[] AURA_TIERS = {3, 3, 1};           // highest tier HakiManager gives
    private static final int[] MEDALS = {0xFFC24B, 0xC9D6E6, 0xD08A52};
    private static final int HEIGHT = 208;
    private static final int SIDE = 88;

    private int activeTab;
    private int left;
    private int top;
    private int windowWidth;
    private int inner;              // x of the content
    private int innerWidth;
    private final long openedAt = Util.getMillis();
    private final List<List<AbstractWidget>> pages = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());

    public MineFruitMenuScreen() {
        super(Component.translatable("screen.minefruit.menu"));
    }

    @Override
    protected void init() {
        pages.forEach(List::clear);
        windowWidth = Math.min(360, width - 8);
        left = (width - windowWidth) / 2;
        top = (height - HEIGHT) / 2;
        inner = left + SIDE + 8;
        innerWidth = windowWidth - SIDE - 16;

        for (int i = 0; i < TABS.length; i++) {
            final int tab = i;
            addRenderableWidget(new UiButton(Look.TAB, left + 6, top + 34 + i * 23, SIDE - 12, 20,
                    Component.translatable("screen.minefruit.tab." + TABS[i]), () -> switchTab(tab))
                    .selectedWhen(() -> activeTab == tab));
        }

        int[] amounts = {1, 5, 10};
        for (int i = 0; i < STAT_KEYS.length; i++) {
            final int stat = i;
            for (int k = 0; k < amounts.length; k++) {
                final int amount = amounts[k];
                page(0, new UiButton(Look.PILL, inner + innerWidth - 83 + k * 26, statY(i) + 8, 24, 13, Component.literal("+" + amount),
                        () -> NetworkManager.sendToServer(new AllocateStatPayload(stat, amount))));
            }
        }

        int tile = (innerWidth - 12) / 3;
        for (int i = 0; i < StyleId.ALL.size(); i++) {
            StyleId style = StyleId.ALL.get(i);
            page(1, new UiButton(Look.TILE, inner + i % 3 * (tile + 6), top + 34 + i / 3 * 42, tile, 38,
                    Component.translatable("style.minefruit." + style.id), () -> NetworkManager.sendToServer(new SetStylePayload(style.id)))
                    .detail(() -> styleDetail(style.id)).selectedWhen(() -> style.id.equals(ClientState.activeStyle)));
        }

        int[] auraTypes = {HakiManager.TYPE_ARM, HakiManager.TYPE_OBS, HakiManager.TYPE_CON};
        for (int i = 0; i < auraTypes.length; i++) {
            final int type = auraTypes[i];
            final int index = i;
            boolean burst = i == 2;
            page(2, new UiButton(burst ? Look.PILL : Look.SWITCH, inner + innerWidth - (burst ? 54 : 36), auraY(i) + (burst ? 17 : 18), burst ? 46 : 28, burst ? 16 : 14,
                    burst ? Component.translatable("screen.minefruit.burst") : Component.translatable("aura.minefruit." + AURA_KEYS[i]),
                    () -> NetworkManager.sendToServer(new ToggleHakiPayload(type)))
                    .selectedWhen(() -> index == 0 ? ClientState.armActive : index == 1 && ClientState.obsActive));
        }
        HakiColor[] colors = HakiColor.values();
        for (int i = 0; i < colors.length; i++) {
            final HakiColor color = colors[i];
            page(2, new UiButton(Look.DOT, inner + innerWidth - 8 - (colors.length - i) * 14 + 2, auraY(0) + 34, 12, 12, Component.translatable(color.key()),
                    () -> NetworkManager.sendToServer(new SetHakiColorPayload(color.ordinal())))
                    .accent(color.rgb).selectedWhen(() -> HakiLooks.get(minecraft.player.getUUID()).color() == color));
        }
        page(3, new UiButton(Look.SWITCH, inner + innerWidth - 28, top + 12, 28, 14, Component.literal("PvP"),
                () -> NetworkManager.sendToServer(new TogglePvpPayload())).selectedWhen(() -> ClientState.pvp));
        updateWidgets();
    }

    private void page(int tab, UiButton button) {
        pages.get(tab).add(addRenderableWidget(button));
    }

    private static Component styleDetail(String style) {
        Integer mastery = ClientState.unlockedStyles.get(style);
        return mastery == null ? Component.translatable("screen.minefruit.aura_locked") : Component.translatable("screen.minefruit.mastery", mastery);
    }

    private int statY(int i) {
        return top + 34 + i * 33;
    }

    private int auraY(int i) {
        return top + 34 + i * 55;
    }

    private void switchTab(int tab) {
        activeTab = tab;
        if (tab == 3) {
            NetworkManager.sendToServer(new RequestBountyTopPayload());
        }
        updateWidgets();
    }

    private void updateWidgets() {
        for (int tab = 0; tab < pages.size(); tab++) {
            for (AbstractWidget widget : pages.get(tab)) {
                widget.visible = tab == activeTab;
            }
        }
        pages.get(0).forEach(b -> b.active = ClientState.unspent > 0);
        int[] tiers = {ClientState.armTier, ClientState.obsTier, ClientState.conTier};
        for (int i = 0; i < tiers.length; i++) {
            pages.get(2).get(i).active = tiers[i] > 0;
        }
        pages.get(2).subList(tiers.length, pages.get(2).size()).forEach(b -> b.active = ClientState.armTier > 0);
        for (int i = 0; i < StyleId.ALL.size(); i++) {
            pages.get(1).get(i).active = ClientState.unlockedStyles.containsKey(StyleId.ALL.get(i).id);
        }
    }

    /** Everything below the widgets, which the screen draws afterwards. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        updateWidgets();
        float open = Mth.clamp((Util.getMillis() - openedAt) / 160.0f, 0.0f, 1.0f);
        g.fill(0, 0, width, height, Ui.alpha(0x05080D, 0.55f * open));
        Ui.card(g, left, top, windowWidth, HEIGHT);
        g.fill(left + SIDE, top + 8, left + SIDE + 1, top + HEIGHT - 8, 0x16FFFFFF);
        g.fill(left + 9, top + 10, left + 11, top + 21, 0xFF000000 | Ui.ACCENT);
        Ui.text(g, title, left + 16, top + 11, Size.NORMAL, Ui.WHITE);

        PlayerFaceRenderer.draw(g, minecraft.player.getSkin(), left + 9, top + HEIGHT - 26, 17);
        Ui.fitted(g, minecraft.player.getName(), left + 30, top + HEIGHT - 27, SIDE - 34, Size.SMALL, Ui.WHITE);
        Ui.text(g, "Lv. " + ClientState.level, left + 30, top + HEIGHT - 18, Size.SMALL, Ui.MUTED);

        Ui.text(g, Component.translatable("screen.minefruit.tab." + TABS[activeTab]), inner, top + 14, Size.TITLE, Ui.WHITE);
        switch (activeTab) {
            case 0 -> renderStats(g);
            case 1 -> {
            }
            case 2 -> renderAuras(g);
            default -> renderBounty(g);
        }
    }

    private void renderStats(GuiGraphics g) {
        Component points = Component.translatable("screen.minefruit.points", ClientState.unspent);
        int w = Ui.width(points, Size.SMALL) + 12;
        Ui.round(g, inner + innerWidth - w, top + 12, w, 13, ClientState.unspent > 0 ? 0xFF000000 | Ui.ACCENT : 0x22FFFFFF);
        Ui.text(g, points, inner + innerWidth - w + 6, top + 14, Size.SMALL, Ui.WHITE);
        for (int i = 0; i < STAT_KEYS.length; i++) {
            int value = ClientState.stats[i];
            int y = statY(i);
            Ui.row(g, inner, y, innerWidth, 29);
            int end = inner + innerWidth - 91;
            Ui.text(g, Component.translatable("stat.minefruit." + STAT_KEYS[i]), inner + 9, y + 6, Size.NORMAL, Ui.WHITE);
            Ui.right(g, String.valueOf(value), end, y + 6, Size.NORMAL, Ui.WHITE);
            String bonus = i == 1 ? String.format(Locale.ROOT, "-%d%%", Math.round(StatMath.defenseReduction(value) * 100.0))
                    : String.format(Locale.ROOT, "x%.2f", StatMath.damageMult(value));
            Ui.text(g, bonus, inner + 9, y + 16, Size.SMALL, Ui.MUTED);
            Ui.bar(g, inner + 38, y + 20, end - inner - 38, 3, value / 300.0f, Ui.ACCENT);
        }
    }

    private void renderAuras(GuiGraphics g) {
        int[] tiers = {ClientState.armTier, ClientState.obsTier, ClientState.conTier};
        for (int i = 0; i < AURA_KEYS.length; i++) {
            int y = auraY(i);
            boolean known = tiers[i] > 0;
            Ui.row(g, inner, y, innerWidth, 50);
            g.fill(inner, y + 10, inner + 2, y + 40, known ? 0xFF000000 | Ui.ACCENT : 0x33FFFFFF);
            Ui.text(g, Component.translatable("aura.minefruit." + AURA_KEYS[i]), inner + 9, y + 10, Size.NORMAL, known ? Ui.WHITE : Ui.MUTED);
            Ui.text(g, known ? Component.translatable("screen.minefruit.tier", tiers[i]) : Component.translatable("screen.minefruit.aura_locked"), inner + 9, y + 21, Size.SMALL, Ui.MUTED);
            for (int k = 0; k < AURA_TIERS[i]; k++) {
                Ui.bar(g, inner + 9 + k * 15, y + 36, 12, 3, k < tiers[i] ? 1 : 0, Ui.ACCENT);
            }
        }
    }

    private void renderBounty(GuiGraphics g) {
        Ui.right(g, "PvP", inner + innerWidth - 34, top + 15, Size.NORMAL, ClientState.pvp ? Ui.WHITE : Ui.MUTED);
        Ui.row(g, inner, top + 34, innerWidth, 30);
        Ui.text(g, String.format(Locale.ROOT, "%,d", ClientState.bounty), inner + 9, top + 46, Size.TITLE, 0xFF000000 | Ui.GOLD);
        Ui.right(g, ClientState.rank, inner + innerWidth - 9, top + 45, Size.NORMAL, Ui.WHITE);

        List<BountyTopPayload.Entry> board = ClientState.bountyTop;
        if (board.isEmpty()) {
            Ui.centered(g, Component.translatable("screen.minefruit.bounty_empty"), inner + innerWidth / 2, top + 120, Size.NORMAL, Ui.MUTED);
            return;
        }
        for (int i = 0; i < Math.min(7, board.size()); i++) {
            BountyTopPayload.Entry e = board.get(i);
            int y = top + 69 + i * 19;
            int color = i < MEDALS.length ? MEDALS[i] : 0x93A1B3;
            Ui.row(g, inner, y, innerWidth, 17);
            Ui.text(g, "#" + (i + 1), inner + 8, y + 4, Size.NORMAL, 0xFF000000 | color);
            Ui.text(g, e.name(), inner + 30, y + 4, Size.NORMAL, Ui.WHITE);
            Ui.text(g, e.rank(), inner + 36 + Ui.width(e.name(), Size.NORMAL), y + 4, Size.SMALL, Ui.MUTED);
            Ui.right(g, String.format(Locale.ROOT, "%,d", e.bounty()), inner + innerWidth - 8, y + 4, Size.NORMAL, 0xFF000000 | Ui.GOLD);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
