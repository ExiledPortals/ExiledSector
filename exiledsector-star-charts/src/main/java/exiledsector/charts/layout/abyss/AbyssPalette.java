package exiledsector.charts.layout.abyss;

import exiledsector.skills.skilleffect.render.Fade;

import java.awt.Color;

public record AbyssPalette(String id, Color colour, Color darkColour, float vignette) {

    public AbyssPalette {
        vignette = Fade.unit(vignette);
    }
}
