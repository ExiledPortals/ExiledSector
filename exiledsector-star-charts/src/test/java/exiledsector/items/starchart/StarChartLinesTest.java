package exiledsector.items.starchart;

import exiledsector.i18n.StyledText;
import exiledsector.testkit.TestGame;
import exiledsector.items.TestItems;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarChartLinesTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        StarChartFixtures.registerShipped();
    }

    private static long count(List<StyledText> lines, String plain) {
        return lines.stream().filter(line -> line.plain().equals(plain)).count();
    }

    @Test
    void theTierLineLeadsTheHeaderAndIsShownOnlyOnce() {
        StarChart chart = StarChartFixtures.chart(StarChartFixtures.TEST_FIXED, 1L, 4);
        String tierLine = chart.detailLines().get(0).plain();

        assertTrue(tierLine.startsWith("Tier 4"), tierLine);
        assertEquals(tierLine, chart.headerLines().get(0).plain());
        assertEquals(1, count(chart.headerLines(), tierLine));
        assertEquals(1, count(TestItems.tooltipLines(chart), tierLine));
        assertEquals(1, count(chart.searchLines(), tierLine));
        assertEquals(chart.detailLines().size() + (chart.flavourLine() == null ? 0 : 1), chart.headerLines().size());
    }
}
