package me.hennesg.cozywarpmenu.ui.input;

import me.hennesg.cozywarpmenu.render.gui.Ui;

/**
 * Maus-, Klick- und Fokus-Zustand eines Screens für einen Frame (Immediate-Mode).
 *
 * Ablauf pro Frame: {@link #beginFrame} → Widgets fragen {@link #hovered}/{@link #clicked} → {@link #endFrame}.
 * Ein Klick gilt genau einen Frame und wird vom ersten Widget verbraucht, das ihn abfragt.
 * Alle Koordinaten sind virtuell.
 */
public final class UiInput {

    // ---- Maus
    private float mx, my;
    private boolean mouseDown;
    private boolean clickPending;
    private float clickX, clickY;
    private boolean clickThisFrame;
    private String activeId;            // Widget, das gerade gezogen wird (Slider, Scrollgriff ...)
    private float wheel;

    // ---- Zuschnitt: Hover und Klicks außerhalb zählen nicht
    private boolean clipActive;
    private float clipX, clipY, clipW, clipH;

    // ---- Textfokus
    private String focused;
    private String entered;             // Enter wurde in diesem Feld gedrückt (gilt einen Frame)
    private boolean fieldClaimedClick;
    private String keepFocusId;
    private float keepX, keepY, keepW, keepH;

    // ======================= Frame =======================

    public void beginFrame(float mouseX, float mouseY) {
        mx = mouseX;
        my = mouseY;
    }

    public void endFrame() {
        clickPending = false;
        wheel = 0f;
        boolean insideKeep = focused != null && focused.equals(keepFocusId)
                && Ui.hovered(clickX, clickY, keepX, keepY, keepW, keepH);
        if (clickThisFrame && !fieldClaimedClick && !insideKeep) focused = null;   // Klick daneben: Fokus weg
        keepFocusId = null;
        clickThisFrame = false;
        fieldClaimedClick = false;
        entered = null;
    }

    // ======================= Ereignisse vom Screen =======================

    public void mousePressed(float x, float y) {
        clickPending = true;
        clickX = x;
        clickY = y;
        mouseDown = true;
        clickThisFrame = true;
    }

    public void mouseReleased() {
        mouseDown = false;
        activeId = null;
    }

    public void scrolled(float amount) {
        wheel += amount;
    }

    // ======================= Abfragen =======================

    public float mouseX() { return mx; }
    public float mouseY() { return my; }
    public boolean mouseDown() { return mouseDown; }
    public float clickX() { return clickX; }
    public float clickY() { return clickY; }

    public boolean hovered(float x, float y, float w, float h) {
        return inClip(mx, my) && Ui.hovered(mx, my, x, y, w, h);
    }

    /** Wie {@link #hovered}, aber ohne den Zuschnitt zu beachten. */
    public boolean hoveredRaw(float x, float y, float w, float h) {
        return Ui.hovered(mx, my, x, y, w, h);
    }

    /** True, wenn in diesem Frame ein Linksklick im Rechteck gelandet ist. Verbraucht den Klick. */
    public boolean clicked(float x, float y, float w, float h) {
        if (clickPending && inClip(clickX, clickY) && Ui.hovered(clickX, clickY, x, y, w, h)) {
            clickPending = false;
            return true;
        }
        return false;
    }

    /** Mausrad-Wert dieses Frames, wenn die Maus über dem Rechteck ist; verbraucht ihn. */
    public float takeWheel(float x, float y, float w, float h) {
        if (wheel == 0f || !Ui.hovered(mx, my, x, y, w, h)) return 0f;
        float v = wheel;
        wheel = 0f;
        return v;
    }

    // ---- Ziehen
    public void setActive(String id) { activeId = id; }
    public boolean isActive(String id) { return id.equals(activeId); }
    /** Wird gerade mit gedrückter Maus an diesem Widget gezogen? */
    public boolean dragging(String id) { return mouseDown && id.equals(activeId); }

    /** true, solange irgendetwas gezogen wird (Slider, Scrollleiste, Farbfeld). */
    public boolean dragging() { return mouseDown && activeId != null; }

    // ---- Zuschnitt
    private boolean inClip(float px, float py) {
        return !clipActive || Ui.hovered(px, py, clipX, clipY, clipW, clipH);
    }

    /** Führt {@code body} mit einem Eingabe-Zuschnitt aus (verschachtelbar). */
    public void withClip(float x, float y, float w, float h, Runnable body) {
        boolean prevActive = clipActive;
        float px = clipX, py = clipY, pw = clipW, ph = clipH;
        clipActive = true;
        clipX = x; clipY = y; clipW = w; clipH = h;
        try {
            body.run();
        } finally {
            clipActive = prevActive;
            clipX = px; clipY = py; clipW = pw; clipH = ph;
        }
    }

    // ======================= Textfokus =======================

    public String focused() { return focused; }
    public boolean isFocused(String id) { return id.equals(focused); }
    public boolean anyFocused() { return focused != null; }
    public void focus(String id) { focused = id; }
    public void blur() { focused = null; }

    /** Ein Textfeld hat den Klick dieses Frames für sich beansprucht (Fokus bleibt). */
    public void claimClickForField() { fieldClaimedClick = true; }

    public void markEntered() { entered = focused; }
    public boolean entered(String id) { return id.equals(entered); }

    /** Klicks in diesem Rechteck nehmen dem Feld den Fokus nicht. Jeden Frame aufrufen. */
    public void keepFocus(String id, float x, float y, float w, float h) {
        keepFocusId = id;
        keepX = x;
        keepY = y;
        keepW = w;
        keepH = h;
    }
}
