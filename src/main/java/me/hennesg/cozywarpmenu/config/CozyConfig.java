package me.hennesg.cozywarpmenu.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import me.hennesg.cozywarpmenu.CozyWarpMenu;
import me.hennesg.cozywarpmenu.ui.theme.ThemeManager;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The whole configuration of the mod, stored as {@code config/cozywarpmenu.json}.
 * Change a field, then call {@link #save()}.
 */
public final class CozyConfig {

    private static final Logger LOGGER = LoggerFactory.getLogger("CozyWarpMenu/Config");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static CozyConfig instance = new CozyConfig();

    /** Replace Hypixel's Fast Travel and Porhtal menus with our own. */
    public boolean enabled = true;
    /** Theme id, e.g. "nacht". */
    public String theme = ThemeManager.DEFAULT;
    /** Small UI sounds on hover and click. */
    public boolean sounds = true;
    /** Show Jerry's Workshop only in December or during Late Winter. */
    public boolean seasonalJerry = true;
    /** Hide warps that carry a tag listed in {@link #hiddenTags}. */
    public boolean hideUnobtainable = true;
    /** Tags hidden by {@link #hideUnobtainable}, e.g. "bingo". */
    public Set<String> hiddenTags = new LinkedHashSet<>(Set.of("bingo"));
    /** Draw warps the server told us are locked in grey. */
    public boolean greyLockedWarps = true;
    /** Warps Hypixel refused with "not unlocked" / "not visited". Cleared when a warp succeeds. */
    public Set<String> lockedWarps = new LinkedHashSet<>();
    /** Warp ids pinned to the quick bar; right-click a warp to pin or unpin it. */
    public Set<String> favoriteWarps = new LinkedHashSet<>(java.util.List.of("garden", "hub", "forge", "isle"));
    /** The last warps used, newest first. */
    public java.util.List<String> recentWarps = new java.util.ArrayList<>();
    /** Only log warp commands instead of sending them (for testing without Hypixel). */
    public boolean debug = false;

    public static CozyConfig get() {
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve(CozyWarpMenu.MOD_ID + ".json");
    }

    public static void load() {
        Path file = path();
        if (Files.exists(file)) {
            try {
                CozyConfig loaded = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), CozyConfig.class);
                if (loaded != null) instance = loaded.sanitized();
            } catch (IOException | JsonParseException e) {
                LOGGER.error("Could not read {}, using defaults", file, e);
            }
        }
        save();
    }

    public static void save() {
        Path file = path();
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, GSON.toJson(instance), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            LOGGER.error("Could not save {}", file, e);
        }
    }

    /** Gson leaves fields missing from the file as null; put defaults back. */
    private CozyConfig sanitized() {
        CozyConfig d = new CozyConfig();
        if (theme == null) theme = d.theme;
        if (hiddenTags == null) hiddenTags = d.hiddenTags;
        if (lockedWarps == null) lockedWarps = d.lockedWarps;
        if (favoriteWarps == null) favoriteWarps = d.favoriteWarps;
        if (recentWarps == null) recentWarps = d.recentWarps;
        return this;
    }
}
