package exiledsector.ui.atlas.tree;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtlasTreeSearchTest {

    private static AtlasTreeSearch searchOver() {
        AtlasTreeSearch search = new AtlasTreeSearch();
        search.index(List.of(
                new AtlasTreeSearch.Entry("breach_1", List.of("spatial_breach"), List.of("Breach Chance", "More Spatial Breaches")),
                new AtlasTreeSearch.Entry("debris_1", List.of("anomalous_debris"), List.of("Debris Chance", "Salvage from wrecks")),
                new AtlasTreeSearch.Entry("hybrid_1", List.of("spatial_breach", "anomalous_debris"), List.of("Rude Awakening")),
                new AtlasTreeSearch.Entry("travel_1", List.of(), List.of("Boss Star Charts", "loot"))));
        return search;
    }

    @Test
    void aCatalystAloneHighlightsEveryNodeOfItsAnomaly() {
        AtlasTreeSearch search = searchOver();

        search.focusAnomalies(Set.of("spatial_breach"));
        assertTrue(search.matches("breach_1"));
        assertTrue(search.matches("hybrid_1"));
        assertFalse(search.matches("debris_1"));
        assertFalse(search.matches("travel_1"));
    }

    @Test
    void aCatalystAndAQueryHighlightOnlyTheAnomalysNodesMatchingTheQueryUntilTheCatalystLeaves() {
        AtlasTreeSearch search = searchOver();
        search.setQuery("chance");

        search.focusAnomalies(Set.of("spatial_breach"));
        assertTrue(search.matches("breach_1"));
        assertFalse(search.matches("hybrid_1"));
        assertFalse(search.matches("debris_1"));

        search.focusAnomalies(Set.of());
        assertTrue(search.matches("breach_1"));
        assertTrue(search.matches("debris_1"));
    }

    @Test
    void hoveringTheSameCatalystAgainKeepsTheJumpPosition() {
        AtlasTreeSearch search = searchOver();

        search.focusAnomalies(Set.of("spatial_breach"));
        assertEquals("breach_1", search.nextMatch());
        search.focusAnomalies(Set.of("spatial_breach"));
        assertEquals("hybrid_1", search.nextMatch());
        assertEquals("breach_1", search.nextMatch());
    }

    @Test
    void aCrossPollinatedNodeLightsUpForEitherOfItsCatalysts() {
        AtlasTreeSearch search = searchOver();

        search.focusAnomalies(Set.of("anomalous_debris"));
        assertTrue(search.matches("hybrid_1"));
        search.focusAnomalies(Set.of("spatial_breach"));
        assertTrue(search.matches("hybrid_1"));
    }
}
