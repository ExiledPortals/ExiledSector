package exiledsector.skills.skilleffect.render;

public final class Fade {

    private Fade() {
    }

    public static float step(float level, boolean rising, float stepSize) {
        return unit(level + (rising ? stepSize : -stepSize));
    }

    public static float unit(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    public static float lerp(float from, float to, float share) {
        return from + (to - from) * share;
    }

    public static float easeOut(float progress) {
        float remaining = 1f - progress;
        return 1f - remaining * remaining;
    }

    public static float smooth(float level) {
        return level * level * (3f - 2f * level);
    }

    public static float window(float from, float to, float value) {
        return smooth(unit((value - from) / (to - from)));
    }

    public static float pulse(float phaseRadians) {
        return 0.5f + 0.5f * (float) Math.sin(phaseRadians);
    }

    public static float cycle(float seconds, float period) {
        float cycle = seconds % period / period;
        return cycle < 0f ? cycle + 1f : cycle;
    }
}
