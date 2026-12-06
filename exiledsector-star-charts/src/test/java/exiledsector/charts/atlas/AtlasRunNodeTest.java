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

    @Test
    void aRunNodeKeepsItsAnomalyData() {
        AtlasRunNode node = new AtlasRunNode(9L, "hegemony", List.of(), List.of("faction_skirmish", "spatial_breach"))
                .withAnomalyData("faction_skirmish", "attacker,tritachyon").withAnomalyData("spatial_breach", "x");
        AtlasRunNode decoded = AtlasRunNode.decode(node.encode());

        assertEquals(node, decoded);
        assertEquals(List.of("faction_skirmish", "spatial_breach"), decoded.anomalyIds());
        assertEquals("attacker,tritachyon", decoded.anomalyData("faction_skirmish"));
        assertEquals("attacker,tritachyon", ChartGenContext.none().withAtlasNode(decoded).withAnomalies(List.of("black_hole")).anomalyData("faction_skirmish"));
        assertNull(decoded.anomalyData("black_hole"));
        assertNull(node.withAnomalyData("spatial_breach", null).anomalyData("spatial_breach"));
    }

    @Test
    void aRunNodeKeepsItsExtraEffects() {
        AtlasRunNode node = new AtlasRunNode(9L, "hegemony", List.of(), List.of("faction_skirmish"))
                .withAnomalyData("faction_skirmish", "attacker,tritachyon")
                .withExtraEffects(List.of(new ChartGenContext.AppliedEffect(ChartModifier.CHART_QUANTITY_PERCENT, 50f)));
        AtlasRunNode decoded = AtlasRunNode.decode(node.encode());

        assertEquals(node, decoded);
        assertEquals(50f, decoded.effects().get(0).value());
        assertEquals("attacker,tritachyon", decoded.anomalyData("faction_skirmish"));
    }
}
