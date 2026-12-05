package exiledsector.items.starchart;

import exiledsector.MockSector;
import exiledsector.i18n.StyledText;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarChartLinesTest {

    private MockSector mockSector;

    @BeforeEach
    void setUp() throws Exception {
        StarChartFixtures.registerShipped();
        mockSector = new MockSector();
    }

    @AfterEach
    void tearDown() {
        mockSector.close();
        StarChartFixtures.clear();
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
        assertEquals(1, count(chart.tooltipLines(), tierLine));
        assertEquals(1, count(chart.searchLines(), tierLine));
        assertEquals(chart.detailLines().size() + (chart.flavourLine() == null ? 0 : 1), chart.headerLines().size());
    }
}
