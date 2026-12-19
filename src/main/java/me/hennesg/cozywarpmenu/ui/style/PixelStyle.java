package me.hennesg.cozywarpmenu.ui.style;

import me.hennesg.cozywarpmenu.ui.theme.Theme;
import me.hennesg.cozywarpmenu.ui.theme.ThemeManager;
import me.hennesg.cozywarpmenu.render.color.Colors;
import me.hennesg.cozywarpmenu.render.gui.Pixel;
import me.hennesg.cozywarpmenu.render.gui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * "Smooth Pixel Art" aus dem Entwurf (Variante A): gestufte Ecken, Bevel-Kanten, harte Schatten
 * und die Pixel-Schrift. Bewegung bleibt weich, die Formen sind pixelig.
 *
 * Ein Kunst-Pixel ist {@link #P} virtuelle Einheiten groß (bei 1080p drei Bildschirmpixel).
 */
public final class PixelStyle implements UiStyle {

    /** Größe eines Kunst-Pixels in virtuellen Einheiten. */
    public static final float P = 1f;
    /** Harter Schatten unter dem Panel. */
    private static final float PANEL_DROP = 4f;

    private static final int DARK_EDGE = 0x40000000;   // Schattenkante unten / innen
    private static final int DARKER_EDGE = 0x59000000;

    private static Theme t() {
        return ThemeManager.current();
    }

    @Override
    public boolean pixelFont() {
        return true;
    }

    // ======================= Rahmen und Flächen =======================

    @Override
    public void backdrop(GuiGraphicsExtractor g, float w, float h, float fade) {
        Pixel.rect(g, 0, 0, w, h, Colors.withAlpha(t().backgroundDeep(), 0.72f * fade));
    }

    @Override
    public void panel(GuiGraphicsExtractor g, float x, float y, float w, float h) {
        Pixel.box(g, x, y + PANEL_DROP, w, h, P, 2, t().shadow());                // harter Schatten
        Pixel.framedBox(g, x, y, w, h, P, 2, t().line(), t().panel());
        Pixel.bevelTop(g, x + P, y + P, w - 2 * P, P, 2, t().highlight());        // Lichtkante oben
    }

    @Override
    public void sidebar(GuiGraphicsExtractor g, float x, float y, float w, float h, float inset) {
        float sx = x + P, sy = y + P, sh = h - 2 * P;
        Pixel.box(g, sx, sy, w, sh, P, 2, t().sidebar());
        Pixel.rect(g, sx + w - 2 * P, sy, 2 * P, sh, t().sidebar());              // rechte Seite eckig
        Pixel.rect(g, sx + w, sy, P, sh, t().highlight());                        // Kante zum Inhalt
        Pixel.bevelTop(g, sx, sy, w, P, 2, t().highlight());
    }

    @Override
    public void card(GuiGraphicsExtractor g, float x, float y, float w, float h) {
        card(g, x, y, w, h, 0f);
    }

    @Override
    public void card(GuiGraphicsExtractor g, float x, float y, float w, float h, float hover) {
        Pixel.framedBox(g, x, y, w, h, P, 1, t().highlight(), Colors.lerp(t().card(), t().hover(), hover));
        Pixel.bevelTop(g, x + P, y + P, w - 2 * P, P, 1, t().highlight());
    }

    @Override
    public void cardDivider(GuiGraphicsExtractor g, float x, float y, float w) {
        Pixel.dashedLine(g, x, y, w, P, 3f, 2f, t().highlight());
    }

    @Override
    public void logoBadge(GuiGraphicsExtractor g, float x, float y, float size) {
        Pixel.box(g, x, y, size, size, P, 1, t().accentDark());
        Pixel.bevelBottom(g, x, y, size, size, P, 1, DARKER_EDGE);
    }

    @Override
    public void chip(GuiGraphicsExtractor g, String label, float x, float y, float w, float h, int background, int textColor) {
        Pixel.box(g, x, y, w, h, P, 1, background);
        float size = 5f;
        Ui.centeredText(g, label, x + w / 2f, y + (h - Ui.textHeight(size)) / 2f + 0.5f, textColor, size);
    }

    @Override
    public void headerDivider(GuiGraphicsExtractor g, float x, float y, float w) {
        Pixel.dashedLine(g, x, y, w, P, 4f, 3f, t().highlight());
    }

    @Override
    public void themeSwatch(GuiGraphicsExtractor g, float x, float y, float size, int panel, int accent, boolean selected, float hover) {
        float lift = hover * 1.5f * P;                                            // hebt sich weich an
        float sy = y - lift;
        Pixel.box(g, x, sy, size, size, P, 1, selected ? t().text() : t().line());
        Pixel.box(g, x + P, sy + P, size - 2 * P, size - 2 * P, P, 1, panel);
        float dot = Math.max(2f, Math.round(size * 0.32f));
        Pixel.rect(g, x + size - P - 1.5f - dot, sy + size - P - 1.5f - dot, dot, dot, accent);
    }

    @Override
    public void iconBackground(GuiGraphicsExtractor g, float x, float y, float size) {
        Pixel.box(g, x, y, size, size, P, 1, t().field());
        // eingelassen: Schattenkante oben und links
        Pixel.rect(g, x + P, y + P, size - 2 * P, P, DARK_EDGE);
        Pixel.rect(g, x + P, y + 2 * P, P, size - 3 * P, DARK_EDGE);
    }

    @Override
    public void listRow(GuiGraphicsExtractor g, float x, float y, float w, float h, float hover) {
        Pixel.box(g, x, y, w, h, P, 1, Colors.lerp(t().card(), t().hover(), hover));
    }

    // ======================= Widgets =======================

    /** Knopf-Fläche wie im Entwurf: ruhig "highlight", bei Hover Akzent. */
    private static void buttonFace(GuiGraphicsExtractor g, float x, float y, float w, float h, float hover) {
        Pixel.box(g, x, y, w, h, P, 1, Colors.lerp(t().highlight(), t().accent(), hover));
        Pixel.bevelBottom(g, x, y, w, h, P, 1, DARK_EDGE);
    }

    private static int buttonInk(float hover) {
        return Colors.lerp(t().text(), t().onAccent(), hover);
    }

    /** Ein Pixel-Icon mittig in ein Feld legen; die Icon-Pixelgröße passt sich dem Feld an. */
    private static void centeredIcon(GuiGraphicsExtractor g, String[] icon, float x, float y, float w, float h, float px, int color) {
        float iw = icon[0].length() * px, ih = icon.length * px;
        Pixel.icon(g, icon, Math.round(x + (w - iw) / 2f), Math.round(y + (h - ih) / 2f), px, color);
    }

    private static float iconPixel(float size) {
        return Math.max(1f, (float) Math.floor(size / 11f));
    }

    @Override
    public void button(GuiGraphicsExtractor g, float x, float y, float w, float h, String label, float hover) {
        buttonFace(g, x, y, w, h, hover);
        float size = 8f;
        Ui.centeredText(g, label, x + w / 2f, y + (h - Ui.textHeight(size)) / 2f, buttonInk(hover), size);
    }

    @Override
    public float[] sidebarEntryHitbox(float x, float y, float entryW, float h) {
        return new float[]{x, y, entryW, h};
    }

    @Override
    public void sidebarSelection(GuiGraphicsExtractor g, float x, float y, float w, float h) {
        Pixel.box(g, x, y, w, h, P, 1, t().highlight());
        Pixel.bevelBottom(g, x, y, w, h, P, 1, t().card());
    }

    @Override
    public void sidebarEntry(GuiGraphicsExtractor g, ItemStack stack, String label, float x, float y, float entryW, float h,
                             float textSize, boolean hovered, float hover, float selected) {
        float free = 1f - selected;
        float shift = Math.max(-0.5f, hover) * 2.5f * free;                      // gleitet bei Hover weich nach rechts
        float bg = Math.max(0f, Math.min(1f, hover)) * free;
        if (bg > 0.02f) Pixel.box(g, x + shift, y, entryW, h, P, 1, Colors.withAlpha(t().card(), bg));

        float chip = h - 4f;
        float cx = x + 2f + shift, cy = y + 2f;
        Pixel.box(g, cx, cy, chip, chip, P, 1, Colors.lerp(t().chip(), t().accent(), selected));
        Ui.item(g, stack, cx + 1f, cy + 1f, chip - 2f);

        float ty = y + (h - Ui.textHeight(textSize)) / 2f + 0.5f;
        int color = Colors.lerp(Colors.lerp(t().textSecondary(), t().text(), Math.max(0f, Math.min(1f, hover))), t().text(), selected);
        Ui.text(g, label, cx + chip + 5f, ty, color, textSize, false);

        if (selected > 0.02f) {                                                    // Pfeil gleitet herein
            float px = 1f;
            float ax = x + entryW - 4f - 4 * px - 3f * free;
            Pixel.icon(g, Pixel.CHEVRON_RIGHT, ax, y + (h - 6 * px) / 2f, px, Colors.withAlpha(t().text(), selected));
        }
    }

    @Override
    public void toggle(GuiGraphicsExtractor g, float x, float y, float w, float h, float on) {
        Pixel.box(g, x, y, w, h, P, 1, Colors.lerp(t().highlight(), t().accent(), on));
        Pixel.bevelBottom(g, x, y, w, h, P, 1, DARK_EDGE);
        float knob = h - 4f;
        float kx = x + 2f + on * (w - knob - 4f);
        Pixel.box(g, kx, y + 2f, knob, knob, P, 1, Colors.lerp(t().textSecondary(), t().onAccent(), on));
    }

    @Override
    public void expandToggle(GuiGraphicsExtractor g, float x, float y, float size, float progress, float hover) {
        buttonFace(g, x, y, size, size, hover);
        centeredIcon(g, progress > 0.5f ? Pixel.CROSS : Pixel.PLUS, x, y, size, size, iconPixel(size), buttonInk(hover));
    }

    @Override
    public void dropToggle(GuiGraphicsExtractor g, float x, float y, float size, float progress, float hover) {
        buttonFace(g, x, y, size, size, hover);
        // Winkel kippt in der Mitte der Animation; ein Pixel Hub nach oben/unten macht die Bewegung weich
        String[] icon = progress > 0.5f ? Pixel.CHEVRON_UP : Pixel.CHEVRON_DOWN;
        float bob = Math.round((float) Math.sin(Math.PI * progress)) * (progress > 0.5f ? -1 : 1);
        centeredIcon(g, icon, x, y + bob, size, size, iconPixel(size), buttonInk(hover));
    }

    @Override
    public void slider(GuiGraphicsExtractor g, float x, float y, float w, float value) {
        float v = Math.max(0f, Math.min(1f, value));
        float th = 3f;
        Pixel.rect(g, x, y - th / 2f, w, th, t().highlight());
        Pixel.rect(g, x, y - th / 2f, w * v, th, t().accent());
        float k = 7f;
        Pixel.framedBox(g, x + w * v - k / 2f, y - k / 2f, k, k, P, 1, t().accentDark(), t().text());
    }

    @Override
    public void itemSlot(GuiGraphicsExtractor g, ItemStack stack, float x, float y, float size, float hover, Ui.Glint glint) {
        Pixel.framedBox(g, x, y, size, size, P, 1, Colors.lerp(t().line(), t().accent(), hover),
                Colors.lerp(t().field(), t().hover(), hover));
        float pad = Math.max(2f, Math.round(size * 0.125f));
        Ui.item(g, stack, x + pad, y + pad, size - 2 * pad, glint);
    }

    /** Entfernen-Knopf mit Kreuz; {@code armed} = wartet auf den zweiten Klick (rot). */
    @Override
    public void deleteButton(GuiGraphicsExtractor g, float x, float y, float size, float hover, float armed) {
        Pixel.box(g, x, y, size, size, P, 1,
                Colors.lerp(Colors.lerp(t().highlight(), t().accent(), hover), t().error(), armed));
        Pixel.bevelBottom(g, x, y, size, size, P, 1, DARK_EDGE);
        centeredIcon(g, Pixel.CROSS, x, y, size, size, iconPixel(size), Colors.lerp(buttonInk(hover), t().onAccent(), armed));
    }

    @Override
    public void scrollbar(GuiGraphicsExtractor g, float x, float y, float w, float h, float thumbY, float thumbH, float active) {
        float bw = Math.max(2f, Math.round(w));
        Pixel.rect(g, x, y, bw, h, t().sidebar());
        Pixel.rect(g, x, thumbY, bw, thumbH, Colors.lerp(t().line(), t().accent(), active));
    }

    @Override
    public void textField(GuiGraphicsExtractor g, float x, float y, float w, float h, float focus, float hover) {
        // Rahmen im Akzent wie im Entwurf, kräftiger bei Hover und Fokus
        int ring = Colors.lerp(Colors.lerp(t().accent(), t().field(), 0.45f), t().accent(), Math.max(focus, hover * 0.5f));
        Pixel.framedBox(g, x, y, w, h, P, 1, ring, t().field());
    }

    @Override
    public void textCursor(GuiGraphicsExtractor g, float x, float y, float h) {
        Pixel.rect(g, Math.round(x), y, P, h, t().text());
    }

    @Override
    public void colorDot(GuiGraphicsExtractor g, float cx, float cy, int color, boolean highlighted) {
        float s = 5f;
        if (highlighted) Pixel.box(g, cx - s / 2f - P, cy - s / 2f - P, s + 2 * P, s + 2 * P, P, 1, t().text());
        Pixel.rect(g, cx - s / 2f, cy - s / 2f, s, s, color);
    }

    // ======================= Farbwähler =======================

    private static void border(GuiGraphicsExtractor g, float x, float y, float w, float h, float b, int color) {
        Pixel.rect(g, x, y, w, b, color);
        Pixel.rect(g, x, y + h - b, w, b, color);
        Pixel.rect(g, x, y + b, b, h - 2 * b, color);
        Pixel.rect(g, x + w - b, y + b, b, h - 2 * b, color);
    }

    @Override
    public void pickerField(GuiGraphicsExtractor g, float x, float y, float w, float h) {
        // Pixelraster wie im Entwurf: feine Linien alle 3 Einheiten
        int grid = Colors.withAlpha(t().sidebar(), 0.22f);
        float line = 0.4f;
        for (float gx = x + 3f; gx < x + w; gx += 3f) Pixel.rect(g, gx, y, line, h, grid);
        for (float gy = y + 3f; gy < y + h; gy += 3f) Pixel.rect(g, x, gy, w, line, grid);
        border(g, x - P, y - P, w + 2 * P, h + 2 * P, P, t().line());
    }

    /** Quadratischer Ring: dunkler Rand außen, weißer Ring, innen frei (zeigt die Farbe darunter). */
    @Override
    public void pickerMarker(GuiGraphicsExtractor g, float cx, float cy, int fill) {
        float s = 7f;
        float x = Math.round(cx - s / 2f), y = Math.round(cy - s / 2f);
        border(g, x, y, s, s, P, t().sidebar());
        border(g, x + P, y + P, s - 2 * P, s - 2 * P, P, 0xFFFFFFFF);
    }

    @Override
    public void pickerBarMarker(GuiGraphicsExtractor g, float cx, float y, float h) {
        float w = 3f;
        float x = Math.round(cx - w / 2f);
        Pixel.rect(g, x, y, w, h, 0x40000000);
        border(g, x, y, w, h, P, 0xFFFFFFFF);
    }

    @Override
    public void pickerPreview(GuiGraphicsExtractor g, float x, float y, float size, int color) {
        pickerTrack(g, x + P, y + P, size - 2 * P, size - 2 * P);                 // Schachbrett für Transparenz
        Pixel.box(g, x, y, size, size, P, 1, color);
        Pixel.bevelBottom(g, x, y, size, size, P, 1, DARKER_EDGE);
    }

    /** Schachbrett (zeigt Transparenz), 3er-Kacheln. */
    @Override
    public void pickerTrack(GuiGraphicsExtractor g, float x, float y, float w, float h) {
        float c = 3f;
        Pixel.rect(g, x, y, w, h, 0xFFB8B8C4);
        for (float yy = 0; yy < h; yy += c) {
            for (float xx = ((int) (yy / c) % 2) * c; xx < w; xx += 2 * c) {
                Pixel.rect(g, x + xx, y + yy, Math.min(c, w - xx), Math.min(c, h - yy), 0xFF7A7A88);
            }
        }
    }

    @Override
    public void pickerHexField(GuiGraphicsExtractor g, float x, float y, float w, float h, boolean hover) {
        Pixel.box(g, x, y, w, h, P, 1, hover ? t().hover() : t().field());
    }

    @Override
    public void pickerSwatch(GuiGraphicsExtractor g, float x, float y, float size, int color, boolean selected) {
        Pixel.box(g, x, y, size, size, P, 1, color);
        if (selected) {
            float d = 3f;
            float cx = Math.round(x + (size - d) / 2f), cy = Math.round(y + (size - d) / 2f);
            border(g, cx - P, cy - P, d + 2 * P, d + 2 * P, P, t().sidebar());
            Pixel.rect(g, cx, cy, d, d, 0xFFFFFFFF);
        }
    }
}
