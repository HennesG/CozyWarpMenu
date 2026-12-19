package me.hennesg.cozywarpmenu.render.gui;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;

public record RoundedRectRenderState(
        Matrix3x2fc pose, float x, float y, float w, float h,
        int mode, float radius, int expand, float thick,
        int cTL, int cTR, int cBR, int cBL,
        ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

    public RoundedRectRenderState(Matrix3x2fc pose, float x, float y, float w, float h,
                                  int mode, float radius, int expand, float thick,
                                  int cTL, int cTR, int cBR, int cBL, ScreenRectangle scissorArea) {
        this(pose, x, y, w, h, mode, radius, expand, thick, cTL, cTR, cBR, cBL, scissorArea,
                computeBounds(pose, x, y, w, h, expand, scissorArea));
    }

    @Override public RenderPipeline pipeline() { return Ui.ROUNDED_RECT; }
    @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }

    @Override
    public void buildVertices(VertexConsumer vc) {
        float x0 = x - expand, y0 = y - expand, x1 = x + w + expand, y1 = y + h + expand;
        float cx = x + w / 2f, cy = y + h / 2f;

        // [mode:3][expand:7][thickness:6 (Viertel-Einheiten)][radius:8 (halbe Einheiten)]
        int rad = Math.min(255, Math.round(radius * 2f));
        int th = Math.min(63, Math.round(thick * 4f));
        float bits = (mode << 21) | (expand << 14) | (th << 8) | rad;

        corner(vc, x0, y0, cx, cy, bits, cTL);
        corner(vc, x0, y1, cx, cy, bits, cBL);
        corner(vc, x1, y1, cx, cy, bits, cBR);
        corner(vc, x1, y0, cx, cy, bits, cTR);
    }

    private void corner(VertexConsumer vc, float px, float py, float cx, float cy, float bits, int color) {
        Vector2f s = pose.transformPosition(px, py, new Vector2f());
        vc.addVertex(s.x, s.y, bits).setUv(px - cx, py - cy).setColor(color);
    }

    private static ScreenRectangle computeBounds(Matrix3x2fc pose, float x, float y, float w, float h,
                                                 int expand, ScreenRectangle scissor) {
        ScreenRectangle b = new ScreenRectangle(
                (int) Math.floor(x) - expand, (int) Math.floor(y) - expand,
                (int) Math.ceil(w) + 2 * expand + 1, (int) Math.ceil(h) + 2 * expand + 1)
                .transformMaxBounds(pose);
        return scissor != null ? scissor.intersection(b) : b;
    }
}