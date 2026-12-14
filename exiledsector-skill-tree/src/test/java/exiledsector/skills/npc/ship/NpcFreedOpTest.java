package exiledsector.skills.npc.ship;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcFreedOpTest {

    @Test
    void theTreeBuysPaidNodesWithItsShareOfTheSpareAndConvertedOp() {
        NpcFreedOp freedOp = new NpcFreedOp(2, Map.of("heavyarmor", 10), Map.of(), 60, 20);

        assertEquals(6, freedOp.paidNodesWith(0));
        assertEquals(9, freedOp.paidNodesWith(10));
    }

    @Test
    void aShipWithoutSpareOpBuysPaidNodesOnlyWithItsConvertedHullMods() {
        NpcFreedOp freedOp = new NpcFreedOp(3, Map.of("heavyarmor", 10), 60);

        assertEquals(0, freedOp.paidNodesWith(0));
        assertEquals(2, freedOp.paidNodesWith(10));
    }
}
