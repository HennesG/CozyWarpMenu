package me.hennesg.cozywarpmenu.skyblock;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;

import java.time.LocalDate;
import java.time.Month;
import java.util.Locale;

/** Reads what little we need from the sidebar: are we on SkyBlock, and is it Late Winter? */
public final class SkyblockInfo {

    private static boolean onSkyblock;
    private static boolean lateWinter;

    private SkyblockInfo() {}

    public static boolean onSkyblock() {
        return onSkyblock;
    }

    /** Jerry's Workshop is open in Late Winter; we also show it all of December, like Hypixel's event. */
    public static boolean jerrySeason() {
        return lateWinter || LocalDate.now().getMonth() == Month.DECEMBER;
    }

    /** Called once per second from the client tick. */
    public static void update(Minecraft mc) {
        onSkyblock = false;
        lateWinter = false;
        if (mc.level == null) return;
        try {
            Scoreboard board = mc.level.getScoreboard();
            Objective objective = board.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (objective == null) return;
            String title = strip(objective.getDisplayName().getString()).toUpperCase(Locale.ROOT);
            onSkyblock = title.contains("SKYBLOCK") || title.contains("SKIBLOCK");
            if (!onSkyblock) return;
            for (ScoreHolder holder : board.getTrackedPlayers()) {
                if (!board.listPlayerScores(holder).containsKey(objective)) continue;
                PlayerTeam team = board.getPlayersTeam(holder.getScoreboardName());
                if (team == null) continue;
                String line = strip(team.getPlayerPrefix().getString() + team.getPlayerSuffix().getString());
                if (line.trim().startsWith("Late Winter")) lateWinter = true;
            }
        } catch (RuntimeException ignored) {
            // the scoreboard can change while we read it
        }
    }

    private static String strip(String s) {
        String out = ChatFormatting.stripFormatting(s);
        return out == null ? "" : out;
    }
}
