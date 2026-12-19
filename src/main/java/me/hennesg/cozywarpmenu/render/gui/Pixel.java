package me.hennesg.cozywarpmenu.render.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Bausteine für Pixel-Art: Flächen mit gestuften Ecken, Rahmen, Bevel und kleine Pixel-Icons.
 *
 * Alle Formen bestehen nur aus achsenparallelen Rechtecken, die sich nicht überlappen. Dadurch bleiben
 * halbtransparente Farben gleichmäßig. {@code p} ist die Größe eines "Kunst-Pixels" in virtuellen Einheiten.
 */
public final class Pixel {

    private Pixel() {}

    /** Einfaches Rechteck ohne Rundung. */
    public static void rect(GuiGraphicsExtractor g, float x, float y, float w, float h, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        Ui.roundedRect(g, x, y, w, h, 0f, color);
    }

    /**
     * Fläche mit gestuften Ecken. {@code steps} = Anzahl Stufen pro Ecke (1 = eine Pixel-Kerbe, 2 = Treppe).
     */
    public static void box(GuiGraphicsExtractor g, float x, float y, float w, float h, float p, int steps, int color) {
        steps = Math.max(0, Math.min(steps, (int) Math.floor(Math.min(w, h) / (2 * p))));
        if (steps == 0) {
            rect(g, x, y, w, h, color);
            return;
        }
        for (int i = 0; i < steps; i++) {
            float inset = (steps - i) * p;
            rect(g, x + inset, y + i * p, w - 2 * inset, p, color);              // Zeilen oben
            rect(g, x + inset, y + h - (i + 1) * p, w - 2 * inset, p, color);    // Zeilen unten
        }
        rect(g, x, y + steps * p, w, h - 2 * steps * p, color);                  // Mitte
    }

    /**
     * Gestufte Fläche mit Rahmen: erst {@code border}, darin um {@code p} eingerückt {@code fill}.
     * Die Flächen überlappen sich, darum für den Rahmen deckende Farben nehmen.
     */
    public static void framedBox(GuiGraphicsExtractor g, float x, float y, float w, float h, float p, int steps,
                                 int border, int fill) {
        box(g, x, y, w, h, p, steps, border);
        box(g, x + p, y + p, w - 2 * p, h - 2 * p, p, steps, fill);
    }

    /** Lichtkante oben (innen), z. B. für Karten. */
    public static void bevelTop(GuiGraphicsExtractor g, float x, float y, float w, float p, int steps, int color) {
        rect(g, x + steps * p, y, w - 2 * steps * p, p, color);
    }

    /** Schattenkante unten (innen), z. B. für gedrückt wirkende Knöpfe. */
    public static void bevelBottom(GuiGraphicsExtractor g, float x, float y, float w, float h, float p, int steps, int color) {
        rect(g, x + steps * p, y + h - p, w - 2 * steps * p, p, color);
    }

    /** Gestrichelte Linie (Striche {@code dash}, Lücken {@code gap}). */
    public static void dashedLine(GuiGraphicsExtractor g, float x, float y, float w, float p, float dash, float gap, int color) {
        for (float dx = 0; dx < w; dx += dash + gap) rect(g, x + dx, y, Math.min(dash, w - dx), p, color);
    }

    /**
     * Zeichnet ein Pixel-Icon aus Textzeilen: jedes Zeichen außer '.' und ' ' ist ein Kunst-Pixel.
     * Waagrechte Läufe werden zu einem Rechteck zusammengefasst.
     */
    public static void icon(GuiGraphicsExtractor g, String[] rows, float x, float y, float p, int color) {
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            int c = 0;
            while (c < row.length()) {
                if (on(row.charAt(c))) {
                    int start = c;
                    while (c < row.length() && on(row.charAt(c))) c++;
                    rect(g, x + start * p, y + r * p, (c - start) * p, p, color);
                } else {
                    c++;
                }
            }
        }
    }

    /**
     * Mehrfarbiges Pixel-Bild: {@code keys[i]} in den Zeilen bekommt {@code colors[i]}, andere Zeichen bleiben leer.
     */
    public static void sprite(GuiGraphicsExtractor g, String[] rows, float x, float y, float p, char[] keys, int[] colors) {
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            int c = 0;
            while (c < row.length()) {
                int k = indexOf(keys, row.charAt(c));
                if (k < 0) {
                    c++;
                    continue;
                }
                int start = c;
                char ch = row.charAt(c);
                while (c < row.length() && row.charAt(c) == ch) c++;
                rect(g, x + start * p, y + r * p, (c - start) * p, p, colors[k]);
            }
        }
    }

    private static int indexOf(char[] keys, char ch) {
        for (int i = 0; i < keys.length; i++) if (keys[i] == ch) return i;
        return -1;
    }

    private static boolean on(char ch) {
        return ch != '.' && ch != ' ';
    }

    // ======================= Icons (aus dem Entwurf) =======================

    /** Pfeil nach rechts, 4×6. */
    public static final String[] CHEVRON_RIGHT = {"#...", ".#..", "..#.", "..#.", ".#..", "#..."};
    /** Winkel nach unten, 5×3. */
    public static final String[] CHEVRON_DOWN = {"#...#", ".###.", "....."};
    /** Winkel nach oben, 5×3. */
    public static final String[] CHEVRON_UP = {".....", ".###.", "#...#"};
    /** Kreuz, 5×5. */
    public static final String[] CROSS = {"#...#", ".#.#.", "..#..", ".#.#.", "#...#"};
    /** Lupe, 8×8. */
    public static final String[] SEARCH = {
            "..###...", ".#...#..", "#.....#.", "#.....#.", "#.....#.", ".#...#..", "..####..", ".......#"};
    /** Mülleimer, 7×8. */
    public static final String[] TRASH = {
            "..###..", "#######", ".#####.", ".#.#.#.", ".#.#.#.", ".#.#.#.", ".#.#.#.", "..###.."};
    /** Plus, 5×5. */
    public static final String[] PLUS = {"..#..", "..#..", "#####", "..#..", "..#.."};
}
