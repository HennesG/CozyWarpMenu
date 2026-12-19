package me.hennesg.cozywarpmenu.render.gui;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import me.hennesg.cozywarpmenu.render.RenderAssets;
import me.hennesg.cozywarpmenu.render.Anim;
import me.hennesg.cozywarpmenu.render.color.Colors;
import me.hennesg.cozywarpmenu.render.image.Fit;
import me.hennesg.cozywarpmenu.render.image.Image;
import me.hennesg.cozywarpmenu.render.image.Images;
import me.hennesg.cozywarpmenu.render.text.Text;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Alle Koordinaten und Größen sind VIRTUELLE Einheiten (siehe REFERENCE_HEIGHT).
 * Zeichne immer innerhalb von begin/end bzw. scaled(...).
 */
public final class Ui {

    private static final Identifier SHADER =
            Identifier.fromNamespaceAndPath(RenderAssets.NAMESPACE, "core/rounded_rect");

    public static final RenderPipeline ROUNDED_RECT = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(RenderAssets.NAMESPACE, "pipeline/gui_rounded_rect"))
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .build());

    private static final int FILL = 0, SHADOW = 1, OUTLINE = 2, GLOW = 3, HUE = 4, CHECKER = 5, SAT_VAL = 6;

    /** Das Fenster ist (REFERENCE_HEIGHT / userScale) Einheiten hoch. 360 = bei 1080p entspricht 1 Einheit 3 Pixeln. */
    public static final float REFERENCE_HEIGHT = 360f;

    /** Nutzer-Regler für die Größe der gesamten UI (z. B. 0.8 bis 1.5). Größer = alles größer. */
    public static float userScale = 1f;

    /** Rechteckkanten auf ganze Bildschirmpixel runden (schärfere dünne Linien). */
    public static boolean pixelSnap = true;

    public static float defaultTextSize = 9f;

    private Ui() {}

    public static void init() {
        Images.init();
    }

    // ======================= Skalierung =======================

    /** GUI-Einheiten (Minecraft) pro virtueller Einheit. */
    public static float factor() {
        Window w = Minecraft.getInstance().getWindow();
        return (float) (w.getHeight() * userScale / (REFERENCE_HEIGHT * w.getGuiScale()));
    }

    public static void begin(GuiGraphicsExtractor g) {
        float f = factor();
        g.pose().pushMatrix();
        g.pose().scale(f, f);
    }

    public static void end(GuiGraphicsExtractor g) {
        g.pose().popMatrix();
    }

    /** Alles im Runnable wird im virtuellen Koordinatensystem gezeichnet. */
    public static void scaled(GuiGraphicsExtractor g, Runnable drawing) {
        begin(g);
        try {
            drawing.run();
        } finally {
            end(g);
        }
    }

    /** Sichtbare Breite/Höhe in virtuellen Einheiten, z. B. um Elemente rechts oder unten zu verankern. */
    public static float virtualWidth() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth() / factor();
    }

    public static float virtualHeight() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight() / factor();
    }

    // ======================= Maus =======================

    /** Mausposition in virtuellen Einheiten (für Screens, im HUD ist die Maus gesperrt). */
    public static float mouseX() {
        Minecraft mc = Minecraft.getInstance();
        Window w = mc.getWindow();
        double gui = mc.mouseHandler.xpos() * w.getGuiScaledWidth() / w.getScreenWidth();
        return (float) (gui / factor());
    }

    public static float mouseY() {
        Minecraft mc = Minecraft.getInstance();
        Window w = mc.getWindow();
        double gui = mc.mouseHandler.ypos() * w.getGuiScaledHeight() / w.getScreenHeight();
        return (float) (gui / factor());
    }

    /** Rechnet eine Position in GUI-Einheiten (z. B. von Screen.render) in virtuelle Einheiten um. */
    public static float toVirtual(double guiCoordinate) {
        return (float) (guiCoordinate / factor());
    }

    public static boolean hovered(float mouseX, float mouseY, float x, float y, float w, float h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    public static boolean hovered(float x, float y, float w, float h) {
        return hovered(mouseX(), mouseY(), x, y, w, h);
    }

    // ======================= Formen =======================

    public static void roundedRect(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius, int color) {
        submit(g, x, y, w, h, FILL, radius, 1, 0, color, color, color, color);
    }

    public static void gradientV(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius, int top, int bottom) {
        submit(g, x, y, w, h, FILL, radius, 1, 0, top, top, bottom, bottom);
    }

    public static void gradientH(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius, int left, int right) {
        submit(g, x, y, w, h, FILL, radius, 1, 0, left, right, right, left);
    }

    /** Vier Eckfarben: oben-links, oben-rechts, unten-rechts, unten-links. */
    public static void gradient4(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius,
                                 int tl, int tr, int br, int bl) {
        submit(g, x, y, w, h, FILL, radius, 1, 0, tl, tr, br, bl);
    }

    /** Rahmen, Strich innen am Rand. thickness in Einheiten (Auflösung 0.25, max 15.75). */
    public static void outline(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius, float thickness, int color) {
        submit(g, x, y, w, h, OUTLINE, radius, 1, thickness, color, color, color, color);
    }

    /** Weicher Schatten, unter die Form zeichnen. blur = Reichweite in Einheiten (max. 127). */
    public static void shadow(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius, float blur, int color) {
        submit(g, x, y, w, h, SHADOW, radius, (int) Math.ceil(blur), 0, color, color, color, color);
    }

    /** Leuchten um die Form, nur außerhalb. */
    public static void glow(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius, float blur, int color) {
        submit(g, x, y, w, h, GLOW, radius, (int) Math.ceil(blur), 0, color, color, color, color);
    }

    public static void circle(GuiGraphicsExtractor g, float cx, float cy, float r, int color) {
        roundedRect(g, cx - r, cy - r, r * 2, r * 2, r, color);
    }

    public static void ring(GuiGraphicsExtractor g, float cx, float cy, float r, float thickness, int color) {
        outline(g, cx - r, cy - r, r * 2, r * 2, r, thickness, color);
    }

    public static void pill(GuiGraphicsExtractor g, float x, float y, float w, float h, int color) {
        roundedRect(g, x, y, w, h, h / 2f, color);
    }

    public static void hLine(GuiGraphicsExtractor g, float x, float y, float length, float thickness, int color) {
        roundedRect(g, x, y, length, thickness, thickness / 2f, color);
    }

    public static void vLine(GuiGraphicsExtractor g, float x, float y, float length, float thickness, int color) {
        roundedRect(g, x, y, thickness, length, thickness / 2f, color);
    }

    /** Regenbogen von links nach rechts (Farbton 0..1). */
    public static void hueBar(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius) {
        int c = Colors.WHITE;
        submit(g, x, y, w, h, HUE, radius, 1, 0, c, c, c, c);
    }

    /** Graues Schachbrett, zeigt Transparenz an. */
    public static void checker(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius) {
        int c = Colors.WHITE;
        submit(g, x, y, w, h, CHECKER, radius, 1, 0, c, c, c, c);
    }

    /** Sättigung (nach rechts) und Helligkeit (nach oben) für einen Farbton. hueColor = reiner Farbton. */
    public static void saturationValue(GuiGraphicsExtractor g, float x, float y, float w, float h,
                                       float radius, int hueColor) {
        submit(g, x, y, w, h, SAT_VAL, radius, 1, 0, hueColor, hueColor, hueColor, hueColor);
    }

    // ======================= Bausteine =======================

    public static void panel(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius, int fill, int border, int shadowColor) {
        shadow(g, x, y + 3, w, h, radius, 12, shadowColor);
        roundedRect(g, x, y, w, h, radius, fill);
        outline(g, x, y, w, h, radius, .4f, border);
    }

    public static void panel(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius, int fill, int border) {
        roundedRect(g, x, y, w, h, radius, fill);
        outline(g, x, y, w, h, radius, .4f, border);
    }

    public static void progressBar(GuiGraphicsExtractor g, float x, float y, float w, float h,
                                   float progress, int fill, int background) {
        pill(g, x, y, w, h, background);
        float p = Anim.clamp01(progress);
        if (p > 0f) pill(g, x, y, Math.max(h, w * p), h, fill);
    }

    public static void toggle(GuiGraphicsExtractor g, float x, float y, float w, float h,
                              float progress, int onColor, int offColor) {
        pill(g, x, y, w, h, Colors.lerp(offColor, onColor, progress));
        float r = h / 2f - 2;
        float knobX = x + h / 2f + progress * (w - h);
        shadow(g, knobX - r, y + 2, r * 2, r * 2, r, 4, 0x60000000);
        circle(g, knobX, y + h / 2f, r, Colors.WHITE);
    }

    public static void slider(GuiGraphicsExtractor g, float x, float y, float w, float value, int accent, int track) {
        float trackH = 4;
        float v = Anim.clamp01(value);
        pill(g, x, y - trackH / 2f, w, trackH, track);
        if (v > 0f) pill(g, x, y - trackH / 2f, Math.max(trackH, w * v), trackH, accent);
        float kx = x + w * v;
        glow(g, kx - 6, y - 6, 12, 12, 6, 8, Colors.withAlpha(accent, 0.6f));
        circle(g, kx, y, 6, Colors.WHITE);
    }

    // ======================= Icon-Buttons =======================

    /** Expand-Toggle. progress: 0 = aufklappbar (Pfeile nach außen), 1 = zuklappbar (nach innen). */
    public static void expandToggle(GuiGraphicsExtractor g, float x, float y, float size,
                                    float progress, float hover,
                                    int bg, int bgHover, int fg, int accent) {
        float k = size / 24f;                                  // alle Maße unten gelten für ein 24er-Quadrat
        float cx = x + size / 2f, cy = y + size / 2f;
        float corner = size * 0.28f;

        // Hintergrund mit Hover
        if (hover > 0.01f) {
            glow(g, x, y, size, size, corner, 6f * k, Colors.withAlpha(accent, 0.30f * hover));
        }
        roundedRect(g, x, y, size, size, corner, Colors.lerp(bg, bgHover, hover));
        outline(g, x, y, size, size, corner, Math.max(0.5f, 0.75f * k),
                Colors.lerp(Colors.withAlpha(Colors.WHITE, 0.08f), Colors.withAlpha(accent, 0.8f), hover));

        // Animation: Pfeile drehen sich um 180 Grad und werden dabei kurz kleiner
        float e = Anim.easeInOutCubic(Anim.clamp01(progress));
        float angle = e * (float) Math.PI;
        float pop = 1f - 0.18f * (float) Math.sin(Math.PI * e);
        float grow = 1f + 0.06f * hover;

        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(k * grow, k * grow);
        try {
            expandArrow(g, angle, pop, fg);                    // Pfeil oben rechts

            g.pose().rotate((float) Math.PI);                  // Punktspiegelung: derselbe Pfeil unten links
            expandArrow(g, angle, pop, fg);
        } finally {
            g.pose().popMatrix();
        }
    }

    /** Aufklapp-Button: dunkles Quadrat mit Winkel. progress 0 = zu (Winkel unten), 1 = offen (Winkel oben). */
    public static void dropToggle(GuiGraphicsExtractor g, float x, float y, float size, float progress, float hover,
                                  int bg, int bgHover, int fg) {
        float k = size / 24f;
        float cx = x + size / 2f, cy = y + size / 2f;
        float corner = size * 0.25f;

        roundedRect(g, x, y, size, size, corner, Colors.lerp(bg, bgHover, hover));
        outline(g, x, y, size, size, corner, Math.max(0.5f, 0.75f * k),
                Colors.withAlpha(Colors.WHITE, 0.08f + 0.06f * hover));

        // Drehung: zu = 180° (zeigt nach unten), offen = 0° (zeigt nach oben)
        float p = Anim.easeInOutCubic(Anim.clamp01(progress));
        float angle = (1f - p) * (float) Math.PI;

        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(k, k);
        g.pose().rotate(angle);
        try {
            // Winkel ^ im 24er-Raster
            stroke(g, -3f, 1.6f, 0f, -1.6f, 1.4f, fg);
            stroke(g, 0f, -1.6f, 3f, 1.6f, 1.4f, fg);
        } finally {
            g.pose().popMatrix();
        }
    }

    // Maße eines Pfeils in 24er-Einheiten, relativ zur Pfeilmitte (zum Nachstellen)
    private static final float ARROW_STROKE = 2.0f;            // Strichstärke
    private static final float ARROW_CENTER = 4.4f;            // Abstand der Pfeilmitte vom Mittelpunkt der Fläche (diagonal)
    private static final float ARROW_HALF = 2.1f;              // halbe Länge des Schafts (pro Achse)
    private static final float ARROW_HEAD = 5.0f;              // Länge der beiden Striche an der Spitze

    private static void expandArrow(GuiGraphicsExtractor g, float angle, float pop, int color) {
        g.pose().pushMatrix();
        g.pose().translate(ARROW_CENTER, -ARROW_CENTER);       // zur Pfeilmitte (oben rechts)
        g.pose().rotate(angle);
        g.pose().scale(pop, pop);
        try {
            float h = ARROW_HALF;
            float tipX = h, tipY = -h;                          // Spitze
            stroke(g, tipX, tipY, -h, h, ARROW_STROKE, color);                // Schaft
            stroke(g, tipX, tipY, tipX - ARROW_HEAD, tipY, ARROW_STROKE, color);   // Spitze: Strich nach links
            stroke(g, tipX, tipY, tipX, tipY + ARROW_HEAD, ARROW_STROKE, color);   // Spitze: Strich nach unten
        } finally {
            g.pose().popMatrix();
        }
    }

    /** Linie mit runden Enden von (x1, y1) nach (x2, y2) in den aktuellen Koordinaten. */
    private static void stroke(GuiGraphicsExtractor g, float x1, float y1, float x2, float y2,
                               float thickness, int color) {
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.hypot(dx, dy);
        if (len < 1e-4f) return;

        g.pose().pushMatrix();
        g.pose().translate((x1 + x2) / 2f, (y1 + y2) / 2f);
        g.pose().rotate((float) Math.atan2(dy, dx));
        roundedRect(g, -(len + thickness) / 2f, -thickness / 2f, len + thickness, thickness, thickness / 2f, color);
        g.pose().popMatrix();
    }

    /** Löschen-Button. hover 0..1, armed 0..1 (Bestätigung abwarten: Button komplett rot). */
    public static void deleteButton(GuiGraphicsExtractor g, float x, float y, float size,
                                    float hover, float armed,
                                    int bg, int bgHover, int fg, int danger) {
        float k = size / 24f;                                  // alle Maße unten gelten für ein 24er-Quadrat
        float cx = x + size / 2f, cy = y + size / 2f;
        float corner = size * 0.25f;
        float t = Math.max(hover, armed);

        // In Ruhe kein Hintergrund. Hover: Hauch von Rot. Bestätigung: kräftiges Rot mit Glow.
        if (armed > 0.01f) {
            glow(g, x, y, size, size, corner, 6f * k, Colors.withAlpha(danger, 0.35f * armed));
        }
        int fill = Colors.lerp(Colors.withAlpha(danger, 0.12f * hover), Colors.withAlpha(danger, 0.9f), armed);
        if (Colors.alpha(fill) > 0) roundedRect(g, x, y, size, size, corner, fill);

        // Symbolfarbe: grau, bei Hover helles Rot, im Bestätigungsmodus weiß auf rotem Grund
        int icon = Colors.lerp(Colors.lerp(fg, Colors.brighten(danger, 0.35f), hover), Colors.WHITE, armed);

        // Der Deckel öffnet sich: kippt um den linken Rand nach oben, mit kleinem Überschwingen
        float open = Anim.easeOutBack(Anim.clamp01(t));
        float angle = open * (float) Math.toRadians(18);
        float lift = 0.8f * open;
        float line = 1.0f;                                     // Strichstärke wie im Entwurf

        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(k, k);
        try {
            // Eimer: gerade Seiten, unten abgerundet, keine Rillen
            outline(g, -3.5f, -3f, 7f, 8f, 1.2f, line, icon);

            // Deckel mit Griff, gedreht um den linken Rand
            g.pose().translate(0f, -lift);
            g.pose().translate(-4.5f, -3f);
            g.pose().rotate(-angle);
            g.pose().translate(4.5f, 3f);
            stroke(g, -4.5f, -3f, 4.5f, -3f, line, icon);              // Deckel
            outline(g, -2f, -5f, 4f, 2f, 0.9f, line, icon);           // Griff (untere Kante liegt auf dem Deckel)
        } finally {
            g.pose().popMatrix();
        }
    }

    // ======================= Bilder und GIFs =======================

    /** Bild auf das Rechteck gestreckt. */
    public static void image(GuiGraphicsExtractor g, Image img, float x, float y, float w, float h) {
        Images.draw(g, img, x, y, w, h, 0f, Fit.STRETCH, Colors.WHITE);
    }

    /** Bild mit abgerundeten Ecken. */
    public static void image(GuiGraphicsExtractor g, Image img, float x, float y, float w, float h, float radius) {
        Images.draw(g, img, x, y, w, h, radius, Fit.STRETCH, Colors.WHITE);
    }

    /** Bild mit Rundung und Anpassung (COVER, CONTAIN, STRETCH). */
    public static void image(GuiGraphicsExtractor g, Image img, float x, float y, float w, float h,
                             float radius, Fit fit) {
        Images.draw(g, img, x, y, w, h, radius, fit, Colors.WHITE);
    }

    /** Wie oben, plus Farbton und Transparenz: tint = Colors.withAlpha(Colors.WHITE, 0.5f) blendet halb aus. */
    public static void image(GuiGraphicsExtractor g, Image img, float x, float y, float w, float h,
                             float radius, Fit fit, int tint) {
        Images.draw(g, img, x, y, w, h, radius, fit, tint);
    }

    /** Rundes Bild (Avatar), füllt den Kreis mit mittigem Ausschnitt. */
    public static void circleImage(GuiGraphicsExtractor g, Image img, float cx, float cy, float r) {
        Images.draw(g, img, cx - r, cy - r, r * 2, r * 2, r, Fit.COVER, Colors.WHITE);
    }

    /** Rundet ein Rechteck auf ganze Bildschirmpixel. Gibt {x, y, w, h} zurück. */
    public static float[] snapRect(GuiGraphicsExtractor g, float x, float y, float w, float h) {
        Matrix3x2f pose = g.pose();
        if (pixelSnap && Math.abs(pose.m01()) < 1e-6f && Math.abs(pose.m10()) < 1e-6f
                && pose.m00() > 0f && pose.m11() > 0f) {
            float gs = (float) Minecraft.getInstance().getWindow().getGuiScale();
            float x0 = Math.round((pose.m00() * x + pose.m20()) * gs);
            float y0 = Math.round((pose.m11() * y + pose.m21()) * gs);
            float x1 = Math.max(x0 + 1, Math.round((pose.m00() * (x + w) + pose.m20()) * gs));
            float y1 = Math.max(y0 + 1, Math.round((pose.m11() * (y + h) + pose.m21()) * gs));
            return new float[]{
                    (x0 / gs - pose.m20()) / pose.m00(),
                    (y0 / gs - pose.m21()) / pose.m11(),
                    (x1 - x0) / gs / pose.m00(),
                    (y1 - y0) / gs / pose.m11()};
        }
        return new float[]{x, y, w, h};
    }

    // ======================= Items =======================

    public enum Glint {
        /** Wie im Spiel: Glint nur, wenn das Item verzaubert ist. */
        DEFAULT,
        /** Glint immer an. */
        ON,
        /** Glint immer aus, auch bei verzauberten Items. */
        OFF
    }

    /**
     * Liefert einen Stack mit dem gewünschten Glint (eine Kopie, das Original bleibt unverändert).
     * Wenn du denselben Stack jeden Frame zeichnest, ruf das einmal vorher auf und speichere das Ergebnis.
     */
    public static ItemStack withGlint(ItemStack stack, Glint glint) {
        if (stack == null || glint == Glint.DEFAULT) return stack;
        if (glint == Glint.ON && stack.hasFoil()) return stack;
        if (glint == Glint.OFF && !stack.hasFoil()) return stack;
        ItemStack copy = stack.copy();
        copy.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, glint == Glint.ON);
        return copy;
    }

    /** Item in size x size Einheiten (16 = Originalgröße, wie in Vanilla). */
    public static void item(GuiGraphicsExtractor g, ItemStack stack, float x, float y, float size) {
        item(g, stack, x, y, size, Glint.DEFAULT);
    }

    /** enchanted = true erzwingt den Glint. */
    public static void item(GuiGraphicsExtractor g, ItemStack stack, float x, float y, float size, boolean enchanted) {
        item(g, stack, x, y, size, enchanted ? Glint.ON : Glint.DEFAULT);
    }

    public static void item(GuiGraphicsExtractor g, ItemStack stack, float x, float y, float size, Glint glint) {
        if (stack == null || stack.isEmpty()) return;

        // Auf ganze Bildschirmpixel legen, sonst wirkt das Item unscharf
        float[] r = snapRect(g, x, y, size, size);
        float s = r[2] / 16f;

        g.pose().pushMatrix();
        g.pose().translate(r[0], r[1]);
        g.pose().scale(s, s);
        g.item(withGlint(stack, glint), 0, 0);
        g.pose().popMatrix();
    }

    /** Fertiger Slot: abgerundeter Hintergrund, Item und Zusätze. hover = 0..1 für eine Hover-Animation. */
    public static void itemSlot(GuiGraphicsExtractor g, ItemStack stack, float x, float y, float size,
                                float hover, int accent, Glint glint,
                                int slot, int slotHover, int slotBorder) {
        float r = size * 0.2f;
        roundedRect(g, x, y, size, size, r, Colors.lerp(slot, slotHover, hover));
        outline(g, x, y, size, size, r, 1, Colors.lerp(slotBorder, Colors.withAlpha(accent, 0.9f), hover));

        float pad = size * 0.125f, inner = size - pad * 2f;
        item(g, stack, x + pad, y + pad, inner, glint);
    }

    // ======================= Text =======================

    public static void text(GuiGraphicsExtractor g, String s, float x, float y, int color) {
        Text.draw(g, s, x, y, defaultTextSize, color);
    }

    public static void text(GuiGraphicsExtractor g, String s, float x, float y, Colors.TextColor color) {
        Text.draw(g, s, x, y, defaultTextSize, color);
    }

    public static void text(GuiGraphicsExtractor g, String s, float x, float y, int color, float size) {
        Text.draw(g, s, x, y, size, color);
    }

    public static void text(GuiGraphicsExtractor g, String s, float x, float y, Colors.TextColor color, float size) {
        Text.draw(g, s, x, y, size, color);
    }

    public static void text(GuiGraphicsExtractor g, String s, float x, float y, int color, float size, boolean shadow) {
        Text.draw(g, s, x, y, size, color, shadow);
    }

    public static void text(GuiGraphicsExtractor g, String s, float x, float y, Colors.TextColor color, float size, boolean shadow) {
        Text.draw(g, s, x, y, size, color, shadow);
    }

    public static void centeredText(GuiGraphicsExtractor g, String s, float centerX, float y, int color, float size) {
        Text.drawCentered(g, s, centerX, y, size, color);
    }

    public static float textWidth(String s, float size) { return Text.width(s, size); }
    public static float textHeight(float size) { return Text.height(size); }

    // ======================= Hilfen =======================

    public static void clip(GuiGraphicsExtractor g, float x, float y, float w, float h, Runnable drawing) {
        g.enableScissor(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h));
        try {
            drawing.run();
        } finally {
            g.disableScissor();
        }
    }

    // ======================= intern =======================

    private static void submit(GuiGraphicsExtractor g, float x, float y, float w, float h, int mode, float radius,
                               int expand, float thick, int tl, int tr, int br, int bl) {
        if (w <= 0 || h <= 0) return;
        Matrix3x2f pose = g.pose();

        // Pixel-Snapping: Ecken in Bildschirmpixel umrechnen, runden und zurückrechnen (nur ohne Drehung)
        if (pixelSnap && Math.abs(pose.m01()) < 1e-6f && Math.abs(pose.m10()) < 1e-6f
                && pose.m00() > 0f && pose.m11() > 0f) {
            float gs = (float) Minecraft.getInstance().getWindow().getGuiScale();
            float x0 = Math.round((pose.m00() * x + pose.m20()) * gs);
            float y0 = Math.round((pose.m11() * y + pose.m21()) * gs);
            float x1 = Math.max(x0 + 1, Math.round((pose.m00() * (x + w) + pose.m20()) * gs));
            float y1 = Math.max(y0 + 1, Math.round((pose.m11() * (y + h) + pose.m21()) * gs));
            x = (x0 / gs - pose.m20()) / pose.m00();
            y = (y0 / gs - pose.m21()) / pose.m11();
            w = (x1 - x0) / gs / pose.m00();
            h = (y1 - y0) / gs / pose.m11();
        }

        float r = Math.max(0f, Math.min(radius, Math.min(w, h) / 2f));
        g.guiRenderState.addGuiElement(new RoundedRectRenderState(
                new Matrix3x2f(pose), x, y, w, h, mode, r,
                Math.max(1, Math.min(expand, 127)), Math.min(thick, 15.75f),
                tl, tr, br, bl, g.scissorStack.peek()));
    }

    // ======================= Entities =======================

    /** Farben der ESP-Box in der UI-Vorschau. An deine ESP-Farben anpassen. */
    public static int espFill = Colors.argb(100, 255, 0, 0);
    public static int espEdge = Colors.argb(255, 255, 70, 70);

    /** Wie viel vom Rechteck das Entity ausfüllt (0.85 = 85 %). */
    public static float entityFill = 0.85f;

    /** Entity mit fester Blickrichtung. yaw und pitch in Grad, 0 = schaut den Betrachter an. */
    public static void renderEntity(GuiGraphicsExtractor g, LivingEntity entity,
                                    float x, float y, float w, float h,
                                    float yaw, float pitch, boolean espBox) {
        renderEntity(g, entity, x, y, w, h, yaw, 0f, pitch, espBox, espFill, espEdge);
    }

    /** Entity, das der Maus mit Körper und Kopf folgt. mouseX/mouseY in virtuellen Einheiten (mx, my im UiScreen). */
    public static void renderEntityFollowMouse(GuiGraphicsExtractor g, LivingEntity entity,
                                               float x, float y, float w, float h,
                                               float mouseX, float mouseY, boolean espBox) {
        float cx = x + w / 2f;
        float cy = y + h * 0.35f;                           // Blickpunkt etwas oberhalb der Mitte, wie im Inventar
        float ax = (float) Math.atan((cx - mouseX) / 40.0);
        float ay = (float) Math.atan((cy - mouseY) / 40.0);
        renderEntity(g, entity, x, y, w, h, ax * 20f, ax * 20f, -ay * 20f, espBox, espFill, espEdge);
    }

    /**
     * Hauptmethode. bodyYaw = Drehung des Körpers, headYaw = zusätzliche Kopfdrehung, pitch = Kopfneigung (alles Grad).
     * boxFill/boxEdge = Farben der ESP-Box, nur relevant wenn espBox true ist.
     */
    public static void renderEntity(GuiGraphicsExtractor g, LivingEntity entity,
                                    float x, float y, float w, float h,
                                    float bodyYaw, float headYaw, float pitch,
                                    boolean espBox, int boxFill, int boxEdge) {
        if (entity == null || w <= 0 || h <= 0) return;

        // Der Entity-Renderer kennt unsere Pose nicht: Rechteck in GUI-Einheiten umrechnen
        Matrix3x2f pose = g.pose();
        int gx0 = Math.round(pose.m00() * x + pose.m20());
        int gy0 = Math.round(pose.m11() * y + pose.m21());
        int gx1 = Math.round(pose.m00() * (x + w) + pose.m20());
        int gy1 = Math.round(pose.m11() * (y + h) + pose.m21());
        if (gx1 <= gx0 || gy1 <= gy0) return;

        float bbW = Math.max(entity.getBbWidth(), 0.1f);
        float bbH = Math.max(entity.getBbHeight(), 0.1f);

        // Maßstab: GUI-Einheiten pro Block, so dass das Entity ins Rechteck passt
        float scale = Math.min((gx1 - gx0) / bbW, (gy1 - gy0) / bbH) * entityFill;

        // Die ESP-Box zentriert im (gerundeten) Rechteck, zurück in virtuelle Einheiten
        float bx = 0, by = 0, bw = 0, bh = 0;
        if (espBox) {
            float cxG = (gx0 + gx1) / 2f, cyG = (gy0 + gy1) / 2f;
            float boxWG = bbW * scale, boxHG = bbH * scale;
            bx = (cxG - boxWG / 2f - pose.m20()) / pose.m00();
            by = (cyG - boxHG / 2f - pose.m21()) / pose.m11();
            bw = boxWG / pose.m00();
            bh = boxHG / pose.m11();
            roundedRect(g, bx, by, bw, bh, 2f, boxFill);            // Füllung hinter dem Modell
        }

        // Render-Zustand des Entities holen und feste Blickrichtung setzen
        EntityRenderState state = renderStateOf(entity);
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 180f + bodyYaw;
            living.yRot = headYaw;
            living.xRot = pitch;
        }

        // Entity-Mitte liegt in der Rechteckmitte: Modell um die halbe Höhe nach oben verschieben
        Vector3f translation = new Vector3f(0f, bbH / 2f, 0f);
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
        g.entity(state, scale, translation, rotation, null, gx0, gy0, gx1, gy1);

        if (espBox) {
            outline(g, bx, by, bw, bh, 2f, 1f, boxEdge);             // Rand vor dem Modell
        }
    }

    private static <E extends LivingEntity> EntityRenderState renderStateOf(E entity) {
        EntityRenderer<? super E, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        return renderer.createRenderState(entity, 1.0f);
    }
}