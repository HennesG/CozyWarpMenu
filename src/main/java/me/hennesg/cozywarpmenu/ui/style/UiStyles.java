package me.hennesg.cozywarpmenu.ui.style;

import java.util.Objects;

/** Der aktive Look des Screens. */
public final class UiStyles {
    private static UiStyle active = new PixelStyle();

    private UiStyles() {}

    public static UiStyle active() {
        return active;
    }

    public static void set(UiStyle style) {
        active = Objects.requireNonNull(style);
    }
}
