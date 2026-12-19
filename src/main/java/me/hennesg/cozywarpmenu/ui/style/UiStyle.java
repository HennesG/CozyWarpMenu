package me.hennesg.cozywarpmenu.ui.style;

import me.hennesg.cozywarpmenu.render.gui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * Das Aussehen des Screens. Widgets kümmern sich um Layout, Eingabe und Animation
 * und rufen für das Zeichnen nur diese Methoden auf. Ein neuer Look (z. B. Pixel-Art)
 * ist damit eine weitere Implementierung, ohne die Widgets anzufassen.
 *
 * Alle Koordinaten sind virtuell. Werte wie {@code hover}, {@code on} oder {@code progress}
 * sind animierte Anteile von 0 bis 1. Farben kommen aus dem aktiven Theme.
 */
public interface UiStyle {

    // ======================= Rahmen und Flächen =======================

    /** true = Texte in der Pixel-Schrift (Minecraft-Font) zeichnen. */
    default boolean pixelFont() {
        return false;
    }

    /** Abdunklung hinter dem Screen; {@code fade} 0..1 blendet sie beim Öffnen ein. */
    void backdrop(GuiGraphicsExtractor g, float w, float h, float fade);

    /** Das Hauptpanel des Screens. */
    void panel(GuiGraphicsExtractor g, float x, float y, float w, float h);

    /** Die Sidebar links im Panel; {@code inset} = Abstand zum Panelrand. */
    void sidebar(GuiGraphicsExtractor g, float x, float y, float w, float h, float inset);

    /** Hintergrund einer Options-Karte. */
    void card(GuiGraphicsExtractor g, float x, float y, float w, float h);

    /** Wie {@link #card}, mit animiertem Hover-Anteil. */
    default void card(GuiGraphicsExtractor g, float x, float y, float w, float h, float hover) {
        card(g, x, y, w, h);
    }

    /** Waagrechte Trennlinie innerhalb einer Karte. */
    void cardDivider(GuiGraphicsExtractor g, float x, float y, float w);

    /** Kachel hinter dem Logo oben in der Sidebar. */
    void logoBadge(GuiGraphicsExtractor g, float x, float y, float size);

    /** Kleines Schild mit Text, z. B. "ESC" oder "Aktiv". */
    void chip(GuiGraphicsExtractor g, String label, float x, float y, float w, float h, int background, int textColor);

    /** Trennlinie unter einer Überschrift. */
    void headerDivider(GuiGraphicsExtractor g, float x, float y, float w);

    /**
     * Auswahlfeld für ein Theme. {@code panel}/{@code accent} = Farben des gezeigten Themes,
     * {@code hover} = animierter Anteil.
     */
    void themeSwatch(GuiGraphicsExtractor g, float x, float y, float size, int panel, int accent, boolean selected, float hover);

    /** Hintergrund hinter dem Item-Icon einer Karte. */
    void iconBackground(GuiGraphicsExtractor g, float x, float y, float size);

    /** Eine anklickbare Zeile in einer Liste (z. B. Suchtreffer). */
    void listRow(GuiGraphicsExtractor g, float x, float y, float w, float h, float hover);

    // ======================= Widgets =======================

    void button(GuiGraphicsExtractor g, float x, float y, float w, float h, String label, float hover);

    /**
     * Eintrag in der Sidebar. {@code x}/{@code entryW} = linke Kante und Breite des Eintrags.
     * {@code hovered} = Maus gerade darüber, {@code hover} und {@code selected} = animierte Anteile 0..1
     * (die Fläche der Auswahl zeichnet {@link #sidebarSelection}, damit sie zwischen Einträgen gleiten kann).
     */
    void sidebarEntry(GuiGraphicsExtractor g, ItemStack icon, String label, float x, float y, float entryW, float h,
                      float textSize, boolean hovered, float hover, float selected);

    /** Fläche hinter dem gewählten Eintrag; wird animiert verschoben. */
    void sidebarSelection(GuiGraphicsExtractor g, float x, float y, float w, float h);

    /** Fläche, auf die {@link #sidebarEntry} reagiert: {x, y, w, h}. */
    float[] sidebarEntryHitbox(float x, float y, float sidebarW, float h);

    void toggle(GuiGraphicsExtractor g, float x, float y, float w, float h, float on);

    void expandToggle(GuiGraphicsExtractor g, float x, float y, float size, float progress, float hover);

    void dropToggle(GuiGraphicsExtractor g, float x, float y, float size, float progress, float hover);

    void slider(GuiGraphicsExtractor g, float x, float y, float w, float value);

    void itemSlot(GuiGraphicsExtractor g, ItemStack stack, float x, float y, float size, float hover, Ui.Glint glint);

    void deleteButton(GuiGraphicsExtractor g, float x, float y, float size, float hover, float armed);

    /** Scrollleiste: Schiene über die ganze Höhe und Griff. {@code active} = Hover oder Ziehen. */
    void scrollbar(GuiGraphicsExtractor g, float x, float y, float w, float h, float thumbY, float thumbH, float active);

    /** Rahmen und Hintergrund eines Textfelds. */
    void textField(GuiGraphicsExtractor g, float x, float y, float w, float h, float focus, float hover);

    /** Blinkender Textcursor. */
    void textCursor(GuiGraphicsExtractor g, float x, float y, float h);

    /** Punkt in der Farbe eines Eintrags; {@code highlighted} = mit Hof (z. B. aufgeklappt). */
    void colorDot(GuiGraphicsExtractor g, float cx, float cy, int color, boolean highlighted);

    // ======================= Farbwähler =======================

    /** Rahmen und Raster über dem Sättigung/Helligkeit-Feld. */
    void pickerField(GuiGraphicsExtractor g, float x, float y, float w, float h);

    /** Marker auf dem Sättigung/Helligkeit-Feld; {@code fill} = gewählte Farbe. */
    void pickerMarker(GuiGraphicsExtractor g, float cx, float cy, int fill);

    /** Senkrechter Marker auf einer Leiste (Farbton, Deckkraft). */
    void pickerBarMarker(GuiGraphicsExtractor g, float cx, float y, float h);

    /** Großes Vorschaufeld der gewählten Farbe. */
    void pickerPreview(GuiGraphicsExtractor g, float x, float y, float size, int color);

    /** Hintergrund der Deckkraft-Leiste (unter dem Farbverlauf). */
    void pickerTrack(GuiGraphicsExtractor g, float x, float y, float w, float h);

    /** Das HEX-Feld. */
    void pickerHexField(GuiGraphicsExtractor g, float x, float y, float w, float h, boolean hover);

    /** Ein Farbfeld der Voreinstellungen. */
    void pickerSwatch(GuiGraphicsExtractor g, float x, float y, float size, int color, boolean selected);
}
