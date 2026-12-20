package exiledsector.ui;

import exiledsector.items.Item;
import exiledsector.items.anchor.WormholeAnchor;
import exiledsector.items.hull.SectionItem;
import exiledsector.items.subroutine.Subroutine;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import org.junit.jupiter.api.Test;

import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

class SocketPlacementFocusTest {

    private final SkillNode modularHullSocket = TestTrees.unregistered("socket_1", TestTrees.type("socket_type", SkillTier.SOCKET).build());
    private final SkillNode stableLocation = TestTrees.unregistered("stable_1", TestTrees.type("stable_type", SkillTier.STABLE_LOCATION).build());
    private final SkillNode notable = TestTrees.unregistered("notable_1", TestTrees.type("notable_type", SkillTier.NOTABLE).build());
    private final SkillNode small = TestTrees.unregistered("small_1", TestTrees.type("small_type", SkillTier.SMALL).build());

    @Test
    void placingAnAnchorHighlightsOnlyStableLocations() {
        Predicate<SkillNode> highlighted = SocketPlacement.socketsHolding(mock(WormholeAnchor.class, CALLS_REAL_METHODS));

        assertTrue(highlighted.test(stableLocation));
        assertFalse(highlighted.test(modularHullSocket));
        assertFalse(highlighted.test(notable));
        assertFalse(highlighted.test(small));
    }

    @Test
    void placingASubroutineOrHullItemHighlightsOnlyModularHullSockets() {
        for (Item item : new Item[]{mock(Subroutine.class, CALLS_REAL_METHODS), mock(SectionItem.class, CALLS_REAL_METHODS)}) {
            Predicate<SkillNode> highlighted = SocketPlacement.socketsHolding(item);

            assertTrue(highlighted.test(modularHullSocket));
            assertFalse(highlighted.test(stableLocation));
            assertFalse(highlighted.test(notable));
            assertFalse(highlighted.test(small));
        }
    }
}
