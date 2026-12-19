package me.hennesg.cozywarpmenu.render.color;

public final class Colors {
    public static final int WHITE = 0xFFFFFFFF;
    public static final int BLACK = 0xFF000000;
    public static final int TRANSPARENT = 0x00000000;

    private Colors() {}

    public static int argb(int a, int r, int g, int b) {
        return (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255);
    }
    public static int rgb(int r, int g, int b) { return argb(255, r, g, b); }
    /** hex(0x7C5CFF) -> voll deckende Farbe */
    public static int hex(int rgb) { return 0xFF000000 | (rgb & 0xFFFFFF); }

    public static int alpha(int c) { return c >>> 24; }
    public static int red(int c)   { return (c >> 16) & 255; }
    public static int green(int c) { return (c >> 8) & 255; }
    public static int blue(int c)  { return c & 255; }

    public static float af(int c) { return alpha(c) / 255f; }
    public static float rf(int c) { return red(c) / 255f; }
    public static float gf(int c) { return green(c) / 255f; }
    public static float bf(int c) { return blue(c) / 255f; }

    public static int withAlpha(int c, int a) { return (a & 255) << 24 | (c & 0xFFFFFF); }
    public static int withAlpha(int c, float a) { return withAlpha(c, Math.round(a * 255f)); }

    public static int lerp(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        return argb(
                Math.round(alpha(a) + (alpha(b) - alpha(a)) * t),
                Math.round(red(a) + (red(b) - red(a)) * t),
                Math.round(green(a) + (green(b) - green(a)) * t),
                Math.round(blue(a) + (blue(b) - blue(a)) * t));
    }
    public static int brighten(int c, float amount) { return lerp(c, withAlpha(WHITE, alpha(c)), amount); }
    public static int darken(int c, float amount)   { return lerp(c, withAlpha(BLACK, alpha(c)), amount); }

    /** h, s, v jeweils 0..1 */
    public static int hsv(float h, float s, float v) {
        float hh = (h - (float) Math.floor(h)) * 6f;
        int i = (int) hh;
        float f = hh - i;
        float p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
        float r, g, b;
        switch (i % 6) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return rgb(Math.round(r * 255), Math.round(g * 255), Math.round(b * 255));
    }

    /** Wandernder Regenbogen. speed = Umläufe pro Sekunde, offset verschiebt die Farbe. */
    public static int rainbow(float speed, float offset) {
        float t = (System.currentTimeMillis() % 1_000_000L) / 1000f;
        return hsv(t * speed + offset, 0.65f, 1f);
    }

    // ======================= Farbe über die Länge eines Textes =======================

    /** Farbe in Abhängigkeit von der Position im Text. u = 0 (Anfang) bis 1 (Ende). */
    @FunctionalInterface
    public interface TextColor {
        int at(float u);
    }

    /** Immer dieselbe Farbe. */
    public static TextColor solid(int color) {
        return u -> color;
    }

    /** Verlauf von links nach rechts. */
    public static TextColor gradient(int from, int to) {
        return u -> lerp(from, to, u);
    }

    /**
     * Eine helle Welle läuft über den Text.
     *
     * @param base   Grundfarbe des Textes
     * @param speed  Durchläufe pro Sekunde (0.5 = alle 2 Sekunden einmal, negativ = andere Richtung)
     * @param width  Breite der Welle als Anteil der Textlänge (0.3 = 30 %)
     */
    public static TextColor wave(int base, float speed, float width) {
        return wave(base, brighten(base, 0.6f), speed, width);
    }

    /** Wie oben, mit eigener Akzentfarbe für die Welle. */
    public static TextColor wave(int base, int accent, float speed, float width) {
        double time = System.currentTimeMillis() / 1000.0;
        float w = Math.max(0.01f, width);

        double phase = (time * speed) % 1.0;
        if (phase < 0) phase += 1.0;

        // Der Wellenkopf läuft von komplett links außerhalb bis komplett rechts außerhalb,
        // so läuft die Welle sauber ein und wieder aus
        float head = (float) phase * (1f + 2f * w) - w;

        return u -> {
            float d = Math.abs(u - head) / w;
            if (d >= 1f) return base;
            float intensity = 0.5f + 0.5f * (float) Math.cos(Math.PI * d);   // weiche Glockenform
            return lerp(base, accent, intensity);
        };
    }

    /** Farbe -> {Farbton, Sättigung, Helligkeit}, jeweils 0..1. */
    public static float[] toHsv(int c) {
        float r = rf(c), g = gf(c), b = bf(c);
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        float d = max - min;
        float h;
        if (d == 0f) h = 0f;
        else if (max == r) h = ((g - b) / d) % 6f;
        else if (max == g) h = (b - r) / d + 2f;
        else h = (r - g) / d + 4f;
        h /= 6f;
        if (h < 0f) h += 1f;
        return new float[]{h, max == 0f ? 0f : d / max, max};
    }

    /** "#RRGGBB" oder "#RRGGBBAA". */
    public static String toHex(int c, boolean withAlpha) {
        String rgb = String.format("#%02X%02X%02X", red(c), green(c), blue(c));
        return withAlpha ? rgb + String.format("%02X", alpha(c)) : rgb;
    }


}
