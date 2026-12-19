package me.hennesg.cozywarpmenu.render.image;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;

public record ImageRenderState(
        Matrix3x2fc pose, TextureSetup textureSetup, float x, float y, float w, float h,
        int radiusHalf, int cropAxis, int cropFrac12, int color,
        ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

    public ImageRenderState(Matrix3x2fc pose, TextureSetup textureSetup, float x, float y, float w, float h,
                            int radiusHalf, int cropAxis, int cropFrac12, int color, ScreenRectangle scissorArea) {
        this(pose, textureSetup, x, y, w, h, radiusHalf, cropAxis, cropFrac12, color, scissorArea,
                computeBounds(pose, x, y, w, h, scissorArea));
    }

    @Override public RenderPipeline pipeline() { return Images.PIPELINE; }

    @Override
    public void buildVertices(VertexConsumer vc) {
        float x0 = x - 1, y0 = y - 1, x1 = x + w + 1, y1 = y + h + 1;   // 1 Einheit Rand fürs Anti-Aliasing
        float cx = x + w / 2f, cy = y + h / 2f;
        float bits = (cropAxis << 20) | (cropFrac12 << 8) | radiusHalf;

        corner(vc, x0, y0, cx, cy, bits);
        corner(vc, x0, y1, cx, cy, bits);
        corner(vc, x1, y1, cx, cy, bits);
        corner(vc, x1, y0, cx, cy, bits);
    }

    private void corner(VertexConsumer vc, float px, float py, float cx, float cy, float bits) {
        Vector2f s = pose.transformPosition(px, py, new Vector2f());
        vc.addVertex(s.x, s.y, bits).setUv(px - cx, py - cy).setColor(color);
    }

    private static ScreenRectangle computeBounds(Matrix3x2fc pose, float x, float y, float w, float h,
                                                 ScreenRectangle scissor) {
        ScreenRectangle b = new ScreenRectangle(
                (int) Math.floor(x) - 1, (int) Math.floor(y) - 1,
                (int) Math.ceil(w) + 3, (int) Math.ceil(h) + 3).transformMaxBounds(pose);
        return scissor != null ? scissor.intersection(b) : b;
    }
}