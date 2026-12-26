package exiledsector.skills.npc.ship;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcFreedOpTest {

    @Test
    void theTreeBuysPaidNodesOnlyWithItsShareOfTheOpItsConvertedHullModsFreed() {
        NpcFreedOp freedOp = new NpcFreedOp(3, Map.of("heavyarmor", 10), 60);

        assertEquals(0, freedOp.paidNodesWith(0));
        assertEquals(2, freedOp.paidNodesWith(10));
    }
}
