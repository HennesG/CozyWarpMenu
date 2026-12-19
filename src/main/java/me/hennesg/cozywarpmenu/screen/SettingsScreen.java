package me.hennesg.cozywarpmenu.screen;

import me.hennesg.cozywarpmenu.config.CozyConfig;
import me.hennesg.cozywarpmenu.render.color.Colors;
import me.hennesg.cozywarpmenu.render.gui.Pixel;
import me.hennesg.cozywarpmenu.render.gui.Ui;
import me.hennesg.cozywarpmenu.render.text.Text;
import me.hennesg.cozywarpmenu.ui.base.CozyScreen;
import me.hennesg.cozywarpmenu.ui.sound.UiSounds;
import me.hennesg.cozywarpmenu.ui.theme.Theme;
import me.hennesg.cozywarpmenu.ui.theme.ThemeManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Settings in the HermannV4 layout: sidebar with logo, pages and theme picker, cards with switches on the right. */
public class SettingsScreen extends CozyScreen {

    private static final float PAGE_IN = 0.22f;

    private record Page(String key, ItemStack icon) {}

    private static final List<Page> PAGES = List.of(
            new Page("general", new ItemStack(Items.COMPASS)),
            new Page("warps", new ItemStack(Items.ENDER_PEARL)));

    private final Screen parent;
    private int page;
    private long pageChangedAt;

    private float panelX, panelY, panelW, panelH, sideW, navX, navW, mainX, mainY, mainW, mainBottom;

    public SettingsScreen(Screen parent) {
        super(Component.translatable("cozywarpmenu.settings.title"));
        this.parent = parent;
    }

    private void layout() {
        panelH = Math.round(vh * 0.82f);
        panelW = Math.round(Math.min(vw * 0.84f, panelH * 1.49f));
        panelX = Math.round((vw - panelW) / 2f);
        panelY = Math.round((vh - panelH) / 2f);
        sideW = Math.max(112, Math.round(panelW * 0.235f));
        navX = panelX + P + 8;
        navW = sideW - 16;
        mainX = panelX + P + sideW + P + 14;
        mainY = panelY + 12;
        mainW = panelX + panelW - 14 - mainX;
        mainBottom = panelY + panelH - 10;
    }

    @Override
    protected void drawUi(GuiGraphicsExtractor g, float partialTick) {
        backdrop(g);
        layout();
        popIn(g, panelX, panelY, panelW, panelH, () -> drawPanel(g));
    }

    private void drawPanel(GuiGraphicsExtractor g) {
        Theme th = ThemeManager.current();
        style().panel(g, panelX, panelY, panelW, panelH);
        style().sidebar(g, panelX, panelY, sideW, panelH, P);
        drawBrand(g, navX + 2, panelY + 11, sideW - 14, tr("cozywarpmenu.settings.subtitle"));
        drawThemePicker(g, navX + 2, panelY + panelH - 8 - themePickerHeight(), navW);

        // ---- navigation; the selection slides as a spring ----
        Ui.text(g, tr("cozywarpmenu.settings.pages"), navX + 2, panelY + 40, th.textSecondary(), 5f, false);
        float entryH = 20, gap = 3, top = panelY + 49;
        float selY = spring("nav#sel", top + page * (entryH + gap), 420f, 30f);
        style().sidebarSelection(g, navX, selY, navW, entryH);
        for (int i = 0; i < PAGES.size(); i++) {
            Page p = PAGES.get(i);
            String label = tr("cozywarpmenu.settings.page." + p.key());
            if (categoryButton(g, p.icon(), "page#" + p.key(), label, navX, top + i * (entryH + gap), navW, entryH, 8f, i == page)
                    && i != page) {
                page = i;
                pageChangedAt = System.nanoTime();
            }
        }

        // ---- page change: slides up a little and fades in under a panel-coloured veil ----
        float pt = Math.min(1f, (System.nanoTime() - pageChangedAt) / 1e9f / PAGE_IN);
        float pe = 1f - (float) Math.pow(1f - pt, 3);
        boolean anim = pe < 1f;
        if (anim) {
            g.pose().pushMatrix();
            g.pose().translate(0f, Math.round((1f - pe) * 21f) / 3f);
        }
        try {
            drawPage(g, th);
        } finally {
            if (anim) g.pose().popMatrix();
        }
        if (anim) Pixel.rect(g, mainX - 2, mainY - 2, mainW + 4, mainBottom - mainY + 4, Colors.withAlpha(th.panel(), 1f - pe));
    }

