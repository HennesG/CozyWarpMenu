package me.hennesg.cozywarpmenu.render.text;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3x2fc;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;

/**
 * Ein Text als Reihe von Buchstaben-Rechtecken.
 * quads: pro Buchstabe 8 Zahlen (x0,y0,x1,y1,u0,v0,u1,v1).
 * colors: pro Buchstabe 2 Farben (linke Kante, rechte Kante).
 */
public record TextRenderState(
        Matrix3x2fc pose, TextureSetup textureSetup, float[] quads, int[] colors,
        ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

    public TextRenderState(Matrix3x2fc pose, TextureSetup textureSetup, float[] quads, int[] colors,
                           ScreenRectangle scissorArea, int bx, int by, int bw, int bh) {
        this(pose, textureSetup, quads, colors, scissorArea, computeBounds(pose, bx, by, bw, bh, scissorArea));
    }

    @Override public RenderPipeline pipeline() { return RenderPipelines.GUI_TEXTURED; }

    @Override
    public void buildVertices(VertexConsumer vc) {
        for (int glyph = 0; glyph * 8 + 7 < quads.length; glyph++) {
            int i = glyph * 8;
            float x0 = quads[i], y0 = quads[i + 1], x1 = quads[i + 2], y1 = quads[i + 3];
            float u0 = quads[i + 4], v0 = quads[i + 5], u1 = quads[i + 6], v1 = quads[i + 7];
            int left = colors[glyph * 2], right = colors[glyph * 2 + 1];

            // oben-links, unten-links, unten-rechts, oben-rechts
            vc.addVertexWith2DPose(pose, x0, y0).setUv(u0, v0).setColor(left);
            vc.addVertexWith2DPose(pose, x0, y1).setUv(u0, v1).setColor(left);
            vc.addVertexWith2DPose(pose, x1, y1).setUv(u1, v1).setColor(right);
            vc.addVertexWith2DPose(pose, x1, y0).setUv(u1, v0).setColor(right);
        }
    }

    private static ScreenRectangle computeBounds(Matrix3x2fc pose, int x, int y, int w, int h, ScreenRectangle scissor) {
        ScreenRectangle b = new ScreenRectangle(x, y, w, h).transformMaxBounds(pose);
        return scissor != null ? scissor.intersection(b) : b;
    }
}