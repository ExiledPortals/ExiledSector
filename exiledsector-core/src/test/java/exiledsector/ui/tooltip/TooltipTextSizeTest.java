package exiledsector.ui.tooltip;

import exiledsector.items.ItemTooltip;
import exiledsector.testkit.TestLuna;
import exiledsector.ui.SkillTreePanelStyle;
import exiledsector.ui.UiFonts;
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
    void largeTooltipTextGrowsTheFontsAndWidths() {
        TooltipText vanilla = SkillTreePanelStyle.tooltipText();
        float vanillaItemWidth = ItemTooltip.width();
        turnLargeTooltipTextOn();
        TooltipText large = SkillTreePanelStyle.tooltipText();

        assertTrue(large.title().size() > vanilla.title().size());
        assertTrue(large.body().size() > vanilla.body().size());
        assertTrue(large.flavour().size() > vanilla.flavour().size());
        assertTrue(large.maxTextWidth() > vanilla.maxTextWidth());
        assertTrue(ItemTooltip.width() > vanillaItemWidth);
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
