package me.hennesg.cozywarpmenu.render.image;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.logging.LogUtils;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.w3c.dom.Node;

/** Ein Bild oder GIF. Wird im Hintergrund dekodiert und beim ersten Zeichnen hochgeladen. */
public final class Image implements AutoCloseable {
    private static final Logger LOGGER = LogUtils.getLogger();

    private record Decoded(int width, int height, List<byte[]> frames, int[] delaysMs) {}

    private final FilterMode filter;
    private CompletableFuture<Decoded> pending;
    private boolean failed;

    private int width, height;
    private GpuTexture[] textures;
    private GpuTextureView[] views;
    private int[] delaysMs;
    private int totalMs;
    private GpuSampler sampler;

    private double animMs;
    private long lastNanos;

    /** GIF anhalten. */
    public boolean paused;
    /** Abspielgeschwindigkeit des GIFs, 1 = normal. */
    public float speed = 1f;

    Image(Supplier<byte[]> source, FilterMode filter) {
        this.filter = filter;
        this.pending = CompletableFuture.supplyAsync(() -> {
            try {
                return decode(source.get());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    // ======================= Öffentlich =======================

    /** Originalbreite in Pixeln, 0 solange das Bild noch lädt. */
    public int width() { return width; }
    public int height() { return height; }
    public boolean isReady() { return views != null; }
    public boolean isFailed() { return failed; }
    public int frameCount() { return views == null ? 0 : views.length; }

    /** GIF von vorn starten. */
    public void restart() { animMs = 0; }

    @Override
    public void close() {
        if (views != null) {
            for (GpuTextureView v : views) v.close();
            for (GpuTexture t : textures) t.close();
        }
        views = null;
        textures = null;
        pending = null;
        failed = true;
    }

    // ======================= Intern (Render-Thread) =======================

    boolean prepare() {
        if (views != null) return true;
        if (failed || pending == null || !pending.isDone()) return false;
        try {
            upload(pending.join());
        } catch (Exception e) {
            failed = true;
            LOGGER.error("Bild konnte nicht geladen werden", e);
        }
        pending = null;
        return views != null;
    }

    GpuSampler sampler() { return sampler; }

    GpuTextureView currentView() {
        int n = views.length;
        if (n == 1) return views[0];

        long now = System.nanoTime();
        if (lastNanos != 0 && !paused) animMs += (now - lastNanos) / 1_000_000.0 * speed;
        lastNanos = now;

        double t = animMs % totalMs;
        if (t < 0) t += totalMs;
        int acc = 0;
        for (int i = 0; i < n; i++) {
            acc += delaysMs[i];
            if (t < acc) return views[i];
        }
        return views[n - 1];
    }

    private void upload(Decoded d) {
        var device = RenderSystem.getDevice();
        var encoder = device.createCommandEncoder();
        int n = d.frames().size();

        width = d.width();
        height = d.height();
        delaysMs = d.delaysMs();
        totalMs = 0;
        for (int ms : delaysMs) totalMs += ms;
        totalMs = Math.max(totalMs, 1);

        textures = new GpuTexture[n];
        views = new GpuTextureView[n];
        for (int i = 0; i < n; i++) {
            GpuTexture tex = device.createTexture("HermannMod Image",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                    GpuFormat.RGBA8_UNORM, width, height, 1, 1);
            ByteBuffer buf = MemoryUtil.memAlloc(width * height * 4);
            buf.put(d.frames().get(i)).flip();
            encoder.writeToTexture(tex, buf, 0, 0, 0, 0, width, height);
            MemoryUtil.memFree(buf);
            textures[i] = tex;
            views[i] = device.createTextureView(tex);
        }
        sampler = RenderSystem.getSamplerCache().getClampToEdge(filter);
    }

    // ======================= Dekodieren (Hintergrund-Thread) =======================

    private static Decoded decode(byte[] data) throws IOException {
        try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw new IOException("Unbekanntes Bildformat");
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, false, false);
                if (reader.getFormatName().equalsIgnoreCase("gif")) {
                    return decodeGif(reader);
                }
                BufferedImage img = reader.read(0);
                checkSize(img.getWidth(), img.getHeight());
                return new Decoded(img.getWidth(), img.getHeight(), List.of(premultiply(img)), new int[]{1000});
            } finally {
                reader.dispose();
            }
        }
    }

    private static Decoded decodeGif(ImageReader reader) throws IOException {
        int count = reader.getNumImages(true);

        // Größe der gesamten GIF-Leinwand
        int cw = 0, ch = 0;
        IIOMetadata streamMeta = reader.getStreamMetadata();
        if (streamMeta != null) {
            Node root = streamMeta.getAsTree("javax_imageio_gif_stream_1.0");
            for (Node n = root.getFirstChild(); n != null; n = n.getNextSibling()) {
                if (n.getNodeName().equals("LogicalScreenDescriptor")) {
                    cw = intAttr(n, "logicalScreenWidth", 0);
                    ch = intAttr(n, "logicalScreenHeight", 0);
                }
            }
        }
        if (cw <= 0 || ch <= 0) {
            BufferedImage first = reader.read(0);
            cw = first.getWidth();
            ch = first.getHeight();
        }
        checkSize(cw, ch);

        BufferedImage canvas = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        List<byte[]> frames = new ArrayList<>(count);
        int[] delays = new int[count];

        for (int i = 0; i < count; i++) {
            BufferedImage frame = reader.read(i);
            Node root = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");

            int left = 0, top = 0, delay = 10;
            String disposal = "none";
            for (Node n = root.getFirstChild(); n != null; n = n.getNextSibling()) {
                switch (n.getNodeName()) {
                    case "ImageDescriptor" -> {
                        left = intAttr(n, "imageLeftPosition", 0);
                        top = intAttr(n, "imageTopPosition", 0);
                    }
                    case "GraphicControlExtension" -> {
                        delay = intAttr(n, "delayTime", 10);
                        Node d = n.getAttributes().getNamedItem("disposalMethod");
                        if (d != null) disposal = d.getNodeValue();
                    }
                    default -> { }
                }
            }

            BufferedImage snapshot = null;
            if (disposal.equals("restoreToPrevious")) {
                snapshot = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_ARGB);
                Graphics2D sg = snapshot.createGraphics();
                sg.drawImage(canvas, 0, 0, null);
                sg.dispose();
            }

            g.drawImage(frame, left, top, null);
            frames.add(premultiply(canvas));
            delays[i] = delay <= 1 ? 100 : delay * 10;   // wie Browser: 0/1 -> 100 ms

            // Aufräumen für den nächsten Frame
            if (disposal.equals("restoreToBackgroundColor")) {
                g.setComposite(AlphaComposite.Clear);
                g.fillRect(left, top, frame.getWidth(), frame.getHeight());
                g.setComposite(AlphaComposite.SrcOver);
            } else if (snapshot != null) {
                g.setComposite(AlphaComposite.Src);
                g.drawImage(snapshot, 0, 0, null);
                g.setComposite(AlphaComposite.SrcOver);
            }
        }
        g.dispose();
        return new Decoded(cw, ch, frames, delays);
    }

    private static int intAttr(Node n, String name, int fallback) {
        Node a = n.getAttributes().getNamedItem(name);
        if (a == null) return fallback;
        try {
            return Integer.parseInt(a.getNodeValue());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static void checkSize(int w, int h) throws IOException {
        if (w <= 0 || h <= 0 || w > 8192 || h > 8192) {
            throw new IOException("Bildgröße nicht unterstützt: " + w + "x" + h);
        }
    }

    /** ARGB (nicht vormultipliziert) -> RGBA-Bytes, vormultipliziert. */
    private static byte[] premultiply(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        int[] px = img.getRGB(0, 0, w, h, null, 0, w);
        byte[] out = new byte[w * h * 4];
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            int a = p >>> 24;
            int r = (((p >> 16) & 255) * a + 127) / 255;
            int g = (((p >> 8) & 255) * a + 127) / 255;
            int b = ((p & 255) * a + 127) / 255;
            out[i * 4] = (byte) r;
            out[i * 4 + 1] = (byte) g;
            out[i * 4 + 2] = (byte) b;
            out[i * 4 + 3] = (byte) a;
        }
        return out;
    }
}
