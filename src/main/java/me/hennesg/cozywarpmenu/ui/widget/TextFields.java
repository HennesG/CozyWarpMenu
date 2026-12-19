package me.hennesg.cozywarpmenu.ui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import me.hennesg.cozywarpmenu.ui.input.UiInput;
import me.hennesg.cozywarpmenu.ui.style.UiStyles;
import me.hennesg.cozywarpmenu.ui.theme.ThemeManager;
import me.hennesg.cozywarpmenu.render.gui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;

import java.util.HashMap;
import java.util.Map;

/** Einzeilige Textfelder: Fokus, Cursor, Scrollen im Feld, Tippen, Einfügen. */
public final class TextFields {

    private static final int MAX_LENGTH = 64;
    private static final float SIZE = 8f, PAD = 6f, CLEAR_W = 14f;

    private static final class State {
        String text = "";
        String last = "";              // zuletzt zurückgegebener Text, erkennt Änderungen von außen
        int cursor;
        float scroll;
        long blinkStart = System.nanoTime();
    }

    private final UiInput in;
    private final Anims anims;
    private final Map<String, State> states = new HashMap<>();

    public TextFields(UiInput in, Anims anims) {
        this.in = in;
        this.anims = anims;
    }

    /**
     * Zeichnet das Feld und gibt den aktuellen Text zurück.
     * Ändert man den Text von außen (z. B. query = ""), übernimmt das Feld ihn im nächsten Frame.
     */
    public String draw(GuiGraphicsExtractor g, String id, String placeholder, float x, float y, float w, float h, String text,
                       float inset) {
        final float PAD = TextFields.PAD + inset;
        State st = states.computeIfAbsent(id, k -> new State());
        if (text == null) text = "";
        if (!text.equals(st.last)) {                     // von außen geändert
            st.text = text;
            st.cursor = st.text.length();
        }

        float innerW = w - PAD - TextFields.PAD - CLEAR_W;

        // Klicks: Löschen-Kreuz, sonst Fokus und Cursor setzen
        if (!st.text.isEmpty() && in.clicked(x + w - CLEAR_W - 4f, y, CLEAR_W + 4f, h)) {
            st.text = "";
            st.cursor = 0;
            st.scroll = 0f;
            in.focus(id);
            in.claimClickForField();
        } else if (in.clicked(x, y, w, h)) {
            in.focus(id);
            in.claimClickForField();
            st.cursor = indexAt(st.text, in.clickX() - (x + PAD) + st.scroll);
            st.blinkStart = System.nanoTime();
        }
        boolean focused = in.isFocused(id);

        // Cursor im sichtbaren Bereich halten
        float cursorX = Ui.textWidth(st.text.substring(0, st.cursor), SIZE);
        if (cursorX - st.scroll > innerW - 2f) st.scroll = cursorX - innerW + 2f;
        if (cursorX - st.scroll < 0f) st.scroll = cursorX;
        st.scroll = Math.max(0f, st.scroll);

        // ---- Zeichnen ----
        float f = anims.get(id + "#focus", focused ? 1f : 0f, 14f);
        float hv = anims.get(id + "#hover", in.hovered(x, y, w, h) ? 1f : 0f, 14f);
        UiStyles.active().textField(g, x, y, w, h, f, hv);

        final String shown = st.text;
        final float scroll = st.scroll, cx = cursorX;
        final float textY = y + (h - Ui.textHeight(SIZE)) / 2f;
        final boolean blink = focused && ((System.nanoTime() - st.blinkStart) / 530_000_000L) % 2 == 0;
        Ui.clip(g, x + PAD, y, innerW, h, () -> {
            if (shown.isEmpty()) {
                Ui.text(g, placeholder, x + PAD, textY, ThemeManager.current().textMuted(), SIZE);
            } else {
                Ui.text(g, shown, x + PAD - scroll, textY, ThemeManager.current().text(), SIZE);
            }
            if (blink) {
                UiStyles.active().textCursor(g, x + PAD + cx - scroll, y + 4f, h - 8f);
            }
        });

        if (!st.text.isEmpty()) {
            Ui.centeredText(g, "×", x + w - CLEAR_W / 2f - 4f, textY - 0.5f, ThemeManager.current().textSecondary(), SIZE + 2f);
        }

        st.last = st.text;
        return st.text;
    }

    // ======================= Tastatur =======================

    /** @return true, wenn ein Feld den Fokus hat und das Zeichen übernommen hat. */
    public boolean charTyped(int codepoint) {
        State st = focusedState();
        if (st == null) return false;
        insert(st, new String(Character.toChars(codepoint)));
        return true;
    }

    /** @return true, wenn ein Feld den Fokus hat. Dann verschluckt es alle Tasten. */
    public boolean keyPressed(KeyEvent event) {
        State st = focusedState();
        if (st == null) return false;

        st.blinkStart = System.nanoTime();
        switch (event.key()) {
            case InputConstants.KEY_ESCAPE -> in.blur();                                   // erst den Fokus lösen
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> in.markEntered();
            case InputConstants.KEY_BACKSPACE -> {
                if (st.cursor > 0) {
                    st.text = st.text.substring(0, st.cursor - 1) + st.text.substring(st.cursor);
                    st.cursor--;
                }
            }
            case InputConstants.KEY_DELETE -> {
                if (st.cursor < st.text.length()) {
                    st.text = st.text.substring(0, st.cursor) + st.text.substring(st.cursor + 1);
                }
            }
            case InputConstants.KEY_LEFT -> st.cursor = Math.max(0, st.cursor - 1);
            case InputConstants.KEY_RIGHT -> st.cursor = Math.min(st.text.length(), st.cursor + 1);
            case InputConstants.KEY_HOME -> st.cursor = 0;
            case InputConstants.KEY_END -> st.cursor = st.text.length();
            case InputConstants.KEY_V -> {                                                  // Strg+V
                if (event.hasControlDown()) insert(st, Minecraft.getInstance().keyboardHandler.getClipboard());
            }
            default -> { }
        }
        return true;
    }

    private State focusedState() {
        String id = in.focused();
        return id == null ? null : states.get(id);
    }

    /** Index im Text, dessen Zeichengrenze am nächsten bei relX liegt. */
    private static int indexAt(String text, float relX) {
        if (relX <= 0f) return 0;
        float prev = 0f;
        for (int i = 1; i <= text.length(); i++) {
            float w = Ui.textWidth(text.substring(0, i), SIZE);
            if (relX < (prev + w) / 2f) return i - 1;
            prev = w;
        }
        return text.length();
    }

    private static void insert(State st, String s) {
        StringBuilder clean = new StringBuilder();
        s.codePoints().filter(cp -> cp >= 32 && cp != 127).forEach(clean::appendCodePoint);   // keine Steuerzeichen
        int room = MAX_LENGTH - st.text.length();
        if (clean.isEmpty() || room <= 0) return;
        String add = clean.length() > room ? clean.substring(0, room) : clean.toString();
        st.text = st.text.substring(0, st.cursor) + add + st.text.substring(st.cursor);
        st.cursor += add.length();
        st.blinkStart = System.nanoTime();
    }
}
