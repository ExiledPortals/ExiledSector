package exiledsector.skills.shiptree;

import exiledsector.skills.allocation.SkillItemCost;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipSkillDataItemCostTest {

    private static final SkillItemCost LOBSTERS = new SkillItemCost("lobster", 50f);

    private SkillNode root;
    private SkillNode lobster;

    @BeforeEach
    void setUp() {
        root = TestTrees.node("root", SkillTier.ROOT);
        lobster = lobsterNode("lobster");
    }

    private static SkillNode lobsterNode(String id) {
        return TestTrees.node(id, type(id + "_type", SkillTier.SMALL).itemCost(LOBSTERS).build(), "root");
    }

    @Test
    void aRecordedChargeIsTakenExactlyOnce() {
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        ShipTrees.allocate(data, lobster, 3);
        ItemCostLedger.recordPaidItemCost(data, "lobster", LOBSTERS);

        ShipTrees.deallocate(data, lobster);

        assertEquals(LOBSTERS, ItemCostLedger.takePaidItemCost(data, "lobster"));
        assertNull(ItemCostLedger.takePaidItemCost(data, "lobster"));
    }

    @Test
    void reallocatingANodeForgetsAChargeNobodyTookWhenItWasReleased() {
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        ShipTrees.allocate(data, lobster, 3);
        ItemCostLedger.recordPaidItemCost(data, "lobster", LOBSTERS);
        ShipTrees.deallocate(data, lobster);

        ShipTrees.allocate(data, lobster, 3);

        assertNull(ItemCostLedger.paidItemCost(data, "lobster"));
    }

    @Test
    void aReplacedNodeKeepsItsCharge() {
        lobsterNode("lobster_v2");
        ShipSkillData data = new ShipSkillData();
        StartingRoots.choose(data, root);
        ShipTrees.allocate(data, lobster, 3);
        ItemCostLedger.recordPaidItemCost(data, "lobster", LOBSTERS);

        assertTrue(ShipTreeRenames.replaceNode(data, "lobster", "lobster_v2"));

        assertNull(ItemCostLedger.paidItemCost(data, "lobster"));
        assertEquals(LOBSTERS, ItemCostLedger.paidItemCost(data, "lobster_v2"));
    }
}
