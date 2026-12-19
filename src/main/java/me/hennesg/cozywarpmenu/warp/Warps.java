package me.hennesg.cozywarpmenu.warp;

import me.hennesg.cozywarpmenu.config.CozyConfig;
import me.hennesg.cozywarpmenu.layout.WarpLayout.Warp;
import me.hennesg.cozywarpmenu.skyblock.SkyblockInfo;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;

/**
 * Sends warps and learns from Hypixel's replies which warps are locked.
 * Every warp is started by a click or key press of the player; nothing here runs on its own.
 */
public final class Warps {

    private static final Logger LOGGER = LoggerFactory.getLogger("CozyWarpMenu/Warp");
    /** Replies count for the last warp only within this time. */
    private static final long REPLY_WINDOW_MS = 6000;
    private static final long HOTKEY_COOLDOWN_MS = 2000;

    private static String pendingWarp;
    private static long pendingSince;
    private static long lastHotkey;

    private Warps() {}

    /** Should this warp appear on the map at all? */
    public static boolean visible(Warp warp) {
        CozyConfig c = CozyConfig.get();
        if (warp.hasTag("jerry") && c.seasonalJerry && !c.debug && !SkyblockInfo.jerrySeason()) return false;
        if (c.hideUnobtainable) {
            for (String tag : warp.tags()) if (c.hiddenTags.contains(tag)) return false;
        }
        return true;
    }

    public static boolean locked(Warp warp) {
        return CozyConfig.get().lockedWarps.contains(warp.id());
    }

    /**
     * Warps by command ({@code /warp <command>}) or, for warps without one, by clicking the matching item
     * in the open menu. Returns false if nothing could be done.
     */
    public static boolean warp(Warp warp, AbstractContainerMenu menu) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return false;

        if (warp.command() != null) {
            String command = "warp " + warp.command();
            remember(warp);
            if (CozyConfig.get().debug) {
                LOGGER.info("[debug] would send /{}", command);
                player.sendSystemMessage(Component.translatable("cozywarpmenu.debug.command", "/" + command));
            } else {
                player.connection.sendCommand(command);
            }
            return true;
        }

        if (warp.slot() != null && menu != null) {
            int index = findSlot(menu, warp.slot());
            if (index < 0) {
                LOGGER.warn("No item named like '{}' in the open menu", warp.slot());
                return false;
            }
            remember(warp);
            if (CozyConfig.get().debug) {
                LOGGER.info("[debug] would click slot {} ({})", index, warp.slot());
                player.sendSystemMessage(Component.translatable("cozywarpmenu.debug.slot", index, warp.slot()));
            } else if (mc.gameMode != null) {
                mc.gameMode.handleContainerInput(menu.containerId, index, 0, ContainerInput.PICKUP, player);
            }
            return true;
        }
        return false;
    }

    /** First slot of the container (not the player inventory) whose item name contains {@code text}. */
    public static int findSlot(AbstractContainerMenu menu, String text) {
        String needle = normalize(text);
        int containerSlots = menu.slots.size() - 36;               // the last 36 slots are the player inventory
        for (int i = 0; i < Math.max(0, containerSlots); i++) {
            Slot slot = menu.slots.get(i);
            if (!slot.hasItem()) continue;
            if (normalize(slot.getItem().getHoverName().getString()).contains(needle)) return i;
        }
        return -1;
    }

    /** Key press outside of a menu: open Hypixel's Fast Travel menu, which we then replace. */
    public static void openFromHotkey() {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        if (mc.player == null || now - lastHotkey < HOTKEY_COOLDOWN_MS) return;
        lastHotkey = now;
        if (CozyConfig.get().debug && !SkyblockInfo.onSkyblock()) {
            mc.setScreenAndShow(new me.hennesg.cozywarpmenu.screen.WarpMenuScreen(
                    me.hennesg.cozywarpmenu.layout.Layouts.OVERWORLD, null));
            return;
        }
        if (SkyblockInfo.onSkyblock()) mc.player.connection.sendCommand("warp");
    }

    /** Looks at chat for Hypixel's answer to the last warp. Called for every game message. */
    public static void onChat(Component message) {
        if (pendingWarp == null) return;
        if (System.currentTimeMillis() - pendingSince > REPLY_WINDOW_MS) {
            pendingWarp = null;
            return;
        }
        String text = ChatFormatting.stripFormatting(message.getString());
        if (text == null) return;
        String s = text.trim().toLowerCase(Locale.ROOT);
        CozyConfig c = CozyConfig.get();
        if (s.startsWith("warping")) {
            if (c.lockedWarps.remove(pendingWarp)) CozyConfig.save();
            pendingWarp = null;
        } else if (s.contains("haven't unlocked this fast travel destination")
                || s.contains("need to have visited this island")) {
            if (c.lockedWarps.add(pendingWarp)) CozyConfig.save();
            pendingWarp = null;
        }
    }

    private static void remember(Warp warp) {
        pendingWarp = warp.id();
        pendingSince = System.currentTimeMillis();
    }

    private static String normalize(String s) {
        String stripped = ChatFormatting.stripFormatting(s);
        return (stripped == null ? s : stripped).toLowerCase(Locale.ROOT).trim();
    }
}