    private void drawPage(GuiGraphicsExtractor g, Theme th) {
        Page p = PAGES.get(page);
        float titleSize = 14f;
        String title = tr("cozywarpmenu.settings.page." + p.key());
        Ui.text(g, title, mainX, mainY, th.text(), titleSize, false);

        float escW = 19;
        if (chipButton(g, "esc", "ESC", mainX + mainW - escW, mainY + 1, escW, 11)) onClose();

        float dividerY = mainY + Text.height(titleSize) + 5;
        style().headerDivider(g, mainX, dividerY, mainW);

        CozyConfig c = CozyConfig.get();
        float y = dividerY + 9;
        if (p.key().equals("general")) {
            y = toggleCard(g, "enabled", y, () -> c.enabled, v -> c.enabled = v);
            y = toggleCard(g, "sounds", y, () -> c.sounds, v -> c.sounds = v);
            y = toggleCard(g, "debug", y, () -> c.debug, v -> c.debug = v);
        } else {
            y = toggleCard(g, "seasonalJerry", y, () -> c.seasonalJerry, v -> c.seasonalJerry = v);
            y = toggleCard(g, "hideUnobtainable", y, () -> c.hideUnobtainable, v -> c.hideUnobtainable = v);
            y = toggleCard(g, "greyLockedWarps", y, () -> c.greyLockedWarps, v -> c.greyLockedWarps = v);
            resetLockedCard(g, y, th);
        }
    }

    /** A card with title, description and a switch. Returns the y of the next card. */
    private float toggleCard(GuiGraphicsExtractor g, String key, float y, Supplier<Boolean> get, Consumer<Boolean> set) {
        Theme th = ThemeManager.current();
        float h = 30;
        float hover = anim("card#" + key, hovered(mainX, y, mainW, h) ? 1f : 0f, 18f);
        style().card(g, mainX, y, mainW, h, hover);
        Ui.text(g, tr("cozywarpmenu.option." + key), mainX + 10, y + 7, th.text(), 8f, false);
        Ui.text(g, tr("cozywarpmenu.option." + key + ".desc"), mainX + 10, y + 18, th.textSecondary(), 5f, false);
        float tw = 22, tho = 12;
        boolean before = get.get();
        boolean after = toggle(g, "toggle#" + key, mainX + mainW - 10 - tw, y + (h - tho) / 2f, tw, tho, before);
        if (after != before) {
            set.accept(after);
            CozyConfig.save();
        }
        return y + h + 5;
    }

    private void resetLockedCard(GuiGraphicsExtractor g, float y, Theme th) {
        CozyConfig c = CozyConfig.get();
        float h = 30;
        style().card(g, mainX, y, mainW, h, 0f);
        Ui.text(g, tr("cozywarpmenu.option.lockedWarps"), mainX + 10, y + 7, th.text(), 8f, false);
        Ui.text(g, tr("cozywarpmenu.option.lockedWarps.desc", c.lockedWarps.size()), mainX + 10, y + 18, th.textSecondary(), 5f, false);
        String label = tr("cozywarpmenu.option.lockedWarps.reset");
        float bw = Text.width(label, 8f) + 16, bh = 16;
        if (!c.lockedWarps.isEmpty() && button(g, "resetLocked", label, mainX + mainW - 10 - bw, y + (h - bh) / 2f, bw, bh)) {
            c.lockedWarps.clear();
            CozyConfig.save();
            UiSounds.remove();
        }
    }

    @Override
    public void onClose() {
        if (parent != null) {
            UiSounds.close();
            Minecraft.getInstance().setScreenAndShow(parent);
        } else {
            super.onClose();
        }
    }
}
