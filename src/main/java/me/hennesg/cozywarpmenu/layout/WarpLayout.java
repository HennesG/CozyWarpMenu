package me.hennesg.cozywarpmenu.layout;

import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * A map of islands, read from {@code assets/cozywarpmenu/layout/<id>.json}. Resource packs can replace it.
 *
 * @param columns width of the grid the islands are placed on
 * @param rows    height of the grid
 * @param smooth  draw pictures with smooth scaling (renders) instead of sharp pixels (pixel art)
 * @param background picture of the whole map drawn under the islands, e.g. a render of the Rift; may be null.
 *                With a background, islands without their own picture are drawn as labelled markers.
 */
public record WarpLayout(String id, int columns, int rows, boolean smooth, String background, List<Island> islands) {

    /**
     * An island on the grid.
     *
     * @param x,y,w,h position and size in grid cells
     * @param texture island picture, e.g. {@code cozywarpmenu:textures/island/hub.png}; may be null
     * @param icon    item id drawn when there is no picture, e.g. {@code minecraft:oak_sapling}
     * @param frame   the picture is a rectangular screenshot, not a free-standing render: draw it in a frame
     */
    public record Island(String id, String name, int x, int y, int w, int h, String texture, String icon,
                         boolean frame, List<Warp> warps) {

        public String displayName() {
            return translated("cozywarpmenu.island." + id, name);
        }
    }

    /**
     * A warp point on an island.
     *
     * @param x,y     position inside the island, 0..1
     * @param command argument of {@code /warp}, e.g. "dungeons"; null for warps that click a menu slot
     * @param slot    for menus without commands (the Rift): text the item name in the open menu must contain
     * @param tags    e.g. "jerry", "bingo", "event"
     * @param aliases other {@code /warp} names Hypixel accepts, found by the search
     */
    public record Warp(String id, String name, float x, float y, String command, String slot, List<String> tags,
                       List<String> aliases) {

        public String displayName() {
            return translated("cozywarpmenu.warp." + id, name);
        }

        public boolean hasTag(String tag) {
            return tags.contains(tag);
        }
    }

    private static String translated(String key, String fallback) {
        return Component.translatableWithFallback(key, fallback).getString();
    }
}
