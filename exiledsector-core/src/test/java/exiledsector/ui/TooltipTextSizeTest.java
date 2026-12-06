package exiledsector.ui;

import exiledsector.items.ItemTooltip;
import exiledsector.testkit.TestLuna;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TooltipTextSizeTest {

    @Test
    void tooltipsDefaultToTheVanillaSizes() {
        TooltipText vanilla = SkillTreePanelStyle.tooltipText();

        assertEquals(UiFonts.TITLE, vanilla.title());
        assertEquals(UiFonts.BODY, vanilla.body());
        assertEquals(UiFonts.HINT, vanilla.hint());
        assertEquals(360f, vanilla.maxTextWidth());
        assertEquals(450f, ItemTooltip.width());
    }

    @Test
    void largeTooltipTextRestoresTheEarlierSizes() {
        turnLargeTooltipTextOn();
        TooltipText large = SkillTreePanelStyle.tooltipText();

        assertEquals(24f, large.title().size());
        assertEquals(20f, large.body().size());
        assertEquals(17f, large.flavour().size());
        assertEquals(480f, large.maxTextWidth());
        assertEquals(700f, ItemTooltip.width());
    }

    @Test
    void largeTooltipTextGrowsEveryTableMeasure() {
        TooltipText.Table vanilla = SkillTreePanelStyle.tooltipText().table();
        turnLargeTooltipTextOn();
        TooltipText.Table large = SkillTreePanelStyle.tooltipText().table();

        assertTrue(large.cell().size() > vanilla.cell().size());
        assertTrue(large.heading().size() > vanilla.heading().size());
        assertTrue(large.rowHeight() > vanilla.rowHeight());
        assertTrue(large.headingHeight() > vanilla.headingHeight());
    }

    private static void turnLargeTooltipTextOn() {
        try (TestLuna luna = new TestLuna()) {
            luna.set(TooltipTextSize.LARGE_FIELD_ID, true);
            TooltipTextSize.reloadSettings();
        }
    }
}
