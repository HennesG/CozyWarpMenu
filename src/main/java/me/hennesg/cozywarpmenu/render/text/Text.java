package me.hennesg.cozywarpmenu.render.text;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import me.hennesg.cozywarpmenu.render.RenderAssets;
import me.hennesg.cozywarpmenu.render.color.Colors;
import org.joml.Matrix3x2f;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import com.mojang.blaze3d.platform.Window;
import me.hennesg.cozywarpmenu.render.gui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;

/**
 * Eigener Text-Renderer: rastert Inter per stb_truetype in die echte Bildschirmgröße,
 * legt die Buchstaben in einen Atlas und zeichnet sie mit linearem Filter.
 * Größen (size) sind in GUI-Pixeln, ähnlich wie CSS-font-size.
 */
public final class Text {

    // ---------- Schriftdaten (einmal geladen) ----------
    private static final STBTTFontinfo FONT = STBTTFontinfo.create();
    private static ByteBuffer fontData;     // muss so lange leben wie FONT
    private static boolean loaded;
    private static float emScale1;          // Skalierungsfaktor für Schriftgröße 1 px
    private static int ascent, descent, lineGap;   // in Schrift-Einheiten
    private static final Map<Integer, Float> ADVANCE_UNITS = new HashMap<>();

    // ---------- Atlanten, einer pro Bildschirm-Pixelgröße ----------
    private static final Map<Integer, Atlas> ATLASES = new HashMap<>();
    // Erlaubte Schriftgrößen in Bildschirmpixeln. Dazwischen wird leicht nachskaliert.
    private static final int[] PX_STEPS = {
            6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24,
            26, 28, 30, 32, 36, 40, 44, 48, 56, 64, 72, 80, 96, 112, 128, 160, 192, 256};
    /** Wie stark der Schatten gegenüber der Textfarbe abgedunkelt wird (0 = gleiche Farbe, 1 = schwarz). */
    public static float shadowDarkness = 0.65f;

    /**
     * true = Minecraft-Schrift (Pixel-Font) statt Inter. Die Größe wird dann so gerundet, dass ein
     * Schrift-Pixel immer eine ganze Zahl Bildschirmpixel breit ist, damit die Buchstaben scharf bleiben.
     */
    public static boolean pixelFont = false;
    /** Schriftgröße, bei der ein Pixel der Minecraft-Schrift genau eine virtuelle Einheit groß ist. */
    private static final float PIXEL_BASE_SIZE = 8f;

    private static int nearestStep(float px) {
        int best = PX_STEPS[0];
        for (int step : PX_STEPS) {
            if (Math.abs(step - px) < Math.abs(best - px)) best = step;
        }
        return best;
    }

    private Text() {}

    // ======================= Öffentliche API =======================

    public static void draw(GuiGraphicsExtractor g, String s, float x, float y, float size, int color) {
        draw(g, s, x, y, size, color, false);
    }

    public static void draw(GuiGraphicsExtractor g, String s, float x, float y, float size, int color, boolean shadow) {
        if (Colors.alpha(color) == 0) return;
        draw(g, s, x, y, size, Colors.solid(color), shadow);
    }

    /** Text mit Farbverlauf oder Welle, z. B. Colors.wave(...). */
    public static void draw(GuiGraphicsExtractor g, String s, float x, float y, float size, Colors.TextColor color) {
        draw(g, s, x, y, size, color, false);
    }

    public static void draw(GuiGraphicsExtractor g, String s, float x, float y, float size,
                            Colors.TextColor color, boolean shadow) {
        if (s == null || s.isEmpty()) return;
        if (pixelFont) {
            drawPixel(g, s, x, y, size, color, shadow);
            return;
        }
        ensureLoaded();
        if (shadow) {
            float o = size * 0.12f;
            // Pro Stelle im Text dieselbe Farbe, nur dunkler (Deckkraft bleibt erhalten)
            Colors.TextColor shadowColor = u -> Colors.darken(color.at(u), shadowDarkness);
            emit(g, s, x + o, y + o, size, shadowColor);
        }
        emit(g, s, x, y, size, color);
    }

    public static void drawCentered(GuiGraphicsExtractor g, String s, float centerX, float y, float size, int color) {
        draw(g, s, centerX - width(s, size) / 2f, y, size, color, false);
    }

    public static void drawRight(GuiGraphicsExtractor g, String s, float rightX, float y, float size, int color) {
        draw(g, s, rightX - width(s, size), y, size, color, false);
    }

