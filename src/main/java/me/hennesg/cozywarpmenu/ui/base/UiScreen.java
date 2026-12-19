package me.hennesg.cozywarpmenu.ui.base;

import com.mojang.blaze3d.platform.InputConstants;
import me.hennesg.cozywarpmenu.ui.input.UiInput;
import me.hennesg.cozywarpmenu.ui.sound.UiSounds;
import me.hennesg.cozywarpmenu.ui.style.UiStyle;
import me.hennesg.cozywarpmenu.ui.style.UiStyles;
import me.hennesg.cozywarpmenu.ui.theme.ThemeManager;
import me.hennesg.cozywarpmenu.ui.widget.Anims;
import me.hennesg.cozywarpmenu.ui.widget.ScrollViews;
import me.hennesg.cozywarpmenu.ui.widget.TextFields;
import me.hennesg.cozywarpmenu.render.Anim;
import me.hennesg.cozywarpmenu.render.gui.Ui;
import me.hennesg.cozywarpmenu.render.text.Text;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;

/**
 * Basis für eigene Screens: zeichnet im virtuellen Koordinatensystem, unabhängig von der GUI-Skalierung.
 *
 * Die Widgets sind Immediate-Mode: Man ruft sie jeden Frame auf, sie zeichnen sich und melden Klicks
 * bzw. den neuen Wert zurück. Eingabe steckt in {@link UiInput}, das Aussehen im aktiven {@link UiStyle},
 * größere Widgets mit eigenem Zustand in {@code ui.widget}.
 */
public abstract class UiScreen extends Screen {

    /** Sichtbare Größe in virtuellen Einheiten (wird jeden Frame aktualisiert). */
    protected float vw, vh;
    /** Mausposition in virtuellen Einheiten. */
    protected float mx, my;

    private final long openedAt = System.nanoTime();
    private final UiInput in = new UiInput();
    private final Anims anims = new Anims();
    private final ScrollViews scrolls = new ScrollViews(in, anims);
    private final TextFields texts = new TextFields(in, anims);
    private final Map<String, Long> armedDeletes = new HashMap<>();
    // Hover-Sounds: welche Elemente im letzten und in diesem Frame unter der Maus waren
    private Set<String> hoveredNow = new HashSet<>(), hoveredLast = new HashSet<>();

    protected UiScreen(Component title) {
        super(title);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Hier zeichnest du. Alle Koordinaten sind virtuell. */
    protected abstract void drawUi(GuiGraphicsExtractor g, float partialTick);

    /** Sekunden seit dem Öffnen des Screens, für Animationen. */
    protected float time() {
        return (System.nanoTime() - openedAt) / 1_000_000_000f;
    }

    /** Der aktive Look. */
    public UiStyle style() {
        return UiStyles.active();
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);   // Vanilla-Widgets, falls du welche nutzt
        float f = Ui.factor();
        if (f <= 0f) return;                                // minimiertes Fenster

        ThemeManager.tick();                              // Theme-Überblendung
        Text.pixelFont = style().pixelFont();
        Ui.begin(g);
        try {
            vw = width / f;
            vh = height / f;
            mx = Ui.mouseX();
            my = Ui.mouseY();
            in.beginFrame(mx, my);
            drawUi(g, a);
        } finally {
            Set<String> swap = hoveredLast;                 // Hover-Zustand für den nächsten Frame merken
            hoveredLast = hoveredNow;
            hoveredNow = swap;
            hoveredNow.clear();
            Ui.end(g);
            Text.pixelFont = false;                         // andere Stellen (HUD) zeichnen weiter mit Inter
            in.endFrame();
            syncTextInput();
        }
    }

    /**
     * Seit SDL3 (26.3) kommen Zeichen nur an, wenn die Texteingabe eingeschaltet ist. Vanilla macht das nur für
     * eigene Textfelder, deshalb schalten wir sie passend zum Fokus unserer Felder selbst ein und aus.
     */
    private boolean textInputOn;

    private void syncTextInput() {
        boolean want = in.anyFocused();
        if (want == textInputOn) return;
        textInputOn = want;
        var tim = net.minecraft.client.Minecraft.getInstance().textInputManager();
        if (want) tim.startTextInput(this);
        else tim.stopTextInput(this);
    }

    @Override
    public void removed() {
        if (textInputOn) {
            textInputOn = false;
            net.minecraft.client.Minecraft.getInstance().textInputManager().stopTextInput(this);
        }
        super.removed();
    }

