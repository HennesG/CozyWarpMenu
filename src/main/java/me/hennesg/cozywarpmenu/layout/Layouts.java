package me.hennesg.cozywarpmenu.layout;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.hennesg.cozywarpmenu.CozyWarpMenu;
import me.hennesg.cozywarpmenu.layout.WarpLayout.Island;
import me.hennesg.cozywarpmenu.layout.WarpLayout.Warp;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Loads layouts through the resource manager, so resource packs can override them. Cached until reload. */
public final class Layouts {

    public static final String OVERWORLD = "overworld";
    public static final String RIFT = "rift";

    private static final Logger LOGGER = LoggerFactory.getLogger("CozyWarpMenu/Layout");
    private static final Map<String, WarpLayout> CACHE = new ConcurrentHashMap<>();

    private Layouts() {}

    public static WarpLayout get(String id) {
        return CACHE.computeIfAbsent(id, Layouts::load);
    }

    /** Called after resource packs reload. */
    public static void clear() {
        CACHE.clear();
    }

    private static WarpLayout load(String id) {
        Identifier file = Identifier.fromNamespaceAndPath(CozyWarpMenu.MOD_ID, "layout/" + id + ".json");
        Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(file);
        if (res.isEmpty()) {
            LOGGER.error("Layout {} not found", file);
            return new WarpLayout(id, 1, 1, false, null, List.of());
        }
        try (Reader reader = res.get().openAsReader()) {
            return parse(id, JsonParser.parseReader(reader).getAsJsonObject());
        } catch (Exception e) {
            LOGGER.error("Layout {} could not be read", file, e);
            return new WarpLayout(id, 1, 1, false, null, List.of());
        }
    }

    static WarpLayout parse(String id, JsonObject root) {
        List<Island> islands = new ArrayList<>();
        for (JsonElement e : array(root, "islands")) {
            JsonObject o = e.getAsJsonObject();
            String islandId = o.get("id").getAsString();
            List<Warp> warps = new ArrayList<>();
            for (JsonElement w : array(o, "warps")) {
                JsonObject wo = w.getAsJsonObject();
                List<String> tags = new ArrayList<>();
                for (JsonElement t : array(wo, "tags")) tags.add(t.getAsString());
                List<String> aliases = new ArrayList<>();
                for (JsonElement a : array(wo, "aliases")) aliases.add(a.getAsString());
                warps.add(new Warp(
                        wo.get("id").getAsString(),
                        string(wo, "name", wo.get("id").getAsString()),
                        (float) number(wo, "x", 0.5), (float) number(wo, "y", 0.5),
                        string(wo, "command", null), string(wo, "slot", null),
                        List.copyOf(tags), List.copyOf(aliases)));
            }
            islands.add(new Island(islandId, string(o, "name", islandId),
                    (int) number(o, "x", 0), (int) number(o, "y", 0),
                    (int) number(o, "w", 4), (int) number(o, "h", 3),
                    string(o, "texture", null), string(o, "icon", null),
                    o.has("frame") && o.get("frame").getAsBoolean(), List.copyOf(warps)));
        }
        return new WarpLayout(id, Math.max(1, (int) number(root, "columns", 32)),
                Math.max(1, (int) number(root, "rows", 18)),
                root.has("smooth") && root.get("smooth").getAsBoolean(), string(root, "background", null),
                List.copyOf(islands));
    }

    private static JsonArray array(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonArray() ? o.getAsJsonArray(key) : new JsonArray();
    }

    private static String string(JsonObject o, String key, String fallback) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : fallback;
    }

    private static double number(JsonObject o, String key, double fallback) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsDouble() : fallback;
    }
}
