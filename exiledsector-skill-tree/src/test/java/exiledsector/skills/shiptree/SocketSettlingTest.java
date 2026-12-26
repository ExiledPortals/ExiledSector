package exiledsector.skills.shiptree;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.ShipFactsFixture;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SocketSettlingTest {

    private static final String ANCHOR = "anchor_1";
    private static final String CACHE = "cache_1";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SkillNode root;
    private SkillNode socket;
    private SkillNode stableLocation;
    private SkillNode exit;
    private SkillNode grantedNotable;

    @BeforeEach
    void setUp() {
        game.settings();
        root = TestTrees.node("root_1", SkillTier.ROOT, "socket_1", "stable_1");
        socket = TestTrees.node("socket_1", SkillTier.SOCKET, "root_1");
        stableLocation = TestTrees.node("stable_1", SkillTier.STABLE_LOCATION, "root_1");
        exit = TestTrees.node("exit_1", SkillTier.WORMHOLE_EXIT);
        grantedNotable = TestTrees.node("granted_notable_1", SkillTier.NOTABLE);
        NodeGrants.install(new NodeGrants.GrantLookup() {
            @Override
            public List<String> grantedNodeIds(String socketedItemId) {
                return CACHE.equals(socketedItemId) ? List.of(grantedNotable.getId()) : List.of();
            }

            @Override
            public int revision() {
                return 0;
            }
        });
        AnchorLinks.install(new AnchorLinks.ExitLookup() {
            @Override
            public String exitNodeId(String socketedItemId) {
                return ANCHOR.equals(socketedItemId) ? exit.getId() : null;
            }

            @Override
            public boolean canOpen(String socketedItemId) {
                return ANCHOR.equals(socketedItemId);
            }

            @Override
            public int revision() {
                return 0;
            }
        });
    }

    @Test
    void settlingOpensTheAnchorsExitAndGrantsTheSocketedItemsNodeOnce() {
        ShipSkillData shipData = new ShipSkillData();
        StartingRoots.choose(shipData, root);
        ShipTrees.allocate(shipData, socket, 1);
        ShipTrees.allocate(shipData, stableLocation, 1);
        shipData.socketItem(socket.getId(), CACHE);
        shipData.socketItem(stableLocation.getId(), ANCHOR);
        ShipFacts cruiser = ShipFactsFixture.of(HullSize.CRUISER, ShieldType.FRONT).build();

        assertTrue(SocketSettling.settle(shipData, TestVariant.of(HullSize.CRUISER), cruiser, root.getId()));

        assertTrue(shipData.isAllocated(exit.getId()));
        assertTrue(shipData.isAllocated(grantedNotable.getId()));
        assertTrue(shipData.isGrantFree(grantedNotable.getId()));
        assertFalse(SocketSettling.settle(shipData, TestVariant.of(HullSize.CRUISER), cruiser, root.getId()));
    }
}