    /** Breite in GUI-Pixeln. */
    public static float width(String s, float size) {
        if (s == null || s.isEmpty()) return 0f;
        if (pixelFont) return vanilla().width(s) * pixelScale(size);
        ensureLoaded();
        float units = 0f;
        for (int cp : codepoints(s)) units += advanceUnits(cp);
        return units * emScale1 * size;
    }

    /** Zeilenhöhe in GUI-Pixeln. */
    public static float height(float size) {
        if (pixelFont) return vanilla().lineHeight * pixelScale(size);
        ensureLoaded();
        return (ascent - descent + lineGap) * emScale1 * size;
    }

    // Eigene Atlanten für die Welt: werden nie wegen GUI-Skalierung geschlossen
    private static final Map<Integer, Atlas> WORLD_ATLASES = new HashMap<>();

    /** Fertig angeordneter Text in Atlas-Pixeln (Ursprung links oben, y nach unten). */
    public record Layout(GpuTextureView view, GpuSampler sampler, float[] quads,
                         float width, float height, float whiteU, float whiteV) {}

    /** Ordnet den Text für die Welt an. px = Schriftgröße in Atlas-Pixeln. */
    public static Layout layoutWorld(String s, int px) {
        ensureLoaded();
        Atlas atlas = WORLD_ATLASES.computeIfAbsent(px, Atlas::new);
        int[] cps = codepoints(s);

        for (int attempt = 0; attempt < 2; attempt++) {
            int gen = atlas.generation;
            for (int cp : cps) atlas.glyph(cp);
            if (atlas.generation == gen) break;
        }

        float[] quads = new float[cps.length * 8];
        int n = 0;
        float pen = 0f;
        for (int cp : cps) {
            Glyph gl = atlas.glyph(cp);
            if (gl.w() > 0) {
                float x0 = pen + gl.xoff();
                float y0 = atlas.ascentPx + gl.yoff();
                quads[n++] = x0;
                quads[n++] = y0;
                quads[n++] = x0 + gl.w();
                quads[n++] = y0 + gl.h();
                quads[n++] = gl.u0();
                quads[n++] = gl.v0();
                quads[n++] = gl.u1();
                quads[n++] = gl.v1();
            }
            pen += gl.advance();
        }
        float h = (ascent - descent + lineGap) * atlas.scale;
        float white = 0.5f / atlas.dim;   // Mitte des opaken Pixels oben links
        return new Layout(atlas.view, atlas.sampler, Arrays.copyOf(quads, n), pen, h, white, white);
    }

    public static void closeWorld() {
        for (Atlas a : WORLD_ATLASES.values()) a.close();
        WORLD_ATLASES.clear();
    }

    /** Kürzt den Text mit "…", bis er in maxWidth passt. */
    public static String ellipsize(String s, float size, float maxWidth) {
        if (width(s, size) <= maxWidth) return s;
        String dots = "...";
        int end = s.length();
        while (end > 0 && width(s.substring(0, end) + dots, size) > maxWidth) end--;
        return s.substring(0, end) + dots;
    }

    // ======================= Pixel-Font =======================

    private static Font vanilla() {
        return Minecraft.getInstance().font;
    }

    /** Faktor auf die Minecraft-Schrift, gerundet auf ganze Bildschirmpixel pro Schrift-Pixel. */
    private static float pixelScale(float size) {
        Window w = Minecraft.getInstance().getWindow();
        float unitPx = (float) (w.getHeight() * Ui.userScale / Ui.REFERENCE_HEIGHT);   // Bildschirmpixel pro Einheit
        float base = size / PIXEL_BASE_SIZE;
        if (unitPx <= 0f) return base;
        return Math.max(1, Math.round(base * unitPx)) / unitPx;
    }

    private static void drawPixel(GuiGraphicsExtractor g, String s, float x, float y, float size,
                                  Colors.TextColor color, boolean shadow) {
        Font font = vanilla();
        float k = pixelScale(size);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(k, k);
        try {
            int first = color.at(0f);
            if (first == color.at(0.5f) && first == color.at(1f)) {          // einfarbig: in einem Stück
                if (Colors.alpha(first) > 0) g.text(font, s, 0, 0, first, shadow);
                return;
            }
            float total = Math.max(1, font.width(s));
            int pen = 0;
            int i = 0;
            while (i < s.length()) {
                int cp = s.codePointAt(i);
                String ch = new String(Character.toChars(cp));
                int w = font.width(ch);
                int argb = color.at((pen + w / 2f) / total);
                if (Colors.alpha(argb) > 0) g.text(font, ch, pen, 0, argb, shadow);
                pen += w;
                i += Character.charCount(cp);
            }
        } finally {
            g.pose().popMatrix();
        }
    }

