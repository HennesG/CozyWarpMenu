package me.hennesg.cozywarpmenu.ui.base;

import me.hennesg.cozywarpmenu.config.CozyConfig;
import me.hennesg.cozywarpmenu.render.Anim;
import me.hennesg.cozywarpmenu.render.color.Colors;
import me.hennesg.cozywarpmenu.render.gui.Pixel;
import me.hennesg.cozywarpmenu.render.gui.Ui;
import me.hennesg.cozywarpmenu.ui.sound.UiSounds;
import me.hennesg.cozywarpmenu.ui.style.PixelStyle;
import me.hennesg.cozywarpmenu.ui.theme.Theme;
import me.hennesg.cozywarpmenu.ui.theme.ThemeManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Shared frame of the mod's screens: backdrop fade, the pop-in of the panel, the logo and the theme picker.
 * Subclasses lay out their panel in {@link #drawUi} and draw it inside {@link #popIn}.
 */
public abstract class CozyScreen extends UiScreen {

    private static final float POP_TIME = 0.5f;    // seconds
    private static final float FADE_TIME = 0.25f;
    protected static final float P = PixelStyle.P;

    /** A little warp portal: a ring with a bright core. */
    private static final String[] LOGO = {
            "................", ".....dddddd.....", "...ddaaaaaadd...", "..daaAAAAAAaad..", "..daA......Aad..", ".daA..aaaa..Aad.",
            ".daA.aAAAAa.Aad.", ".daA.aAAAAa.Aad.", ".daA.aAAAAa.Aad.", ".daA.aAAAAa.Aad.", ".daA..aaaa..Aad.", "..daA......Aad..",
            "..daaAAAAAAaad..", "...ddaaaaaadd...", ".....dddddd.....", "................"};
    private static final char[] LOGO_KEYS = {'a', 'A', 'd'};

    private final List<String> themeIds = ThemeManager.available();
    private boolean closing;

    protected CozyScreen(Component title) {
        super(title);
        UiSounds.open();
    }

    /** Translated text of the mod's language files. */
    protected static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    /** Darkened background that fades in. */
    protected void backdrop(GuiGraphicsExtractor g) {
        style().backdrop(g, vw, vh, Anim.clamp01(time() / FADE_TIME));
    }

    /** Draws {@code content} with the opening animation: scales up from below with a small overshoot. */
    protected void popIn(GuiGraphicsExtractor g, float x, float y, float w, float h, Runnable content) {
        float pop = Anim.clamp01(time() / POP_TIME);
        boolean animating = pop < 1f;
        if (animating) {
            float e = Anim.easeOutBack(pop);
            float s = Anim.lerp(0.92f, 1f, e);
            float cx = x + w / 2f, cy = y + h / 2f;
            g.pose().pushMatrix();
            g.pose().translate(cx, cy + (1f - e) * 22f);
            g.pose().scale(s, s);
            g.pose().translate(-cx, -cy);
        }
        try {
            content.run();
        } finally {
            if (animating) g.pose().popMatrix();
        }
    }

    /** Logo tile, name and a subtitle (may be null); the name shrinks until it fits into {@code maxW}. */
    protected void drawBrand(GuiGraphicsExtractor g, float x, float y, float maxW, String subtitle) {
        Theme th = ThemeManager.current();
        float size = 18;
        style().logoBadge(g, x, y, size);
        Pixel.sprite(g, LOGO, x + 1, y + 1, 1f, LOGO_KEYS,
                new int[]{Colors.lerp(th.accent(), 0xFFFFFFFF, 0.5f), 0xFFFFFFFF, th.accent()});

        float tx = x + size + 6;
        float nameSize = 10f;
        while (nameSize > 7f && tx + Ui.textWidth("CozyWarpMenu", nameSize) > x + maxW) nameSize -= 1f;
        if (subtitle == null) {                                   // name alone, centred on the logo
            Ui.text(g, "CozyWarpMenu", tx, y + (size - nameSize) / 2f + 1, Colors.wave(th.accentLight(), .5f, .3f), nameSize, false);
            return;
        }
        Ui.text(g, "CozyWarpMenu", tx, y + 1.5f, Colors.wave(th.accentLight(), .5f, .3f), nameSize, false);
        Ui.text(g, subtitle, tx, y + 11, th.textSecondary(), 5f, false);
    }

    /** Height used by {@link #drawThemePicker}. */
    protected static float themePickerHeight() {
        return 24;
    }

    /** "Theme · Name" and one swatch per theme; {@code y} is the top of the label. */
    protected void drawThemePicker(GuiGraphicsExtractor g, float x, float y, float maxW) {
        Theme th = ThemeManager.current();
        float size = 14, gap = 3;
        Ui.text(g, tr("cozywarpmenu.screen.theme", themeName(ThemeManager.currentId())), x, y, th.textSecondary(), 5f, false);

        float sx = x, sy = y + 10;
        for (String id : themeIds) {
            Theme preview = ThemeManager.peek(id);
            if (preview == null) continue;
            if (sx + size > x + maxW) break;
            boolean selected = id.equals(ThemeManager.currentId());
            float hover = spring("theme#" + id, hoverSound("theme#" + id, hovered(sx, sy - 1, size, size + 1)) ? 1f : 0f, 300f, 20f);
            style().themeSwatch(g, sx, sy, size, preview.panel(), preview.accent(), selected, hover);
            if (clicked(sx, sy - 1, size, size + 1) && !selected) {
                CozyConfig.get().theme = id;
                CozyConfig.save();
                ThemeManager.setTheme(id);
                UiSounds.chime();
            }
            sx += size + gap;
        }
    }

    /** Small pill button such as "ESC"; returns true when clicked. */
    protected boolean chipButton(GuiGraphicsExtractor g, String id, String label, float x, float y, float w, float h) {
        Theme th = ThemeManager.current();
        boolean hover = hoverSound(id, hovered(x, y, w, h));
        float t = anim(id + "#hover", hover ? 1f : 0f, 18f);
        style().chip(g, label, x, y, w, h, Colors.lerp(th.card(), th.hover(), t), Colors.lerp(th.textSecondary(), th.text(), t));
        boolean c = clicked(x, y, w, h);
        if (c) UiSounds.click();
        return c;
    }

    private static String themeName(String id) {
        return Component.translatableWithFallback("cozywarpmenu.theme." + id, ThemeManager.displayName(id)).getString();
    }

    /** Plays the close sound once; subclasses that replace onClose call this. */
    protected void closeSound() {
        if (closing) return;
        closing = true;
        UiSounds.close();
    }

    @Override
    public void onClose() {
        closeSound();
        super.onClose();
    }
}
