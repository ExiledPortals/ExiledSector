package exiledsector.charts.atlas;

import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AtlasRunNodeTest {

    @Test
    void aSavedRunNodeDecodesAndEncodesUnchanged() {
        String saved = "21474836473|pirates|CHART_FLEET_SIZE_PERCENT:15.0;CHART_EXTRA_FLEETS:2.0|relay_network,holdouts|holdouts=2;relay_network=a=b";
        AtlasRunNode node = new AtlasRunNode(21474836473L, "pirates",
                List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_FLEET_SIZE_PERCENT, 15f),
                        new ChartGenContext.AppliedEffect(ChartModifier.CHART_EXTRA_FLEETS, 2f)),
                List.of("relay_network", "holdouts"), Map.of("relay_network", "a=b", "holdouts", "2"));

        assertEquals(node, AtlasRunNode.decode(saved));
        assertEquals(saved, node.encode());
    }

    @Test
    void blankDuplicateAndValuelessSavedEntriesAreSkipped() {
        AtlasRunNode node = AtlasRunNode.decode("7||| relay_network,,relay_network, ,holdouts|a=;=b;c;d=1;;e=2");

        assertEquals(List.of(" relay_network", "relay_network", "holdouts"), node.anomalyIds());
        assertEquals(Map.of("d", "1", "e", "2"), node.anomalyData());
        assertEquals("", node.factionId());
        assertEquals("7|||relay_network,holdouts|", new AtlasRunNode(7L, null, null, List.of("relay_network", "holdouts")).encode());
        assertNull(AtlasRunNode.decode("7|pirates||"));
        assertNull(AtlasRunNode.decode("x|pirates|||"));
    }
}
