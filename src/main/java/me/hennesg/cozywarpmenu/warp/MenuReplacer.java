package me.hennesg.cozywarpmenu.warp;

import me.hennesg.cozywarpmenu.config.CozyConfig;
import me.hennesg.cozywarpmenu.layout.Layouts;
import me.hennesg.cozywarpmenu.screen.WarpMenuScreen;
import me.hennesg.cozywarpmenu.skyblock.SkyblockInfo;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;

/**
 * Swaps Hypixel's "Fast Travel" chest (and the Rift's "Porhtal") for our map. The chest stays open on the
 * server; our screen keeps its menu so Rift warps can click the right slot.
 */
public final class MenuReplacer {

    private static final String FAST_TRAVEL = "Fast Travel";
    private static final String PORHTAL = "Porhtal";

    /** Screen the player asked to see as it is ("Hypixel menu" button). */
    private static Screen allowed;

    private MenuReplacer() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> onInit(mc, screen));
    }

    /** Lets {@code screen} open once without being replaced. */
    public static void allowOnce(Screen screen) {
        allowed = screen;
    }

    private static void onInit(Minecraft mc, Screen screen) {
        if (!(screen instanceof ContainerScreen chest) || mc.player == null) return;
        if (screen == allowed) {
            allowed = null;
            return;
        }
        CozyConfig c = CozyConfig.get();
        if (!c.enabled || !(SkyblockInfo.onSkyblock() || c.debug)) return;

        String title = ChatFormatting.stripFormatting(chest.getTitle().getString());
        if (title == null) return;
        String layout = switch (title.trim()) {
            case FAST_TRAVEL -> Layouts.OVERWORLD;
            case PORHTAL -> Layouts.RIFT;
            default -> null;
        };
        if (layout != null) mc.setScreenAndShow(new WarpMenuScreen(layout, chest.getMenu(), screen));
    }
}
