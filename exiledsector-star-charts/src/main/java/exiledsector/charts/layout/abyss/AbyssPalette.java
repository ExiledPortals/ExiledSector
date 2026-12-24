package exiledsector.charts.layout.abyss;


import exiledsector.Easing;
import java.awt.Color;

public record AbyssPalette(Color colour, Color darkColour, float vignette) {

    public AbyssPalette {
        vignette = Easing.unit(vignette);
    }
}