    // ======================= Eingabe =======================

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) in.mousePressed(Ui.mouseX(), Ui.mouseY());
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) in.mouseReleased();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        in.scrolled((float) scrollY);
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return texts.charTyped(event.codepoint()) || super.charTyped(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return texts.keyPressed(event) || super.keyPressed(event);
    }

    // ======================= Hilfen =======================

    public boolean hovered(float x, float y, float w, float h) {
        return in.hovered(x, y, w, h);
    }

    /** True, wenn in diesem Frame ein Linksklick im Rechteck gelandet ist. Verbraucht den Klick. */
    public boolean clicked(float x, float y, float w, float h) {
        return in.clicked(x, y, w, h);
    }

    /**
     * Meldet, ob ein Element gerade unter der Maus ist, und spielt beim Hineinfahren einen leisen Hover-Sound.
     * Gibt {@code hovered} unverändert zurück: {@code boolean h = hoverSound("id", hovered(x, y, w, h));}
     */
    public boolean hoverSound(String id, boolean hovered) {
        if (hovered) {
            hoveredNow.add(id);
            if (!hoveredLast.contains(id) && !in.dragging()) UiSounds.hover();
        }
        return hovered;
    }

    /** Feder-Wert pro Schlüssel (schwingt leicht über), z. B. für Schalter und Auswahl. */
    public float spring(String key, float target, float stiffness, float damping) {
        return anims.spring(key, target, stiffness, damping);
    }

    /** Weich animierter Wert pro Schlüssel, z. B. für Hover: anim("btn1", hovered ? 1 : 0, 14f). */
    public float anim(String key, float target, float speed) {
        return anims.get(key, target, speed);
    }

    // ======================= Scrollbereich =======================

    /** Springt in einem Scrollbereich zurück nach oben, z. B. beim Wechsel der Kategorie. */
    public void resetScroll(String id) {
        scrolls.reset(id);
    }

    /**
     * Scrollbarer Bereich. contentH = Gesamthöhe des Inhalts. Die Leiste erscheint nur bei Bedarf.
     * Im Callback zeichnest du deine Elemente ab "top" und mit der Breite "width".
     */
    public void scrollView(GuiGraphicsExtractor g, String id, float x, float y, float w, float h, float contentH,
                           ScrollViews.Content content) {
        scrolls.draw(g, id, x, y, w, h, contentH, content);
    }

    // ======================= Widgets =======================

    public boolean button(GuiGraphicsExtractor g, String id, String label, float x, float y, float w, float h) {
        float t = anim(id + "#hover", hoverSound(id, hovered(x, y, w, h)) ? 1f : 0f, 18f);
        style().button(g, x, y, w, h, label, t);
        boolean c = clicked(x, y, w, h);
        if (c) UiSounds.click();
        return c;
    }

    protected boolean categoryButton(GuiGraphicsExtractor g, ItemStack stack, String id, String label,
                                     float x, float y, float sidebarW, float h, float textSize, boolean selected) {
        float[] hit = style().sidebarEntryHitbox(x, y, sidebarW, h);
        boolean hovered = hoverSound(id + "#nav", hovered(hit[0], hit[1], hit[2], hit[3]) && !selected);
        float t = spring(id + "#hover", hovered ? 1f : 0f, 260f, 24f);
        float sel = anim(id + "#sel", selected ? 1f : 0f, 16f);
        style().sidebarEntry(g, stack, label, x, y, sidebarW, h, textSize, hovered, t, sel);
        boolean c = clicked(hit[0], hit[1], hit[2], hit[3]);
        if (c && !selected) UiSounds.select();
        return c;
    }

    public boolean toggle(GuiGraphicsExtractor g, String id, float x, float y, float w, float h, boolean value) {
        hoverSound(id, hovered(x, y, w, h));
        float p = spring(id + "#on", value ? 1f : 0f, 340f, 21f);     // Knopf springt mit leichtem Überschwingen
        style().toggle(g, x, y, w, h, p);
        if (clicked(x, y, w, h)) {
            value = !value;
            UiSounds.toggle(value);
        }
        return value;
    }

    /** Expand-Toggle mit eigener Animation. Gibt den (eventuell geänderten) Zustand zurück. */
    public boolean expandToggle(GuiGraphicsExtractor g, String id, float x, float y, float size, boolean expanded) {
        float p = anim(id + "#exp", expanded ? 1f : 0f, 5f);
        float hv = anim(id + "#hover", hoverSound(id, hovered(x, y, size, size)) ? 1f : 0f, 18f);
        style().expandToggle(g, x, y, size, p, hv);
        if (clicked(x, y, size, size)) {
            expanded = !expanded;
            UiSounds.click();
        }
        return expanded;
    }

    /** Wie oben, aber mit eigenem Fortschritt (0..1). Zeichnet nur und meldet, ob geklickt wurde. */
    public boolean expandToggle(GuiGraphicsExtractor g, String id, float x, float y, float size, float progress) {
        float hv = anim(id + "#hover", hoverSound(id, hovered(x, y, size, size)) ? 1f : 0f, 18f);
        style().expandToggle(g, x, y, size, progress, hv);
        boolean c = clicked(x, y, size, size);
        if (c) UiSounds.click();
        return c;
    }

    /** Aufklapp-Button. Gibt den neuen Zustand zurück: open = dropToggle(g, "id", x, y, 18, open). */
    public boolean dropToggle(GuiGraphicsExtractor g, String id, float x, float y, float size, boolean expanded) {
        boolean c = clicked(x, y, size, size);
        boolean state = c ? !expanded : expanded;
        if (c) UiSounds.click();
        float hv = anim(id + "#hover", hoverSound(id, hovered(x, y, size, size)) ? 1f : 0f, 18f);
        float p = anim(id + "#open", state ? 1f : 0f, 10f);
        style().dropToggle(g, x, y, size, p, hv);
        return state;
    }

    public float slider(GuiGraphicsExtractor g, String id, float x, float y, float w, float value) {
        if (clicked(x - 6, y - 8, w + 12, 16)) in.setActive(id);
        if (in.dragging(id)) value = Anim.clamp01((mx - x) / w);
        style().slider(g, x, y, w, value);
        return value;
    }

    protected boolean itemSlot(GuiGraphicsExtractor g, String id, ItemStack stack,
                               float x, float y, float size, Ui.Glint glint) {
        float t = anim(id + "#hover", hoverSound(id, hovered(x, y, size, size)) ? 1f : 0f, 18f);
        style().itemSlot(g, stack, x, y, size, t, glint);
        boolean c = clicked(x, y, size, size);
        if (c) UiSounds.click();
        return c;
    }

    /** Löschen-Button. Gibt true zurück, wenn er angeklickt wurde. */
    public boolean deleteButton(GuiGraphicsExtractor g, String id, float x, float y, float size) {
        return deleteButton(g, id, x, y, size, false);
    }

    /**
     * Löschen-Button. Mit confirm = true muss man zweimal klicken: Der erste Klick färbt den Button rot,
     * erst ein zweiter Klick innerhalb von 2 Sekunden gibt true zurück.
     */
    public boolean deleteButton(GuiGraphicsExtractor g, String id, float x, float y, float size, boolean confirm) {
        long now = System.nanoTime();
        Long armedAt = armedDeletes.get(id);
        boolean isArmed = armedAt != null && now - armedAt < 2_000_000_000L;
        if (armedAt != null && !isArmed) armedDeletes.remove(id);

        float hv = anim(id + "#hover", (hoverSound(id, hovered(x, y, size, size)) || isArmed) ? 1f : 0f, 18f);
        float ar = anim(id + "#armed", isArmed ? 1f : 0f, 12f);
        style().deleteButton(g, x, y, size, hv, ar);

        if (clicked(x, y, size, size)) {
            if (!confirm || isArmed) {
                armedDeletes.remove(id);
                UiSounds.remove();
                return true;
            }
            armedDeletes.put(id, now);
            UiSounds.click();
        }
        return false;
    }

    // ======================= Textfeld =======================

    /**
     * Einzeiliges Textfeld. Gibt den aktuellen Text zurück: query = textField(g, "id", "Suchen…", x, y, w, 20, query).
     * Ändert man den Text von außen (z. B. query = ""), übernimmt das Feld ihn im nächsten Frame.
     */
    public String textField(GuiGraphicsExtractor g, String id, String placeholder,
                            float x, float y, float w, float h, String text) {
        return texts.draw(g, id, placeholder, x, y, w, h, text, 0f);
    }

    /** Wie oben, aber der Text beginnt {@code inset} weiter rechts (Platz für ein Icon). */
    public String textField(GuiGraphicsExtractor g, String id, String placeholder,
                            float x, float y, float w, float h, String text, float inset) {
        return texts.draw(g, id, placeholder, x, y, w, h, text, inset);
    }

    public boolean isTextFieldFocused(String id) { return in.isFocused(id); }

    /** True in dem Frame, in dem in diesem Textfeld Enter gedrückt wurde. */
    public boolean textFieldEntered(String id) { return in.entered(id); }

    public void focusTextField(String id) { in.focus(id); }
    public void blurTextFields() { in.blur(); }

    /** true, wenn irgendein Textfeld gerade getippt wird. */
    public boolean isTextFocused() { return in.anyFocused(); }


    /** true, wenn genau dieses Textfeld den Fokus hat. */
    public boolean isTextFocused(String id) { return in.isFocused(id); }

    /** Klicks in diesem Rechteck nehmen dem Textfeld den Fokus nicht. Jeden Frame aufrufen. */
    public void keepTextFocus(String id, float x, float y, float w, float h) {
        in.keepFocus(id, x, y, w, h);
    }
}
