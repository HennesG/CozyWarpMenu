package me.hennesg.cozywarpmenu.ui.widget;

import me.hennesg.cozywarpmenu.ui.input.UiInput;
import me.hennesg.cozywarpmenu.ui.style.UiStyles;
import me.hennesg.cozywarpmenu.render.Anim;
import me.hennesg.cozywarpmenu.render.gui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.HashMap;
import java.util.Map;

/** Scrollbare Bereiche mit Mausrad, ziehbarem Griff und Klick auf die Leiste. */
public final class ScrollViews {

    @FunctionalInterface
    public interface Content {
        /** top = Y, an dem der Inhalt beginnt (schon um das Scrollen verschoben). width = nutzbare Breite. */
        void draw(float top, float width);
    }

    private static final class State {
        final Anim.Smooth smooth = new Anim.Smooth(0f, 16f);
        float target;
        float grab;               // Abstand zwischen Maus und Oberkante des Griffs beim Ziehen
    }

    private static final float BAR_W = 4f, BAR_GAP = 4f, HIT = 4f, MIN_THUMB = 24f, WHEEL_STEP = 12f;

    private final UiInput in;
    private final Anims anims;
    private final Map<String, State> states = new HashMap<>();

    public ScrollViews(UiInput in, Anims anims) {
        this.in = in;
        this.anims = anims;
    }

    /** Springt zurück nach oben, z. B. beim Wechsel der Kategorie. */
    public void reset(String id) {
        State st = states.get(id);
        if (st != null) {
            st.target = 0f;
            st.smooth.set(0f);
        }
    }

    public void draw(GuiGraphicsExtractor g, String id, float x, float y, float w, float h, float contentH, Content content) {
        State st = states.computeIfAbsent(id, k -> new State());

        float maxScroll = Math.max(0f, contentH - h);
        boolean needsBar = maxScroll > 0f;
        float contentW = w - BAR_W - BAR_GAP;
        float barX = x + w - BAR_W;

        float thumbH = needsBar ? Math.min(h, Math.max(MIN_THUMB, h * h / contentH)) : 0f;
        float travel = Math.max(0f, h - thumbH);
        String thumbId = id + "#thumb";

        // Mausrad: nur wenn die Maus über dem Bereich ist
        if (maxScroll > 0f) st.target -= in.takeWheel(x, y, w, h) * WHEEL_STEP;
        st.target = Math.max(0f, Math.min(st.target, maxScroll));

        // Ziehen am Griff: folgt der Maus sofort
        boolean dragging = needsBar && in.dragging(thumbId);
        if (dragging && travel > 0f) {
            st.target = Anim.clamp01((in.mouseY() - st.grab - y) / travel) * maxScroll;
            st.smooth.set(st.target);
        }
        float scroll = st.smooth.update(st.target);
        float thumbY = y + (maxScroll > 0f ? scroll / maxScroll : 0f) * travel;

        // Klick auf Griff oder Leiste
        if (needsBar && travel > 0f) {
            if (in.clicked(barX - HIT, thumbY, BAR_W + 2 * HIT, thumbH)) {
                in.setActive(thumbId);
                st.grab = in.mouseY() - thumbY;
            } else if (in.clicked(barX - HIT, y, BAR_W + 2 * HIT, h)) {
                // Griff springt zur Maus und lässt sich gleich weiterziehen
                in.setActive(thumbId);
                st.grab = thumbH / 2f;
                st.target = Anim.clamp01((in.mouseY() - st.grab - y) / travel) * maxScroll;
                st.smooth.set(st.target);
                scroll = st.target;
                thumbY = y + (scroll / maxScroll) * travel;
            }
        }

        // Inhalt, zugeschnitten auf den Bereich (Zeichnen und Eingabe)
        final float top = y - scroll;
        Ui.clip(g, x, y, w, h, () -> in.withClip(x, y, w, h, () -> content.draw(top, contentW)));

        if (needsBar) {
            boolean over = in.hoveredRaw(barX - HIT, y, BAR_W + 2 * HIT, h);
            float t = anims.get(id + "#bar", (over || dragging) ? 1f : 0f, 14f);
            UiStyles.active().scrollbar(g, barX, y, BAR_W, h, thumbY, thumbH, t);
        }
    }
}
