package exiledsector.harness;

import exiledsector.skills.npc.record.NpcTreeTag;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcFleetStepTest {

    private static final String TREE = NpcTreeTag.PREFIX + "generated|40|root,a,b=opt,c,d|sockets:c=anchor_x|integrated:a,d|role:brawler";

    @Test
    void anUntrimmedTreeStaysAsItIs() {
        assertEquals(TREE, NpcFleetStep.trimmed(TREE, NpcFleetStep.NO_NODE_LIMIT, Set.of()));
    }

    @Test
    void aNodeLimitKeepsTheRootAndTheFirstNodesWithTheirSocketsAndIntegrations() {
        assertEquals(NpcTreeTag.PREFIX + "generated|40|root,a,b=opt|integrated:a|role:brawler", NpcFleetStep.trimmed(TREE, 2, Set.of()));
    }

    @Test
    void droppedNodesLeaveTheTreeWithEveryOtherNode() {
        assertEquals(NpcTreeTag.PREFIX + "generated|40|root,a,b=opt,d|integrated:a,d|role:brawler", NpcFleetStep.trimmed(TREE, NpcFleetStep.NO_NODE_LIMIT, Set.of("c")));
    }

    @Test
    void theRootIsNeverDropped() {
        assertEquals(NpcTreeTag.PREFIX + "generated|40|root|role:brawler", NpcFleetStep.trimmed(TREE, 0, Set.of("root")));
    }
}