    // ======================= Laden =======================

    private static void ensureLoaded() {
        if (loaded) return;
        String path = "/assets/" + RenderAssets.NAMESPACE + "/font/inter.ttf";
        try (InputStream in = Text.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Schriftdatei nicht gefunden: " + path);
            byte[] bytes = in.readAllBytes();
            fontData = MemoryUtil.memAlloc(bytes.length);
            fontData.put(bytes).flip();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (!STBTruetype.stbtt_InitFont(FONT, fontData)) {
            throw new IllegalStateException("Schrift konnte nicht gelesen werden (statische .ttf verwenden)");
        }
        try (MemoryStack st = MemoryStack.stackPush()) {
            IntBuffer a = st.mallocInt(1), d = st.mallocInt(1), l = st.mallocInt(1);
            STBTruetype.stbtt_GetFontVMetrics(FONT, a, d, l);
            ascent = a.get(0);
            descent = d.get(0);
            lineGap = l.get(0);
        }
        emScale1 = STBTruetype.stbtt_ScaleForMappingEmToPixels(FONT, 1f);
        loaded = true;
    }

    private static int[] codepoints(String s) {
        // Steuerzeichen weglassen, unbekannte Zeichen durch '?' ersetzen
        return s.codePoints()
                .filter(cp -> cp >= 32)
                .map(cp -> STBTruetype.stbtt_FindGlyphIndex(FONT, cp) != 0 ? cp : '?')
                .toArray();
    }

    private static float advanceUnits(int cp) {
        Float a = ADVANCE_UNITS.get(cp);
        if (a == null) {
            try (MemoryStack st = MemoryStack.stackPush()) {
                IntBuffer adv = st.mallocInt(1), lsb = st.mallocInt(1);
                STBTruetype.stbtt_GetCodepointHMetrics(FONT, cp, adv, lsb);
                a = (float) adv.get(0);
            }
            ADVANCE_UNITS.put(cp, a);
        }
        return a;
    }

    // ======================= Zeichnen =======================

    private static void emit(GuiGraphicsExtractor g, String s, float x, float y, float size, Colors.TextColor color) {
        float gs = (float) Minecraft.getInstance().getWindow().getGuiScale();
        Matrix3x2f pose = g.pose();
        float scaleX = pose.m00(), scaleY = pose.m11();

        float exactPx = size * Math.abs(scaleY) * gs;
        if (exactPx < 3f) return;
        int px = nearestStep(exactPx);
        float r = exactPx / px;

        Atlas atlas = ATLASES.computeIfAbsent(px, Atlas::new);
        int[] cps = codepoints(s);

        for (int attempt = 0; attempt < 2; attempt++) {
            int gen = atlas.generation;
            for (int cp : cps) atlas.glyph(cp);
            if (atlas.generation == gen) break;
        }

        // Gesamtbreite in Bildschirmpixeln, damit jede Stelle eine Position 0..1 im Text bekommt
        float total = 0f;
        for (int cp : cps) total += atlas.glyph(cp).advance();
        total = Math.max(total * r, 1f);

        float originX = Math.round((scaleX * x + pose.m20()) * gs);
        float originY = Math.round((scaleY * y + pose.m21()) * gs);
        float baseline = originY + Math.round(atlas.ascentPx * r);

        float[] quads = new float[cps.length * 8];
        int[] colors = new int[cps.length * 2];
        int n = 0, c = 0;
        float pen = 0f;
        for (int cp : cps) {
            Glyph gl = atlas.glyph(cp);
            if (gl.w() > 0) {
                float off = Math.round((pen + gl.xoff()) * r);
                float qx0 = originX + off;
                float qy0 = baseline + Math.round(gl.yoff() * r);
                float qw = gl.w() * r;

                quads[n++] = qx0 / gs;
                quads[n++] = qy0 / gs;
                quads[n++] = (qx0 + qw) / gs;
                quads[n++] = (qy0 + gl.h() * r) / gs;
                quads[n++] = gl.u0();
                quads[n++] = gl.v0();
                quads[n++] = gl.u1();
                quads[n++] = gl.v1();

                // Farbe an der linken und rechten Kante des Buchstabens
                colors[c++] = color.at(clamp01(off / total));
                colors[c++] = color.at(clamp01((off + qw) / total));
            }
            pen += gl.advance();
        }
        if (n == 0) return;

        float lineHeightPx = (ascent - descent + lineGap) * atlas.scale * r;
        int bx = (int) Math.floor(originX / gs);
        int by = (int) Math.floor(originY / gs);
        int bw = (int) Math.ceil(pen * r / gs) + 2;
        int bh = (int) Math.ceil(lineHeightPx / gs) + 2;

        g.guiRenderState.addGuiElement(new TextRenderState(
                new Matrix3x2f(),
                TextureSetup.singleTexture(atlas.view, atlas.sampler),
                Arrays.copyOf(quads, n), Arrays.copyOf(colors, c), g.scissorStack.peek(),
                bx, by, bw, bh));
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : Math.min(v, 1f);
    }

    // ======================= Atlas =======================

    private record Glyph(int w, int h, int xoff, int yoff, float advance, float u0, float v0, float u1, float v1) {}

    private static final class Atlas {
        final int dim;
        final float scale;       // Einheiten -> Bildschirmpixel
        final int ascentPx;
        final GpuTexture texture;
        final GpuTextureView view;
        final GpuSampler sampler;
        final Map<Integer, Glyph> glyphs = new HashMap<>();
        int cx = 1, cy = 1, rowH = 0;
        int generation = 0;

        Atlas(int px) {
            this.dim = px <= 40 ? 512 : 1024;
            this.scale = emScale1 * px;
            this.ascentPx = Math.round(ascent * scale);

            var device = RenderSystem.getDevice();
            this.texture = device.createTexture("HermannMod Text " + px + "px",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                    GpuFormat.RGBA8_UNORM, dim, dim, 1, 1);
            this.view = device.createTextureView(texture);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            clearTexture();
        }

        void clearTexture() {
            ByteBuffer buf = MemoryUtil.memAlloc(dim * dim * 4);
            for (int i = 0; i < dim * dim; i++) {
                buf.put((byte) 255).put((byte) 255).put((byte) 255).put((byte) (i == 0 ? 255 : 0));
            }
            buf.flip();
            RenderSystem.getDevice().createCommandEncoder()
                    .writeToTexture(texture, buf, 0, 0, 0, 0, dim, dim);
            MemoryUtil.memFree(buf);
        }

        void reset() {
            glyphs.clear();
            cx = 1; cy = 1; rowH = 0;
            generation++;
            clearTexture();
        }

        Glyph glyph(int cp) {
            Glyph gl = glyphs.get(cp);
            if (gl == null) {
                gl = load(cp);
                glyphs.put(cp, gl);
            }
            return gl;
        }

        private Glyph load(int cp) {
            try (MemoryStack st = MemoryStack.stackPush()) {
                IntBuffer adv = st.mallocInt(1), lsb = st.mallocInt(1);
                STBTruetype.stbtt_GetCodepointHMetrics(FONT, cp, adv, lsb);
                float advance = adv.get(0) * scale;

                IntBuffer x0 = st.mallocInt(1), y0 = st.mallocInt(1), x1 = st.mallocInt(1), y1 = st.mallocInt(1);
                STBTruetype.stbtt_GetCodepointBitmapBox(FONT, cp, scale, scale, x0, y0, x1, y1);
                int w = x1.get(0) - x0.get(0), h = y1.get(0) - y0.get(0);
                if (w <= 0 || h <= 0) {
                    return new Glyph(0, 0, 0, 0, advance, 0, 0, 0, 0);   // z. B. Leerzeichen
                }

                // Platz im Atlas suchen (Zeile für Zeile, 1 px Abstand)
                if (cx + w + 1 > dim) { cx = 1; cy += rowH + 1; rowH = 0; }
                if (cy + h + 1 > dim) { reset(); }
                int gx = cx, gy = cy;
                cx += w + 1;
                rowH = Math.max(rowH, h);

                // Buchstaben rastern (8 Bit Deckkraft) und in weiß+Alpha umwandeln
                ByteBuffer coverage = MemoryUtil.memAlloc(w * h);
                STBTruetype.stbtt_MakeCodepointBitmap(FONT, coverage, w, h, w, scale, scale, cp);
                ByteBuffer rgba = MemoryUtil.memAlloc(w * h * 4);
                for (int i = 0; i < w * h; i++) {
                    rgba.put((byte) 255).put((byte) 255).put((byte) 255).put(coverage.get(i));
                }
                rgba.flip();
                RenderSystem.getDevice().createCommandEncoder()
                        .writeToTexture(texture, rgba, 0, 0, gx, gy, w, h);
                MemoryUtil.memFree(coverage);
                MemoryUtil.memFree(rgba);

                return new Glyph(w, h, x0.get(0), y0.get(0), advance,
                        gx / (float) dim, gy / (float) dim, (gx + w) / (float) dim, (gy + h) / (float) dim);
            }
        }

        void close() {
            view.close();
            texture.close();
        }
    }
}
