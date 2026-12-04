package exiledsector.ui.node;

import exiledsector.skills.SkillTier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NodeMetricsTest {

    @Test
    void aNodesFootprintScalesWithItsTierAndTheZoom() {
        assertEquals(NodeMetrics.NODE_SIZE, NodeMetrics.footprintSize(SkillTier.SMALL, 1f));
        assertEquals(NodeMetrics.NODE_SIZE * 0.5f * 2.5f, NodeMetrics.footprintSize(SkillTier.ROOT, 0.5f));
    }
}
