package me.hennesg.cozywarpmenu.render;

public final class Anim {
    private Anim() {}

    public static float clamp01(float t) { return Math.max(0f, Math.min(1f, t)); }
    public static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    // Easing-Funktionen: t von 0..1 rein, 0..1 raus (Verlauf der Bewegung)
    public static float easeInQuad(float t)     { return t * t; }
    public static float easeOutQuad(float t)    { return 1 - (1 - t) * (1 - t); }
    public static float easeOutCubic(float t)   { float u = 1 - t; return 1 - u * u * u; }
    public static float easeInOutCubic(float t) { return t < 0.5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2; }
    public static float easeOutBack(float t) {
        float c1 = 1.70158f, c3 = c1 + 1;
        float u = t - 1;
        return 1 + c3 * u * u * u + c1 * u * u;
    }

    /** Sanftes Pulsieren zwischen 0 und 1, speedHz = Schwingungen pro Sekunde. */
    public static float pulse(float speedHz) {
        double t = (System.currentTimeMillis() % 1_000_000L) / 1000.0;
        return (float) (0.5 + 0.5 * Math.sin(2 * Math.PI * speedHz * t));
    }

    /**
     * Folgt einem Zielwert weich, unabhängig von den FPS.
     * Beispiel: Hover-Effekt -> hover.update(isHovered ? 1 : 0)
     */
    public static final class Smooth {
        private float value;
        private final float speed;
        private long last = System.nanoTime();

        public Smooth(float start, float speed) { this.value = start; this.speed = speed; }

        public float update(float target) {
            long now = System.nanoTime();
            float dt = Math.min((now - last) / 1_000_000_000f, 0.1f);
            last = now;
            value += (target - value) * (1f - (float) Math.exp(-speed * dt));
            return value;
        }
        public float get() { return value; }

        /** Setzt den Wert sofort, ohne Animation. */
        public void set(float v) {
            value = v;
            last = System.nanoTime();
        }
    }

    /**
     * Feder: folgt dem Ziel mit Schwung und schwingt leicht über (wirkt lebendiger als {@link Smooth}).
     * {@code stiffness} = wie schnell (z. B. 300), {@code damping} = wie stark gebremst (z. B. 22; kleiner = mehr Überschwingen).
     */
    public static final class Spring {
        private float value, velocity;
        private final float stiffness, damping;
        private long last = System.nanoTime();

        public Spring(float start, float stiffness, float damping) {
            this.value = start;
            this.stiffness = stiffness;
            this.damping = damping;
        }

        public float update(float target) {
            long now = System.nanoTime();
            float dt = Math.min((now - last) / 1_000_000_000f, 0.05f);
            last = now;
            // in kleinen Schritten rechnen, damit die Feder auch bei wenigen FPS stabil bleibt
            int steps = Math.max(1, (int) Math.ceil(dt / 0.004f));
            float h = dt / steps;
            for (int i = 0; i < steps; i++) {
                float accel = stiffness * (target - value) - damping * velocity;
                velocity += accel * h;
                value += velocity * h;
            }
            if (Math.abs(target - value) < 1e-4f && Math.abs(velocity) < 1e-3f) {
                value = target;
                velocity = 0f;
            }
            return value;
        }

        public float get() { return value; }
    }
}
