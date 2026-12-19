package me.hennesg.cozywarpmenu.ui.widget;

import me.hennesg.cozywarpmenu.render.Anim;

import java.util.HashMap;
import java.util.Map;

/** Weich animierte Werte pro Schlüssel, z. B. für Hover: get("btn1#hover", hovered ? 1 : 0, 14f). */
public final class Anims {
    private final Map<String, Anim.Smooth> anims = new HashMap<>();
    private final Map<String, Anim.Spring> springs = new HashMap<>();

    public float get(String key, float target, float speed) {
        return anims.computeIfAbsent(key, k -> new Anim.Smooth(target, speed)).update(target);
    }

    /** Wie {@link #get}, aber als Feder mit leichtem Überschwingen. */
    public float spring(String key, float target, float stiffness, float damping) {
        return springs.computeIfAbsent(key, k -> new Anim.Spring(target, stiffness, damping)).update(target);
    }
}
