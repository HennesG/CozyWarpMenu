package me.hennesg.cozywarpmenu.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.renderpearl.api.textures.FilterMode;
import me.hennesg.cozywarpmenu.config.CozyConfig;
import me.hennesg.cozywarpmenu.layout.Layouts;
import me.hennesg.cozywarpmenu.layout.WarpLayout;
import me.hennesg.cozywarpmenu.layout.WarpLayout.Island;
import me.hennesg.cozywarpmenu.layout.WarpLayout.Warp;
import me.hennesg.cozywarpmenu.render.Anim;
import me.hennesg.cozywarpmenu.render.color.Colors;
import me.hennesg.cozywarpmenu.render.gui.Pixel;
import me.hennesg.cozywarpmenu.render.gui.Ui;
import me.hennesg.cozywarpmenu.render.image.Fit;
import me.hennesg.cozywarpmenu.render.image.Image;
import me.hennesg.cozywarpmenu.render.image.Images;
import me.hennesg.cozywarpmenu.render.text.Text;
import me.hennesg.cozywarpmenu.ui.base.CozyScreen;
import me.hennesg.cozywarpmenu.ui.sound.UiSounds;
import me.hennesg.cozywarpmenu.ui.theme.Theme;
import me.hennesg.cozywarpmenu.ui.theme.ThemeManager;
import me.hennesg.cozywarpmenu.warp.MenuReplacer;
import me.hennesg.cozywarpmenu.warp.Warps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * The warp map. A click on an island warps to its first warp. Islands with more warps open a list of all of
 * them, but only once the cursor slows down on the island ({@link #updateIntent}), so passing over an island
 * on the way to another one opens nothing. Typing anywhere searches; arrow keys and Enter pick a result.
 * Right-click pins a warp to the quick bar.
 * Opened in place of Hypixel's Fast Travel / Porhtal menu ({@code menu} is then that menu), or without a menu
 * in debug mode.
 */
public class WarpMenuScreen extends CozyScreen {

    private static final int MAX_QUERY = 24;
    private static final String[] GEAR = {
            "..#.#..", ".#####.", "##...##", ".#...#.", "##...##", ".#####.", "..#.#.."};
    private static final int LOCK_GREY = 0xFF6B6B78;
    private static final int MAX_RESULTS = 7;
    private static final int MAX_RECENT = 3;

    // hover intent, tuned in the design prototype (0.3 px/ms on a 1344 px wide map)
    private static final float INTENT_SPEED_PER_MAP_WIDTH = 0.3f * 1000f / 1344f;
    private static final long INTENT_DWELL_NS = 70_000_000L;
    private static final long INTENT_MAX_WAIT_NS = 500_000_000L;
    private static final long GRACE_NS = 450_000_000L;
    private static final long STILL_NS = 90_000_000L;

    /** Hypixel's colour for Rift Time. */
    private static final int RIFT_TIME = 0xFF55FF55;
    private static final long LIST_OPEN_NS = 220_000_000L, LIST_CLOSE_NS = 120_000_000L;
    private static final float ROW_H = 10, POP_PAD = 3, POP_HEAD = 11, BAR_H = 11;

    private final String layoutId;
    private final AbstractContainerMenu menu;
    /** Hypixel's own screen, shown again by the "Hypixel menu" button. */
    private final Screen original;
    private String query = "";
    private int selected;
    private boolean warped;
    private long warpedNs;
    /** Porhtal eyes of this frame by island id (Rift menu only). */
    private final java.util.Map<String, Warps.RiftEye> eyes = new java.util.HashMap<>();
    private boolean rightClick;
    private boolean enterPressed;
    private boolean typing;

    // layout, recomputed every frame
    private float panelX, panelY, panelW, panelH;
    private float mapX, mapY, mapW, mapH, cell;

    // hover intent
    private long lastFrameNs, lastMoveNs, hoverSinceNs, graceUntilNs, openedNs;
    private float lastMx = Float.NaN, lastMy, speed;
    private String hoverId, openId;
    private boolean grace;
    private float exitX, exitY;
    /** Rectangle of the open list this frame: x, y, w, h; and whether it opens to the right of its island. */
    private float[] pop;
    private boolean popRight;
    /** The list shown last frame, and the one that is folding away after the cursor left it. */
    private Placed shownPl, closingPl;
    private float[] closingPop;
    private boolean closingRight;
    private long closingNs;

    public WarpMenuScreen(String layoutId, AbstractContainerMenu menu) {
        this(layoutId, menu, null);
    }

    public WarpMenuScreen(String layoutId, AbstractContainerMenu menu, Screen original) {
        super(Component.translatable("cozywarpmenu.screen.title"));
        this.layoutId = layoutId;
        this.menu = menu;
        this.original = original;
    }

    private void layout(WarpLayout layout) {
        panelH = Math.round(vh * 0.9f);
        panelW = Math.round(Math.min(vw * 0.94f, panelH * 1.8f));
        panelX = Math.round((vw - panelW) / 2f);
        panelY = Math.round((vh - panelH) / 2f);

        float headerH = 34, footerH = BAR_H + 8, pad = 10;
        float areaX = panelX + pad, areaY = panelY + headerH, areaW = panelW - pad * 2, areaH = panelH - headerH - footerH - 4;
        cell = (float) Math.floor(Math.min(areaW / layout.columns(), areaH / layout.rows()) * 3f) / 3f;
        mapW = cell * layout.columns();
        mapH = cell * layout.rows();
        mapX = Math.round((areaX + (areaW - mapW) / 2f) * 3f) / 3f;
        mapY = Math.round((areaY + (areaH - mapH) / 2f) * 3f) / 3f;
    }

    @Override
    protected void drawUi(GuiGraphicsExtractor g, float partialTick) {
        WarpLayout layout = Layouts.get(layoutId);
        backdrop(g);
        layout(layout);
        popIn(g, panelX, panelY, panelW, panelH, () -> drawPanel(g, layout));
        rightClick = false;
    }

    // ======================= panel =======================

    private void drawPanel(GuiGraphicsExtractor g, WarpLayout layout) {
        Theme th = ThemeManager.current();
        style().panel(g, panelX, panelY, panelW, panelH);

        // ---- header: brand, (Hypixel menu), settings gear ----
        float hy = panelY + 9;
        drawBrand(g, panelX + 11, hy, 120, null);

        float gs = 15, x = panelX + panelW - 11 - gs;
        if (gearButton(g, x, hy + 1.5f, gs)) {
            Minecraft.getInstance().setScreenAndShow(new SettingsScreen(this));
            return;
        }

        if (original != null) {
            String hypixel = tr("cozywarpmenu.screen.hypixel");
            float hw = Text.width(hypixel, 5f) + 12;
            x -= hw + 4;
            if (chipButton(g, "hypixel", hypixel, x, hy + 3.5f, hw, 11)) {
                MenuReplacer.allowOnce(original);
                Minecraft.getInstance().setScreenAndShow(original);
                return;
            }
        }

        style().headerDivider(g, panelX + 10, panelY + 30, panelW - 20);

        // ---- search results ----
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<Hit> hits = q.isEmpty() ? List.of() : search(layout, q);
        if (selected >= hits.size()) selected = Math.max(0, hits.size() - 1);
        Hit sel = hits.isEmpty() ? null : hits.get(selected);

        // ---- map ----
        Pixel.box(g, mapX - 2, mapY - 2, mapW + 4, mapH + 4, P, 1, th.backgroundDeep());
        Image background = mapPicture(layout);
        if (background != null) {
            Images.draw(g, background, mapX, mapY, mapW, mapH, 0f, Fit.STRETCH, 0xFFFFFFFF, false);
        }
        if (background == null || !background.isReady()) drawGridDots(g, layout, th);

        eyes.clear();
        if (Layouts.RIFT.equals(layoutId) && menu != null) {
            for (Island island : layout.islands()) {
                Warp first = island.warps().isEmpty() ? null : island.warps().getFirst();
                Warps.RiftEye eye = first == null ? null : Warps.riftEye(menu, first.slot());
                if (eye != null) eyes.put(island.id(), eye);
            }
        }

        List<Placed> placed = new ArrayList<>();
        for (Island island : layout.islands()) {
            List<Warp> warps = island.warps().stream().filter(Warps::visible).toList();
            if (warps.isEmpty()) continue;
            Warps.RiftEye eye = eyes.get(island.id());
            boolean dimmed = (!q.isEmpty() && hits.stream().noneMatch(h -> h.island() == island))
                    || (eye != null && eye.rogue());
            placed.add(place(island, warps, dimmed));
        }

        Placed openPl = updateIntent(placed, q.isEmpty() ? null : (sel == null ? "" : sel.island().id()));
        Warp[] hovered = {null};

        // the open list is on top of everything: islands below it ignore the mouse
        boolean inPop = pop != null && hovered(pop[0], pop[1], pop[2], pop[3]);

        for (Placed pl : placed) {
            if (marker(layout, pl.island())) drawMarker(g, pl, th);
            else drawPicture(g, pl, th, layout.smooth());
        }
        for (Placed pl : placed) if (!marker(layout, pl.island())) drawName(g, pl, th);
        for (Placed pl : placed) {
            if (inPop) continue;
            if (pl.over()) {
                Warp first = pl.warps().getFirst();
                hovered[0] = first;
                if (rightClick) toggleFavorite(first);
            }
            if (clicked(pl.x(), pl.y(), pl.w(), pl.h())) doWarp(pl.warps().getFirst());
        }
        if (closingPl != null) {
            float t = (System.nanoTime() - closingNs) / (float) LIST_CLOSE_NS;
            if (t >= 1f || find(placed, closingPl.island().id()) == null) closingPl = null;
            else drawList(g, closingPl, th, null, hovered, closingPop, closingRight, 1f - Anim.easeInQuad(Anim.clamp01(t)), false);
        }
        shownPl = openPl;
        if (openPl != null) {
            float t = Anim.clamp01((System.nanoTime() - openedNs) / (float) LIST_OPEN_NS);
            drawList(g, openPl, th, sel, hovered, pop, popRight, Anim.easeOutBack(t), true);
        }

        drawQuickBar(g, layout, th, hovered);
        if (!q.isEmpty()) {
            float rw = 190, rx = x - 6 - rw, ry = hy + 1;
            drawSearchPill(g, th, rx, ry, rw, 16);
            drawResults(g, hits, th, rx, ry + 18, rw, hovered);
        }

        // Enter warps to the selected hit
        if (enterPressed && sel != null) doWarp(sel.warp());
        enterPressed = false;

    }

    // ======================= hover intent =======================

    /**
     * Decides which island's list is open. Without a search: the list opens once the cursor rests or slows down
     * on an island; it stays open while the cursor heads for it (a corridor from where it left the island to
     * the list) and closes at once when the cursor goes anywhere else. With a search: the selected hit's island.
     *
     * @param searchIsland null without a search, else the island of the selected hit ("" for none)
     * @return the island whose list is open this frame, or null
     */
    private Placed updateIntent(List<Placed> placed, String searchIsland) {
        long now = System.nanoTime();
        // cursor speed in map units per second, smoothed
        if (!Float.isNaN(lastMx) && (mx != lastMx || my != lastMy)) {
            float dt = Math.max(1e-3f, (now - lastFrameNs) / 1e9f);
            float inst = (float) Math.hypot(mx - lastMx, my - lastMy) / dt;
            speed = speed * 0.55f + inst * 0.45f;
            lastMoveNs = now;
        } else if (now - lastMoveNs > STILL_NS) {
            speed *= 0.4f;
        }
        lastMx = mx;
        lastMy = my;
        lastFrameNs = now;

        if (searchIsland != null) {
            grace = false;
            hoverId = null;
            setOpen(searchIsland.isEmpty() ? null : searchIsland, now);
            return layoutPop(placed);
        }

        boolean inPop = pop != null && hovered(pop[0], pop[1], pop[2], pop[3]);
        String over = null;
        if (!inPop) {
            for (int i = placed.size() - 1; i >= 0; i--) {         // drawn last = on top
                if (placed.get(i).over()) {
                    over = placed.get(i).island().id();
                    break;
                }
            }
        }

        if (!Objects.equals(over, hoverId)) {
            String left = hoverId;
            hoverId = over;
            hoverSinceNs = now;
            if (left != null && left.equals(openId) && over == null && !inPop) {
                grace = true;                                       // maybe on the way to the list
                graceUntilNs = now + GRACE_NS;
                exitX = mx;
                exitY = my;
            }
            if (over != null && !over.equals(openId)) grace = false;
        }

        if (openId != null) {
            if (inPop || openId.equals(hoverId)) {
                grace = false;
            } else if (!grace || now > graceUntilNs || !inCorridor()) {
                grace = false;
                setOpen(null, now);
            }
        }

        if (hoverId != null && !hoverId.equals(openId) && !grace) {
            Placed p = find(placed, hoverId);
            long dwell = now - hoverSinceNs;
            float threshold = INTENT_SPEED_PER_MAP_WIDTH * mapW;
            if (p != null && p.warps().size() > 1
                    && ((dwell > INTENT_DWELL_NS && speed < threshold) || dwell > INTENT_MAX_WAIT_NS)) {
                setOpen(hoverId, now);
            }
        }
        return layoutPop(placed);
    }

    private void setOpen(String id, long now) {
        if (Objects.equals(id, openId)) return;
        if (openId != null && pop != null && shownPl != null) {       // let the old list fold away
            closingPl = shownPl;
            closingPop = pop.clone();
            closingRight = popRight;
            closingNs = now;
        }
        openId = id;
        openedNs = now;
        if (id != null) UiSounds.hover();
    }

    /** Is the cursor between the point where it left the island and the open list? */
    private boolean inCorridor() {
        if (pop == null) return false;
        float top = pop[1] - 6, bottom = pop[1] + pop[3] + 6;
        float edge = popRight ? pop[0] : pop[0] + pop[2];
        if (popRight ? mx >= edge : mx <= edge) return my >= top && my <= bottom;
        float ax = popRight ? exitX - 3 : exitX + 3;
        float d1 = cross(mx, my, ax, exitY, edge, top);
        float d2 = cross(mx, my, edge, top, edge, bottom);
        float d3 = cross(mx, my, edge, bottom, ax, exitY);
        boolean neg = d1 < 0 || d2 < 0 || d3 < 0, pos = d1 > 0 || d2 > 0 || d3 > 0;
        return !(neg && pos);
    }

    private static float cross(float px, float py, float qx, float qy, float rx, float ry) {
        return (px - rx) * (qy - ry) - (qx - rx) * (py - ry);
    }

    /** Computes {@link #pop} for the open island, or clears it. */
    private Placed layoutPop(List<Placed> placed) {
        Placed p = openId == null ? null : find(placed, openId);
        if (p == null || p.warps().size() < 2) {
            pop = null;
            return null;
        }
        float w = Text.width(p.island().displayName(), 5f) + POP_PAD * 2 + 4;
        for (Warp warp : p.warps()) w = Math.max(w, rowWidth(warp));
        float h = POP_PAD * 2 + POP_HEAD + p.warps().size() * ROW_H;
        popRight = p.x() + p.w() / 2f < mapX + mapW / 2f;
        float x = popRight ? p.x() + p.w() - 2 : p.x() - w + 2;
        x = Math.max(panelX + 6, Math.min(x, panelX + panelW - 6 - w));
        // anchored to the island's resting position: the list must not bob along with the picture
        float y = Math.max(panelY + 34, Math.min(p.y() - 5, panelY + panelH - 12 - BAR_H - h));
        pop = new float[]{Math.round(x * 3f) / 3f, Math.round(y * 3f) / 3f, w, h};
        return p;
    }

    private static float rowWidth(Warp w) {
        float tw = Text.width(w.displayName(), 5f) + 10;
        if (w.command() != null) tw += Text.width("/warp " + w.command(), 4f) + 8;
        String tag = tagLabel(w);
        if (tag != null) tw += Text.width(tag, 4f) + 8;
        return tw + POP_PAD * 2 + 6;
    }

    // ======================= drawing =======================

    /** Faint dots on the grid so the map does not look empty. */
    private void drawGridDots(GuiGraphicsExtractor g, WarpLayout layout, Theme th) {
        int dot = Colors.withAlpha(th.line(), 0.35f);
        for (int gx = 1; gx < layout.columns(); gx += 2) {
            for (int gy = 1; gy < layout.rows(); gy += 2) {
                Pixel.rect(g, mapX + gx * cell, mapY + gy * cell, P, P, dot);
            }
        }
    }

    /** An island with its animated position for this frame. */
    private record Placed(Island island, List<Warp> warps, float x, float y, float w, float h, float dy,
                          float lift, float dim, boolean over) {}

    private Placed place(Island island, List<Warp> warps, boolean dimmed) {
        float ix = mapX + island.x() * cell, iy = mapY + island.y() * cell;
        float iw = island.w() * cell, ih = island.h() * cell;
        String id = "island#" + island.id();
        boolean over = hovered(ix, iy, iw, ih);
        hoverSound(id, over);
        boolean raised = over || island.id().equals(openId);
        float lift = spring(id + "#lift", raised ? 1f : 0f, 280f, 20f);
        float dim = anim(id + "#dim", dimmed ? 1f : 0f, 12f);
        // gentle idle bob, each island in its own phase; not snapped to pixels, so it moves smoothly
        // framed screenshots stay put: their pixel frame could not glide along with the picture
        float bob = island.frame() ? 0f : (float) Math.sin(time() * 1.4f + (island.id().hashCode() & 255) * 0.07f) * 1.2f;
        float dy = bob - lift * 3f;
        return new Placed(island, warps, ix, iy, iw, ih, dy, lift, dim, over);
    }

    /** On a map with a background picture, islands without their own picture are labels on that picture. */
    private static boolean marker(WarpLayout layout, Island island) {
        return layout.background() != null && island.texture() == null;
    }

    /**
     * A place on the background picture: a label with the name and, in the Rift, the Rift Time the warp costs,
     * centred on the spot it leads to.
     */
    private void drawMarker(GuiGraphicsExtractor g, Placed p, Theme th) {
        Warps.RiftEye eye = eyes.get(p.island().id());
        String name = p.island().displayName();
        String cost = eye == null ? null : eye.rogue() ? tr("cozywarpmenu.screen.rogue")
                : eye.cost() == null ? null : tr("cozywarpmenu.screen.cost", eye.cost());
        float nameW = Text.width(name, 6f), costW = cost == null ? 0 : Text.width(cost, 4f);
        float w = Math.max(nameW, costW) + 10, h = cost == null ? 12 : 18;
        // labels stay put: text cannot glide, so any movement would look jerky.
        // Hover shows through colour and frame only.
        float x = p.x() + (p.w() - w) / 2f, y = p.y() + (p.h() - h) / 2f;

        // the spot itself, under the label
        float cx = p.x() + p.w() / 2f;
        Pixel.rect(g, cx - P, y + h, P * 2, 3, Colors.lerp(th.line(), th.accent(), p.lift()));

        int fill = Colors.withAlpha(th.backgroundDeep(), Anim.lerp(0.78f, 0.92f, p.lift()));
        Pixel.framedBox(g, x, y, w, h, P, 2, fill, Colors.lerp(th.line(), th.accent(), p.lift()));
        int fg = Colors.lerp(Colors.lerp(th.text(), th.accentLight(), p.lift()), th.textMuted(), p.dim());
        Ui.text(g, name, x + (w - nameW) / 2f, y + 3, fg, 6f, true);
        if (cost != null) {
            int cc = eye.rogue() ? 0xFFE06C6C : Colors.lerp(RIFT_TIME, th.textMuted(), p.dim() * 0.5f);
            Ui.text(g, cost, x + (w - costW) / 2f, y + 11.5f, cc, 4f, false);
        }
    }

    private Image mapPicture(WarpLayout layout) {
        if (layout.background() == null) return null;
        Identifier id = Identifier.tryParse(layout.background());
        if (id == null) return null;
        Image img = Images.pack(id, FilterMode.LINEAR);
        return img.isFailed() ? null : img;
    }

    private void drawPicture(GuiGraphicsExtractor g, Placed p, Theme th, boolean smooth) {
        Image picture = picture(p.island(), smooth);
        float px = p.x(), py = p.y() + p.dy() - 6, pw = p.w(), ph = p.h() - 6;
        int tint = Colors.lerp(0xFFFFFFFF, 0x55FFFFFF, p.dim());
        if (picture != null && p.island().frame()) {
            // a screenshot: a 16:9 card with a frame that lights up on hover
            float fh = Math.min(ph, pw * 9f / 16f + 4), fy = py + ph - fh;
            Pixel.framedBox(g, px, fy, pw, fh, P, 2, th.backgroundDeep(), Colors.lerp(th.line(), th.accent(), p.lift()));
            Images.draw(g, picture, px + 2, fy + 2, pw - 4, fh - 4, 0f, Fit.COVER, tint, !smooth);
        } else if (picture != null) {
            // draw() uploads the picture on first use; until then (or if it failed) show the icon box
            Images.draw(g, picture, px, py, pw, ph, 0f, Fit.CONTAIN, tint, !smooth);
        }
        if (picture == null || !picture.isReady()) {
            Pixel.framedBox(g, px + 2, py + 2, pw - 4, ph - 4, P, 2, th.card(), th.line());
            ItemStack icon = icon(p.island());
            if (!icon.isEmpty()) Ui.item(g, icon, px + pw / 2f - 8, py + ph / 2f - 8, 16);
        }
    }

    private void drawName(GuiGraphicsExtractor g, Placed p, Theme th) {
        float size = 6f;
        String name = p.island().displayName();
        int color = Colors.lerp(Colors.lerp(th.text(), th.accentLight(), p.lift()), th.textMuted(), p.dim());
        String more = p.warps().size() > 1 ? "+" + (p.warps().size() - 1) : null;
        float moreW = more == null ? 0 : Text.width(more, 4f) + 6;
        float nw = Text.width(name, size) + (more == null ? 0 : moreW + 3);
        float nx = p.x() + (p.w() - nw) / 2f, ny = p.y() + p.h() - 6 - Math.round(p.lift() * 1.5f * 3f) / 3f;
        Ui.text(g, name, nx, ny, color, size, true);
        Warps.RiftEye eye = eyes.get(p.island().id());
        if (eye != null) drawEyeCost(g, p, th, eye, ny + 8);
        if (more != null) {
            float bx = nx + Text.width(name, size) + 3;
            Pixel.box(g, bx, ny - 0.5f, moreW, 7, P, 1, Colors.lerp(th.chip(), th.backgroundDeep(), p.dim() * 0.6f));
            Ui.text(g, more, bx + 3, ny + 1, Colors.lerp(th.accentLight(), th.textMuted(), p.dim()), 4f, false);
        }
    }

    /** Rift: the time a warp costs, read from the Porhtal; a rogue eye says so instead. */
    private void drawEyeCost(GuiGraphicsExtractor g, Placed p, Theme th, Warps.RiftEye eye, float y) {
        String label = eye.rogue() ? tr("cozywarpmenu.screen.rogue")
                : eye.cost() == null ? null : tr("cozywarpmenu.screen.cost", eye.cost());
        if (label == null) return;
        float w = Text.width(label, 4f) + 6, x = p.x() + (p.w() - w) / 2f;
        int fg = eye.rogue() ? 0xFFE06C6C : RIFT_TIME;
        Pixel.box(g, x, y, w, 7, P, 1, Colors.lerp(th.backgroundDeep(), th.chip(), 0.5f + p.lift() * 0.5f));
        Ui.text(g, label, x + 3, y + 1.5f, fg, 4f, false);
    }

    /**
     * The list of all warps of an island. It grows out of the island's side ({@code open} 0..1, may overshoot)
     * and shrinks back into it when closing; only a fully drawn, open list takes clicks.
     */
    private void drawList(GuiGraphicsExtractor g, Placed p, Theme th, Hit sel, Warp[] hoveredOut,
                          float[] rect, boolean right, float open, boolean interactive) {
        float x = rect[0], y = rect[1], w = rect[2], h = rect[3];
        float scale = Anim.lerp(0.55f, 1f, open);
        float ox = right ? x : x + w, oy = Math.min(y + h, Math.max(y, p.y() + p.h() * 0.4f));
        g.pose().pushMatrix();
        try {
            g.pose().translate(ox, oy);
            g.pose().scale(scale, scale);
            g.pose().translate(-ox, -oy);
            drawListBody(g, p, th, sel, hoveredOut, x, y, w, h, interactive && open > 0.9f);
        } finally {
            g.pose().popMatrix();
        }
    }

    private void drawListBody(GuiGraphicsExtractor g, Placed p, Theme th, Hit sel, Warp[] hoveredOut,
                              float x, float y, float w, float h, boolean interactive) {
        Pixel.box(g, x + 2, y + 3, w, h, P, 1, Colors.withAlpha(0xFF000000, 0.3f));
        Pixel.framedBox(g, x, y, w, h, P, 2, th.card(), th.line());
        Ui.text(g, p.island().displayName(), x + POP_PAD + 3, y + POP_PAD + 2, th.textMuted(), 5f, false);

        float ry = y + POP_PAD + POP_HEAD;
        for (Warp w0 : p.warps()) {
            String rid = "row#" + p.island().id() + "#" + w0.id();
            boolean over = interactive && hoverSound(rid, hovered(x + 2, ry, w - 4, ROW_H));
            boolean selRow = sel != null && sel.warp() == w0;
            float hv = anim(rid + "#hover", over || selRow ? 1f : 0f, 20f);
            boolean locked = CozyConfig.get().greyLockedWarps && Warps.locked(w0);
            boolean fav = CozyConfig.get().favoriteWarps.contains(w0.id());

            if (hv > 0.01f) Pixel.rect(g, x + 2, ry, w - 4, ROW_H, Colors.withAlpha(th.accent(), hv));
            int fg = Colors.lerp(locked ? LOCK_GREY : th.text(), th.onAccent(), hv);
            int dim = Colors.lerp(locked ? LOCK_GREY : th.textMuted(), th.onAccent(), hv * 0.8f);

            Ui.text(g, fav ? "*" : ">", x + POP_PAD + 3, ry + 2.5f, fav ? th.accentLight() : dim, 5f, false);
            Ui.text(g, w0.displayName(), x + POP_PAD + 10, ry + 2.5f, fg, 5f, false);
            float rx = x + w - POP_PAD - 3;
            if (w0.command() != null) {
                String cmd = "/warp " + w0.command();
                rx -= Text.width(cmd, 4f);
                Ui.text(g, cmd, rx, ry + 3.5f, dim, 4f, false);
                rx -= 6;
            }
            String tag = tagLabel(w0);
            if (tag != null) {
                float tw = Text.width(tag, 4f) + 4;
                rx -= tw;
                Pixel.box(g, rx, ry + 2, tw, 6, P, 1, th.chip());
                Ui.text(g, tag, rx + 2, ry + 3, th.accentLight(), 4f, false);
            }

            if (over) {
                hoveredOut[0] = w0;
                if (rightClick) toggleFavorite(w0);
                if (clicked(x + 2, ry, w - 4, ROW_H)) doWarp(w0);
            }
            ry += ROW_H;
        }
    }

    /** Favourites and the last warps, as chips at the bottom of the panel. */
    private void drawQuickBar(GuiGraphicsExtractor g, WarpLayout layout, Theme th, Warp[] hoveredOut) {
        float x = panelX + 12, y = panelY + panelH - 8 - BAR_H;
        x = quickGroup(g, layout, th, tr("cozywarpmenu.screen.favorites"), CozyConfig.get().favoriteWarps, x, y, hoveredOut, "fav");
        Pixel.rect(g, x + 2, y + 2, P, BAR_H - 4, th.line());
        quickGroup(g, layout, th, tr("cozywarpmenu.screen.recent"), CozyConfig.get().recentWarps, x + 8, y, hoveredOut, "recent");
    }

    private float quickGroup(GuiGraphicsExtractor g, WarpLayout layout, Theme th, String label, Iterable<String> ids,
                             float x, float y, Warp[] hoveredOut, String key) {
        Ui.text(g, label, x, y + 3, th.textMuted(), 5f, false);
        x += Text.width(label, 5f) + 5;
        for (String id : ids) {
            Warp w = findWarp(layout, id);
            if (w == null || !Warps.visible(w)) continue;
            String name = shortLabel(layout, w);
            float cw = Text.width(name, 5f) + 10;
            if (x + cw > panelX + panelW - 12) break;
            String cid = "quick#" + key + "#" + id;
            boolean over = hoverSound(cid, hovered(x, y, cw, BAR_H));
            float t = anim(cid + "#hover", over ? 1f : 0f, 18f);
            style().chip(g, name, x, y - t, cw, BAR_H, Colors.lerp(th.chip(), th.accent(), t), Colors.lerp(th.text(), th.onAccent(), t));
            if (over) {
                hoveredOut[0] = w;
                if (rightClick) toggleFavorite(w);
            }
            if (clicked(x, y, cw, BAR_H)) doWarp(w);
            x += cw + 3;
        }
        return x + 3;
    }

    /** Square button with a pixel gear; returns true when clicked. */
    private boolean gearButton(GuiGraphicsExtractor g, float x, float y, float s) {
        Theme th = ThemeManager.current();
        boolean over = hoverSound("gear", hovered(x, y, s, s));
        float t = anim("gear#hover", over ? 1f : 0f, 18f);
        Pixel.box(g, x, y - t, s, s, P, 1, Colors.lerp(th.card(), th.hover(), t));
        Pixel.icon(g, GEAR, x + (s - 7 * P) / 2f, y - t + (s - 7 * P) / 2f, P, Colors.lerp(th.textSecondary(), th.accentLight(), t));
        boolean c = clicked(x, y, s, s);
        if (c) UiSounds.click();
        return c;
    }

    /** What has been typed so far; there is no search field until the first key. */
    private void drawSearchPill(GuiGraphicsExtractor g, Theme th, float x, float y, float w, float h) {
        Pixel.framedBox(g, x, y, w, h, P, 2, th.backgroundDeep(), th.accent());
        Pixel.icon(g, Pixel.SEARCH, x + 5, y + (h - 7) / 2f, P, th.accentLight());
        Ui.text(g, query, x + 15, y + 5, th.text(), 5f, false);
        if ((System.nanoTime() / 500_000_000L) % 2 == 0) {
            Pixel.rect(g, x + 16 + Text.width(query, 5f), y + 4, P, 8, th.accentLight());
        }
    }

    /** Dropdown under the search field. */
    private void drawResults(GuiGraphicsExtractor g, List<Hit> hits, Theme th, float x, float y, float w, Warp[] hoveredOut) {
        float rh = 16, h = Math.max(1, hits.size()) * rh + 4;
        Pixel.box(g, x + 2, y + 3, w, h, P, 1, Colors.withAlpha(0xFF000000, 0.3f));
        Pixel.framedBox(g, x, y, w, h, P, 2, th.card(), th.line());
        if (hits.isEmpty()) {
            Ui.text(g, tr("cozywarpmenu.screen.noHits"), x + 6, y + 5, th.textMuted(), 5f, false);
            return;
        }
        float ry = y + 2;
        for (int i = 0; i < hits.size(); i++) {
            Hit hit = hits.get(i);
            boolean over = hovered(x + 2, ry, w - 4, rh);
            if (over && mx != lastMxForResults) selected = i;
            boolean sel = i == selected;
            if (sel) Pixel.rect(g, x + 2, ry, w - 4, rh, th.accent());
            int fg = sel ? th.onAccent() : th.text();
            Ui.text(g, hit.label(), x + 6, ry + 2f, fg, 5f, false);
            Ui.text(g, hit.island().displayName(), x + 6, ry + 9.5f, sel ? th.onAccent() : th.textMuted(), 4f, false);
            if (hit.warp().command() != null) {
                String cmd = "/warp " + hit.warp().command();
                Ui.text(g, cmd, x + w - 6 - Text.width(cmd, 4f), ry + 6, sel ? th.onAccent() : th.textMuted(), 4f, false);
            }
            if (over) hoveredOut[0] = hit.warp();
            if (clicked(x + 2, ry, w - 4, rh)) doWarp(hit.warp());
            ry += rh;
        }
        lastMxForResults = mx;
    }

    private float lastMxForResults = Float.NaN;

    // ======================= search =======================

    private record Hit(Island island, Warp warp, String label) {}

    private static List<Hit> search(WarpLayout layout, String q) {
        List<Hit> exact = new ArrayList<>(), rest = new ArrayList<>();
        for (Island island : layout.islands()) {
            for (Warp w : island.warps()) {
                if (!Warps.visible(w)) continue;
                String label = label(island, w);
                boolean isExact = q.equals(w.command()) || w.aliases().contains(q);
                String all = (label + " " + island.displayName() + " " + w.displayName() + " "
                        + Objects.toString(w.command(), "") + " " + String.join(" ", w.aliases())).toLowerCase(Locale.ROOT);
                if (isExact) exact.add(new Hit(island, w, label));
                else if (all.contains(q)) rest.add(new Hit(island, w, label));
            }
        }
        exact.addAll(rest);
        return exact.size() > MAX_RESULTS ? exact.subList(0, MAX_RESULTS) : exact;
    }

    /** An island's first warp is its spawn; outside the island's own list it is called by the island name. */
    private static String label(Island island, Warp w) {
        return island.warps().getFirst() == w || "Spawn".equals(w.name()) ? island.displayName() : w.displayName();
    }

    private static String shortLabel(WarpLayout layout, Warp w) {
        for (Island island : layout.islands()) if (island.warps().contains(w)) return label(island, w);
        return w.displayName();
    }

    private static String tagLabel(Warp w) {
        if (w.hasTag("bingo")) return "Bingo";
        if (w.hasTag("event")) return "Event";
        return null;
    }

    private static Placed find(List<Placed> placed, String id) {
        for (Placed p : placed) if (p.island().id().equals(id)) return p;
        return null;
    }

    private static Warp findWarp(WarpLayout layout, String id) {
        for (Island island : layout.islands()) for (Warp w : island.warps()) if (w.id().equals(id)) return w;
        return null;
    }

    // ======================= actions =======================

    private void toggleFavorite(Warp w) {
        CozyConfig c = CozyConfig.get();
        if (!c.favoriteWarps.remove(w.id())) c.favoriteWarps.add(w.id());
        CozyConfig.save();
        UiSounds.click();
    }

    private void doWarp(Warp warp) {
        // a slot warp the server refused (an eye still rogue) leaves the menu open: allow another try
        if (warped && warp.command() == null && System.nanoTime() - warpedNs > 1_500_000_000L) warped = false;
        if (warped) return;
        if (!Warps.warp(warp, menu)) {
            UiSounds.remove();
            return;
        }
        warped = true;
        warpedNs = System.nanoTime();
        UiSounds.confirm();
        CozyConfig c = CozyConfig.get();
        c.recentWarps.remove(warp.id());
        c.recentWarps.addFirst(warp.id());
        while (c.recentWarps.size() > MAX_RECENT) c.recentWarps.removeLast();
        CozyConfig.save();
        // Command warps: close our screen (and Hypixel's menu). Slot warps: Hypixel closes the menu itself.
        if (warp.command() != null) onClose();
    }

    private static Image picture(Island island, boolean smooth) {
        if (island.texture() == null) return null;
        Identifier id = Identifier.tryParse(island.texture());
        if (id == null) return null;
        Image img = Images.pack(id, smooth ? FilterMode.LINEAR : FilterMode.NEAREST);
        return img.isFailed() ? null : img;
    }

    private static ItemStack icon(Island island) {
        if (island.icon() == null) return ItemStack.EMPTY;
        Identifier id = Identifier.tryParse(island.icon());
        if (id == null) return ItemStack.EMPTY;
        return BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    // ======================= input =======================

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) rightClick = true;
        return super.mouseClicked(event, doubleClick);
    }

    /** The search has no field: typing anywhere searches. Text input must be on for characters to arrive. */
    @Override
    protected void init() {
        super.init();
        if (!typing) {
            typing = true;
            Minecraft.getInstance().textInputManager().startTextInput(this);
        }
    }

    @Override
    public void removed() {
        if (typing) {
            typing = false;
            Minecraft.getInstance().textInputManager().stopTextInput(this);
        }
        super.removed();
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        int cp = event.codepoint();
        if (cp < 32 || cp == 127 || query.length() >= MAX_QUERY) return true;
        if (query.isEmpty() && cp == ' ') return true;
        query += new String(Character.toChars(cp));
        selected = 0;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!query.isEmpty()) {
            switch (event.key()) {
                case InputConstants.KEY_DOWN -> selected++;
                case InputConstants.KEY_UP -> selected = Math.max(0, selected - 1);
                case InputConstants.KEY_BACKSPACE -> {
                    query = event.hasControlDown() ? "" : query.substring(0, query.length() - 1);
                    selected = 0;
                }
                case InputConstants.KEY_ESCAPE -> query = "";
                case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> enterPressed = true;
                default -> { return super.keyPressed(event); }
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        closeSound();
        Minecraft mc = Minecraft.getInstance();
        if (menu != null && mc.player != null) {
            mc.player.closeContainer();      // tells Hypixel the menu is closed and clears the screen
        } else {
            super.onClose();
        }
    }

    @Override
    public void tick() {
        super.tick();
        // Hypixel closed or replaced the menu behind us (e.g. after a Rift warp)
        Minecraft mc = Minecraft.getInstance();
        if (menu != null && mc.player != null && mc.player.containerMenu != menu) {
            mc.setScreenAndShow(null);
        }
    }
}
