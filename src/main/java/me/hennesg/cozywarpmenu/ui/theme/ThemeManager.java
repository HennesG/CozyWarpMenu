package me.hennesg.cozywarpmenu.ui.theme;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.hennesg.cozywarpmenu.CozyWarpMenu;
import me.hennesg.cozywarpmenu.ui.theme.Theme.Role;
import me.hennesg.cozywarpmenu.render.Anim;
import me.hennesg.cozywarpmenu.render.color.Colors;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Lädt Themes aus {@code assets/cozywarpmenu/theme/<id>.json}, hält das aktive Theme und blendet beim
 * Wechsel weich über.
 *
 * <pre>
 * {
 *   "name": "Nacht",
 *   "light": false,
 *   "colors": { "panel": "#17142A", "line": "$accent/0.5", ... }
 * }
 * </pre>
 * Werte sind "#RGB", "#RRGGBB", "#RRGGBBAA" oder ein Verweis auf eine andere Rolle ("$accent",
 * "$accent/0.35" = mit 35 % Deckkraft). Abgeleitete Rollen (accent_light, accent_dark, text_muted,
 * success_background) dürfen fehlen, ebenso warning, error und shadow.
 */
public final class ThemeManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("CozyWarpMenu/Theme");

    public static final String DEFAULT = "nacht";
    /** Reihenfolge in der Auswahl. Weitere Dateien im Ordner kommen danach. */
    private static final List<String> BUILTIN = List.of("nacht", "ozean", "nether", "wald", "kirsche");
    /** Alte Theme-Namen (vor dem Umbau) und englische Namen. */
    private static final Map<String, String> ALIASES = Map.of(
            "default", "nacht",
            "dark", "nacht",
            "night", "nacht",
            "light", "nacht",
            "hell", "nacht",                // helles Theme wurde entfernt
            "cherry", "kirsche",
            "ocean", "ozean",
            "forest", "wald");

    /** Dauer der Überblendung beim Theme-Wechsel in Millisekunden. 0 = sofort. */
    public static long TRANSITION_MS = 250;

    private static final Map<String, java.util.Optional<Theme>> PREVIEWS = new java.util.concurrent.ConcurrentHashMap<>();

    private static Theme current = fallback();
    private static Theme from, to;
    private static long start;
    private static boolean transitioning;
    private static boolean initialized;

    private ThemeManager() {}

    // ------------------------------------------------------------------ Öffentliche API

    /** Das aktive Theme (während einer Überblendung die Mischung). Nie null. */
    public static Theme current() {
        return current;
    }

    public static String currentId() {
        return transitioning ? to.id() : current.id();
    }

    /** Beim Start aufrufen. Unbekannte oder kaputte Themes fallen auf {@link #DEFAULT} zurück. */
    public static void init(String id) {
        if (!setTheme(id) && !setTheme(DEFAULT)) LOGGER.error("Kein Theme ladbar, nutze eingebaute Farben");
    }

    /** Wechselt das Theme (alte Namen werden umgeleitet). False, wenn es nicht geladen werden konnte. */
    public static boolean setTheme(String id) {
        String canonical = canonical(id);
        Theme target = load(canonical);
        if (target == null) return false;
        if (TRANSITION_MS > 0 && initialized) {
            from = current;
            to = target;
            start = System.nanoTime();
            transitioning = true;
        } else {
            current = target;
            transitioning = false;
        }
        initialized = true;
        return true;
    }

    /** Lädt das aktive Theme neu, praktisch beim Bearbeiten der JSON. */
    public static void reload() {
        PREVIEWS.clear();
        setTheme(currentId());
    }

    /** Neuer Name für einen alten ("dark" -> "nacht"); unbekannte Namen bleiben, wie sie sind. */
    public static String canonical(String id) {
        if (id == null) return DEFAULT;
        String lower = id.trim().toLowerCase(Locale.ROOT);
        return ALIASES.getOrDefault(lower, lower);
    }

    /** Alle Themes: erst die eingebauten in fester Reihenfolge, dann weitere Dateien im Ordner. */
    public static List<String> available() {
        Set<String> ids = new LinkedHashSet<>(BUILTIN);
        Set<String> extra = new TreeSet<>();
        FabricLoader.getInstance().getModContainer(CozyWarpMenu.MOD_ID)
                .flatMap(c -> c.findPath("assets/" + CozyWarpMenu.MOD_ID + "/theme"))
                .ifPresent(dir -> {
                    try (Stream<Path> files = Files.list(dir)) {
                        files.map(p -> p.getFileName().toString())
                                .filter(n -> n.endsWith(".json"))
                                .map(n -> n.substring(0, n.length() - 5))
                                .filter(ThemeManager::validId)
                                .forEach(extra::add);
                    } catch (IOException e) {
                        LOGGER.warn("Theme-Ordner konnte nicht gelesen werden", e);
                    }
                });
        ids.addAll(extra);
        return new ArrayList<>(ids);
    }

    /** Anzeigename aus der JSON ("name"), sonst die ID. */
    public static String displayName(String id) {
        Theme t = peek(id);
        return t == null ? id : t.name();
    }

    /** Ein Theme ansehen, ohne es zu aktivieren (z. B. für Vorschauen). Zwischengespeichert; null, wenn ungültig. */
    public static Theme peek(String id) {
        String canonical = canonical(id);
        return PREVIEWS.computeIfAbsent(canonical, k -> java.util.Optional.ofNullable(load(k))).orElse(null);
    }

    /** Jeden Frame aufrufen. Führt die Überblendung aus. */
    public static void tick() {
        if (!transitioning) return;
        float t = (System.nanoTime() - start) / 1_000_000f / TRANSITION_MS;
        if (t >= 1f) {
            current = to;
            transitioning = false;
            return;
        }
        current = Theme.lerp(from, to, Anim.easeOutCubic(t));
    }

    // ------------------------------------------------------------------ Laden

    private static Theme load(String id) {
        if (!validId(id)) {
            LOGGER.warn("Ungültige Theme-ID '{}'", id);
            return null;
        }
        String resource = "/assets/" + CozyWarpMenu.MOD_ID + "/theme/" + id + ".json";
        try (InputStream in = ThemeManager.class.getResourceAsStream(resource)) {
            if (in == null) {
                LOGGER.warn("Theme '{}' nicht gefunden", id);
                return null;
            }
            JsonObject root = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            String name = root.has("name") ? root.get("name").getAsString() : id;
            boolean light = root.has("light") && root.get("light").getAsBoolean();
            JsonObject colors = root.has("colors") ? root.getAsJsonObject("colors") : new JsonObject();
            return new Theme(id, name, light, build(id, light, colors));
        } catch (Exception e) {
            LOGGER.error("Theme '{}' konnte nicht geladen werden", id, e);
            return null;
        }
    }

    /** Nur einfache Namen, damit keine Pfade wie "../x" möglich sind. */
    private static boolean validId(String id) {
        return id != null && id.matches("[a-z0-9_-]+");
    }

    private static int[] build(String id, boolean light, JsonObject colors) {
        Map<String, String> raw = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : colors.entrySet()) {
            String key = e.getKey().toLowerCase(Locale.ROOT);
            if (Role.byKey(key) == null) {
                LOGGER.warn("Theme '{}': unbekannte Rolle '{}'", id, key);
                continue;
            }
            if (e.getValue().isJsonPrimitive()) raw.put(key, e.getValue().getAsString());
        }

        int[] out = new int[Role.count()];
        boolean[] set = new boolean[out.length];
        Map<String, Integer> done = new HashMap<>();
        for (String key : raw.keySet()) {
            try {
                Role role = Role.byKey(key);
                out[role.ordinal()] = resolve(key, raw, done, new HashSet<>());
                set[role.ordinal()] = true;
            } catch (RuntimeException ex) {
                LOGGER.warn("Theme '{}', Rolle '{}': {}", id, key, ex.getMessage());
            }
        }

        // Abgeleitete Rollen ergänzen, alles Übrige vom eingebauten Theme nehmen
        Theme base = fallback();
        for (int i = 0; i < out.length; i++) {
            if (set[i]) continue;
            Role role = Role.at(i);
            Integer derived = derive(role, out, set, light);
            if (derived != null) {
                out[i] = derived;
            } else {
                out[i] = base.get(role);
                if (!optional(role)) LOGGER.warn("Theme '{}': Rolle '{}' fehlt", id, role.key);
            }
        }
        return out;
    }

    private static boolean optional(Role role) {
        return role == Role.WARNING || role == Role.ERROR || role == Role.SHADOW;
    }

    /** Wert für eine fehlende, ableitbare Rolle, oder null. */
    private static Integer derive(Role role, int[] c, boolean[] set, boolean light) {
        return switch (role) {
            case ACCENT_LIGHT -> set[Role.ACCENT.ordinal()]
                    ? Colors.lerp(c[Role.ACCENT.ordinal()], light ? 0xFF000000 : 0xFFFFFFFF, light ? 0.3f : 0.45f) : null;
            case ACCENT_DARK -> set[Role.ACCENT.ordinal()]
                    ? Colors.lerp(c[Role.ACCENT.ordinal()], 0xFF000000, 0.45f) : null;
            case TEXT_MUTED -> set[Role.TEXT_SECONDARY.ordinal()] && set[Role.PANEL.ordinal()]
                    ? Colors.lerp(c[Role.TEXT_SECONDARY.ordinal()], c[Role.PANEL.ordinal()], 0.4f) : null;
            case SUCCESS_BACKGROUND -> set[Role.SUCCESS.ordinal()] && set[Role.PANEL.ordinal()]
                    ? Colors.lerp(c[Role.SUCCESS.ordinal()], c[Role.PANEL.ordinal()], 0.8f) : null;
            case BACKGROUND_DEEP -> set[Role.BACKGROUND.ordinal()]
                    ? Colors.lerp(c[Role.BACKGROUND.ordinal()], 0xFF000000, 0.3f) : null;
            default -> null;
        };
    }

    /** Wertet einen Eintrag aus: Hex-Farbe oder Verweis ("$accent" bzw. "$accent/0.35"). */
    private static int resolve(String key, Map<String, String> raw, Map<String, Integer> done, Set<String> stack) {
        Integer cached = done.get(key);
        if (cached != null) return cached;

        String value = raw.get(key);
        if (value == null) throw new IllegalArgumentException("Verweis auf nicht gesetzte Rolle '" + key + "'");
        if (!stack.add(key)) throw new IllegalArgumentException("Zirkelbezug");

        value = value.trim();
        int result;
        if (value.startsWith("$")) {
            String ref = value.substring(1);
            Float alpha = null;
            int slash = ref.indexOf('/');
            if (slash >= 0) {
                alpha = Float.parseFloat(ref.substring(slash + 1).trim());
                ref = ref.substring(0, slash);
            }
            ref = ref.trim().toLowerCase(Locale.ROOT);
            if (Role.byKey(ref) == null) throw new IllegalArgumentException("Unbekannter Verweis '" + ref + "'");
            int base = resolve(ref, raw, done, stack);
            result = alpha == null ? base : Colors.withAlpha(base, alpha);
        } else {
            result = parseHex(value);
        }

        stack.remove(key);
        done.put(key, result);
        return result;
    }

    /** "#RGB", "#RRGGBB" oder "#RRGGBBAA" (Alpha zuletzt, wie in CSS). */
    private static int parseHex(String s) {
        String h = s.startsWith("#") ? s.substring(1) : s;
        if (h.length() == 3) {
            h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
        }
        long v = Long.parseLong(h, 16);
        return switch (h.length()) {
            case 6 -> Colors.argb(255, (int) (v >> 16) & 255, (int) (v >> 8) & 255, (int) v & 255);
            case 8 -> Colors.argb((int) v & 255, (int) (v >> 24) & 255, (int) (v >> 16) & 255, (int) (v >> 8) & 255);
            default -> throw new IllegalArgumentException("Ungültige Farbe '" + s + "'");
        };
    }

    // ------------------------------------------------------------------ Eingebaut

    /** Nacht als Code, falls keine JSON ladbar ist; füllt außerdem fehlende Rollen. */
    private static Theme fallback() {
        int[] c = new int[Role.count()];
        put(c, Role.BACKGROUND, 0xFF13112A);
        put(c, Role.BACKGROUND_DEEP, 0xFF0C0B18);
        put(c, Role.PANEL, 0xFF17142A);
        put(c, Role.SIDEBAR, 0xFF110F20);
        put(c, Role.CARD, 0xFF1D1934);
        put(c, Role.HOVER, 0xFF241F42);
        put(c, Role.LINE, 0xFF3B3368);
        put(c, Role.HIGHLIGHT, 0xFF2C2650);
        put(c, Role.FIELD, 0xFF110F20);
        put(c, Role.CHIP, 0xFF211C3B);
        put(c, Role.TEXT, 0xFFEFEAFF);
        put(c, Role.TEXT_SECONDARY, 0xFFA69FC9);
        put(c, Role.TEXT_MUTED, 0xFF6E6894);
        put(c, Role.ACCENT, 0xFF7C5CFF);
        put(c, Role.ACCENT_LIGHT, 0xFFBBA9FF);
        put(c, Role.ACCENT_DARK, 0xFF44338C);
        put(c, Role.ON_ACCENT, 0xFFFFFFFF);
        put(c, Role.SUCCESS, 0xFF5EE08A);
        put(c, Role.SUCCESS_BACKGROUND, 0xFF183326);
        put(c, Role.WARNING, 0xFFFBBF24);
        put(c, Role.ERROR, 0xFFF87171);
        put(c, Role.SHADOW, 0x8C000000);
        return new Theme(DEFAULT, "Nacht", false, c);
    }

    private static void put(int[] c, Role role, int argb) {
        c[role.ordinal()] = argb;
    }
}
