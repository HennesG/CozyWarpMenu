package me.hennesg.cozywarpmenu.render.image;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import me.hennesg.cozywarpmenu.render.RenderAssets;
import org.joml.Matrix3x2f;

import me.hennesg.cozywarpmenu.render.gui.Ui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class Images {

    private static final Identifier SHADER =
            Identifier.fromNamespaceAndPath(RenderAssets.NAMESPACE, "core/rounded_image");

    // Vanillas texturierte GUI-Pipeline mit vormultipliziertem Blending und unserem Shader
    static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(RenderAssets.NAMESPACE, "pipeline/gui_image"))
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
                    .build());

    private static final Map<String, Image> CACHE = new HashMap<>();
    private static final int MAX_BYTES = 16 * 1024 * 1024;
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private Images() {}

    /** Wird beim Start aufgerufen, damit die Pipeline rechtzeitig registriert ist. */
    public static void init() {}

    // ======================= Laden =======================
    // Alle Methoden geben sofort ein Image zurück. Es lädt im Hintergrund und erscheint, sobald es fertig ist.

    /** Aus den Mod-Ressourcen: resource("images/logo.png") -> assets/<mod-id>/images/logo.png */
    public static Image resource(String path) { return resource(path, FilterMode.LINEAR); }

    public static Image resource(String path, FilterMode filter) {
        String full = "/assets/" + RenderAssets.NAMESPACE + "/images/" + path;
        return CACHE.computeIfAbsent("res:" + filter + ":" + path, k -> new Image(() -> {
            try (InputStream in = Images.class.getResourceAsStream(full)) {
                if (in == null) throw new IOException("Nicht gefunden: " + full);
                return in.readAllBytes();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, filter));
    }

    /** Aus einer Datei auf der Festplatte. */
    /**
     * Through Minecraft's resource manager, so resource packs can replace it:
     * pack(Identifier.parse("cozywarpmenu:textures/island/hub.png"), FilterMode.NEAREST).
     * The cache keeps the first load; call {@link #closeAll()} after a resource reload.
     */
    public static Image pack(Identifier id, FilterMode filter) {
        return CACHE.computeIfAbsent("pack:" + filter + ":" + id, k -> new Image(() -> {
            var res = net.minecraft.client.Minecraft.getInstance().getResourceManager().getResource(id);
            if (res.isEmpty()) throw new UncheckedIOException(new IOException("Not found: " + id));
            try (InputStream in = res.get().open()) {
                return in.readAllBytes();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, filter));
    }

    public static Image file(Path path) { return file(path, FilterMode.LINEAR); }

    public static Image file(Path path, FilterMode filter) {
        return CACHE.computeIfAbsent("file:" + filter + ":" + path, k -> new Image(() -> {
            try {
                return Files.readAllBytes(path);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, filter));
    }

    /** Von einer URL (z. B. Avatare). Wird zwischengespeichert. */
    public static Image url(String url) { return url(url, FilterMode.LINEAR); }

    public static Image url(String url, FilterMode filter) {
        return CACHE.computeIfAbsent("url:" + filter + ":" + url, k -> new Image(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(15))
                        .header("User-Agent", "HermannMod")
                        .build();
                HttpResponse<byte[]> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
                if (resp.statusCode() / 100 != 2) throw new IOException("HTTP " + resp.statusCode());
                byte[] body = resp.body();
                if (body.length > MAX_BYTES) throw new IOException("Datei zu groß");
                return body;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            }
        }, filter));
    }

    /** Aus Bytes, die du schon hast. Nicht zwischengespeichert. */
    public static Image bytes(byte[] data) { return new Image(() -> data, FilterMode.LINEAR); }

    /** Gibt alle Texturen frei. Beim Beenden aufrufen. */
    public static void closeAll() {
        for (Image img : CACHE.values()) img.close();
        CACHE.clear();
    }

    // ======================= Zeichnen =======================

    public static void draw(GuiGraphicsExtractor g, Image img, float x, float y, float w, float h,
                            float radius, Fit fit, int tint) {
        draw(g, img, x, y, w, h, radius, fit, tint, true);
    }

    /**
     * @param snap round the rectangle to whole screen pixels (crisp edges). Pass false for pictures that move
     *             slowly: snapped, they jump from pixel to pixel instead of gliding.
     */
    public static void draw(GuiGraphicsExtractor g, Image img, float x, float y, float w, float h,
                            float radius, Fit fit, int tint, boolean snap) {
        if (w <= 0 || h <= 0 || !img.prepare()) return;

        float imgAspect = (float) img.width() / img.height();
        float boxAspect = w / h;
        float dx = x, dy = y, dw = w, dh = h;
        int axis = 0;
        float frac = 1f;

        switch (fit) {
            case CONTAIN -> {
                if (imgAspect > boxAspect) {
                    dh = w / imgAspect;
                    dy = y + (h - dh) / 2f;
                } else {
                    dw = h * imgAspect;
                    dx = x + (w - dw) / 2f;
                }
            }
            case COVER -> {
                if (imgAspect > boxAspect) {      // Bild ist breiter: links/rechts abschneiden
                    axis = 0;
                    frac = boxAspect / imgAspect;
                } else {                          // Bild ist höher: oben/unten abschneiden
                    axis = 1;
                    frac = imgAspect / boxAspect;
                }
            }
            case STRETCH -> { }
        }

        float[] r = snap ? Ui.snapRect(g, dx, dy, dw, dh) : new float[]{dx, dy, dw, dh};
        float rad = Math.max(0f, Math.min(radius, Math.min(r[2], r[3]) / 2f));

        g.guiRenderState.addGuiElement(new ImageRenderState(
                new Matrix3x2f(g.pose()),
                TextureSetup.singleTexture(img.currentView(), img.sampler()),
                r[0], r[1], r[2], r[3],
                Math.min(255, Math.round(rad * 2f)), axis, Math.round(frac * 4095f),
                tint, g.scissorStack.peek()));
    }
}
