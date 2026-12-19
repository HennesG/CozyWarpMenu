package me.hennesg.cozywarpmenu.ui.theme;

import me.hennesg.cozywarpmenu.render.color.Colors;

import java.util.Arrays;

/**
 * Ein fertig geladenes Theme: ein Wert pro {@link Role}. Unveränderlich.
 *
 * Die Rollen sind dieselben wie im Design ("Bausteine &amp; Farben" / "Themes"), damit jede Theme-JSON
 * dieselben Schlüssel füllt und jeder {@code UiStyle} nur Rollen kennt, keine Einzelfarben.
 */
public final class Theme {

    /** Farbrollen. Der Schlüssel ist der Name in der Theme-JSON. */
    public enum Role {
        /** Hintergrund hinter dem Screen, oben (Verlauf). */
        BACKGROUND("background"),
        /** Hintergrund hinter dem Screen, unten (Verlauf). */
        BACKGROUND_DEEP("background_deep"),
        PANEL("panel"),
        SIDEBAR("sidebar"),
        CARD("card"),
        /** Fläche unter der Maus (Karten, Zeilen, Slots). */
        HOVER("hover"),
        /** Rahmen und Trennlinien. */
        LINE("line"),
        /** Ruhige Hervorhebung: Schalter aus, Slider-Spur, Scrollbar. */
        HIGHLIGHT("highlight"),
        /** Eingabefelder, Slots, Icon-Buttons. */
        FIELD("field"),
        /** Kleine Flächen hinter Icons. */
        CHIP("chip"),
        TEXT("text"),
        TEXT_SECONDARY("text_secondary"),
        /** Platzhalter, deaktivierter Text. Fehlt er, wird er aus text_secondary und panel gemischt. */
        TEXT_MUTED("text_muted"),
        ACCENT("accent"),
        /** Fehlt er, wird er aus accent gemischt (dunkle Themes heller, helle Themes dunkler). */
        ACCENT_LIGHT("accent_light"),
        /** Fehlt er, wird er aus accent und Schwarz gemischt. */
        ACCENT_DARK("accent_dark"),
        /** Text und Icons auf Akzentflächen. */
        ON_ACCENT("on_accent"),
        SUCCESS("success"),
        SUCCESS_BACKGROUND("success_background"),
        WARNING("warning"),
        ERROR("error"),
        SHADOW("shadow");

        private static final Role[] VALUES = values();

        public final String key;

        Role(String key) {
            this.key = key;
        }

        public static Role byKey(String key) {
            for (Role r : VALUES) if (r.key.equals(key)) return r;
            return null;
        }

        static int count() {
            return VALUES.length;
        }

        static Role at(int i) {
            return VALUES[i];
        }
    }

    private final String id;
    private final String name;
    private final boolean light;
    private final int[] colors;

    Theme(String id, String name, boolean light, int[] colors) {
        if (colors.length != Role.count()) throw new IllegalArgumentException("Falsche Anzahl Farben");
        this.id = id;
        this.name = name;
        this.light = light;
        this.colors = colors;
    }

    /** Mischt zwei Themes für die Überblendung; Name und Hell/Dunkel kommen vom Ziel. */
    static Theme lerp(Theme from, Theme to, float t) {
        int[] out = new int[from.colors.length];
        for (int i = 0; i < out.length; i++) out[i] = Colors.lerp(from.colors[i], to.colors[i], t);
        return new Theme(to.id, to.name, to.light, out);
    }

    public String id()      { return id; }
    public String name()    { return name; }
    /** Helles Theme: Styles können dann z. B. Schatten weicher zeichnen. */
    public boolean light()  { return light; }

    public int get(Role role) {
        return colors[role.ordinal()];
    }

    // ------------------------------------------------------------------ kurze Zugriffe

    public int background()        { return get(Role.BACKGROUND); }
    public int backgroundDeep()    { return get(Role.BACKGROUND_DEEP); }
    public int panel()             { return get(Role.PANEL); }
    public int sidebar()           { return get(Role.SIDEBAR); }
    public int card()              { return get(Role.CARD); }
    public int hover()             { return get(Role.HOVER); }
    public int line()              { return get(Role.LINE); }
    public int highlight()         { return get(Role.HIGHLIGHT); }
    public int field()             { return get(Role.FIELD); }
    public int chip()              { return get(Role.CHIP); }
    public int text()              { return get(Role.TEXT); }
    public int textSecondary()     { return get(Role.TEXT_SECONDARY); }
    public int textMuted()         { return get(Role.TEXT_MUTED); }
    public int accent()            { return get(Role.ACCENT); }
    public int accentLight()       { return get(Role.ACCENT_LIGHT); }
    public int accentDark()        { return get(Role.ACCENT_DARK); }
    public int onAccent()          { return get(Role.ON_ACCENT); }
    public int success()           { return get(Role.SUCCESS); }
    public int successBackground() { return get(Role.SUCCESS_BACKGROUND); }
    public int warning()           { return get(Role.WARNING); }
    public int error()             { return get(Role.ERROR); }
    public int shadow()            { return get(Role.SHADOW); }

    @Override
    public String toString() {
        return "Theme[" + id + ", " + Arrays.toString(colors) + "]";
    }
}
