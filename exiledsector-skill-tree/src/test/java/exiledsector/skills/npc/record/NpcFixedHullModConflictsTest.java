package exiledsector.skills.npc.record;

import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.npc.build.NpcTreeRoots;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Set;

import static exiledsector.skills.TestTrees.node;
import static exiledsector.skills.TestTrees.small;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class NpcFixedHullModConflictsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private String treeTag;

    @BeforeEach
    void setUp() {
        SkillNode root = node("root_1", SkillTier.ROOT);
        SkillNode lead = small("lead_1", "root_1");
        SkillNode armor = node("armor_1", type("heavyarmor", SkillTier.NOTABLE).exclusiveHullModIds(List.of("heavyarmor")).build(), "lead_1");
        SkillNode beyondArmor = small("beyond_armor_1", "armor_1");
        SkillNode side = small("side_1", "lead_1");
        ShipSkillData shipData = NpcTreeRoots.rootedTree(root, 5);
        for (SkillNode allocated : List.of(lead, armor, beyondArmor, side)) {
            ShipTrees.allocate(shipData, allocated, 0);
        }
        treeTag = NpcTreeTag.encode(shipData, "line");
    }

    @Test
    void aNodeClashingWithAFixedHullModIsReleasedWithTheNodesBeyondIt() {
        String releasedTag = NpcFixedHullModConflicts.release(treeTag, Set.of("heavyarmor"));

        assertEquals(Set.of("root_1", "lead_1", "side_1"), NpcTreeTag.decode(releasedTag).getAllocatedNodeIds());
        assertEquals("line", NpcTreeTag.roleId(releasedTag));
    }

    @Test
    void aTreeWithoutClashesKeepsItsTag() {
        assertSame(treeTag, NpcFixedHullModConflicts.release(treeTag, Set.of("eccm")));
        assertSame(treeTag, NpcFixedHullModConflicts.release(treeTag, Set.of()));
    }
}
