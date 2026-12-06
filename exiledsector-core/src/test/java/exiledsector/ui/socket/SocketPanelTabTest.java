package exiledsector.ui.socket;

import com.fs.starfarer.api.ui.Fonts;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SocketPanelTabTest {

    @Test
    void theTabRowFallsBackToNarrowerFontsThenShortLabelsWhenThreeTabsDoNotFitBesideClose() {
        List<String> fullLabels = List.of("Hull Items", "Hull Upgrades", "Hull Patterns");
        List<String> shortLabels = List.of("Items", "Upgrades", "Patterns");
        BiFunction<String, String, Float> measure = (label, font) -> label.length() * charWidth(font);

        assertEquals(new HoloPanel.TabRowFit(fullLabels, 0), HoloPanel.fittingTabRow(fullLabels, shortLabels, 1000f, measure));
        assertEquals(new HoloPanel.TabRowFit(fullLabels, 1), HoloPanel.fittingTabRow(fullLabels, shortLabels, 440f, measure));
        assertEquals(new HoloPanel.TabRowFit(fullLabels, 2), HoloPanel.fittingTabRow(fullLabels, shortLabels, 300f, measure));
        assertEquals(new HoloPanel.TabRowFit(shortLabels, 2), HoloPanel.fittingTabRow(fullLabels, shortLabels, 200f, measure));
        assertEquals(new HoloPanel.TabRowFit(shortLabels, 2), HoloPanel.fittingTabRow(fullLabels, shortLabels, 10f, measure));
        assertEquals(new HoloPanel.TabRowFit(List.of(), 0), HoloPanel.fittingTabRow(List.of(), List.of(), 0f, measure));
    }

    private static float charWidth(String font) {
        if (Fonts.ORBITRON_20AABOLD.equals(font)) {
            return 12f;
        }
        return Fonts.ORBITRON_20AA.equals(font) ? 10f : 6f;
    }
}
