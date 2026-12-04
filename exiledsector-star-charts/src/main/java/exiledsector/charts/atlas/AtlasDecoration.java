package exiledsector.charts.atlas;

import exiledsector.skills.skilleffect.render.Fade;

import java.awt.Color;
import java.util.List;

public record AtlasDecoration(String id, List<String> sprites, String glow, int columns, int rows, float size, float sizeJitter, int count,
                              float spread, float spin, float drift, Color colour, Color glowColour, float alpha, float pulse, float ping,
                              List<String> scatter) {

    public AtlasDecoration {
        sprites = List.copyOf(sprites);
        glow = glow == null ? "" : glow;
        columns = Math.max(1, columns);
        rows = Math.max(1, rows);
        size = Math.max(0f, size);
        sizeJitter = Fade.unit(sizeJitter);
        count = Math.max(1, count);
        spread = Math.max(0f, spread);
        spin = Math.max(0f, spin);
        drift = Math.max(0f, drift);
        alpha = Fade.unit(alpha);
        pulse = Math.max(0f, pulse);
        ping = Math.max(0f, ping);
        scatter = scatter == null ? List.of() : List.copyOf(scatter);
    }
}
