package exiledsector.ui.node;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.skills.shiptree.AnchorLinks;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import lunalib.lunaRefit.BaseRefitButton;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class AnchorExitClickTest {

    private static final String ANCHOR = "anchor_1";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SkillNode root;
    private SkillNode path;
    private SkillNode stableLocation;
    private SkillNode exit;
    private SkillNode volumeSmall;
    private SkillNode volumeNotable;

    @BeforeEach
    void setUp() {
        game.settings();
        root = TestTrees.node("root_1", SkillTier.ROOT, "path_1");
        path = TestTrees.node("path_1", SkillTier.SMALL, "root_1", "stable_1");
        stableLocation = TestTrees.node("stable_1", SkillTier.STABLE_LOCATION, "path_1");
        exit = TestTrees.node("exit_1", SkillTier.WORMHOLE_EXIT, "vol_a");
        volumeSmall = TestTrees.node("vol_a", SkillTier.SMALL, "exit_1", "vol_b");
        volumeNotable = TestTrees.node("vol_b", SkillTier.NOTABLE, "vol_a");
        AnchorLinks.install(new AnchorLinks.ExitLookup() {
            @Override
            public String exitNodeId(String socketedItemId) {
                return ANCHOR.equals(socketedItemId) ? exit.getId() : null;
            }

            @Override
            public boolean canOpen(String socketedItemId) {
                return true;
            }

            @Override
            public int revision() {
                return 0;
            }
        });
    }

    private FleetMemberAPI shipWithOpenVolume(String memberId) {
        FleetMemberAPI member = TestMember.member(memberId).hullSize(HullSize.CRUISER).build();
        ShipSkillData shipData = ShipSkillDataManager.get(member.getId());
        StartingRoots.choose(shipData, root);
        ShipTrees.allocate(shipData, path, 1);
        ShipTrees.allocate(shipData, stableLocation, 1);
        shipData.socketItem(stableLocation.getId(), ANCHOR);
        ShipTrees.openAnchorWormholes(shipData, 100);
        ShipTrees.allocate(shipData, volumeSmall, 1);
        ShipTrees.allocate(shipData, volumeNotable, 1);
        return member;
    }

    private static TreeAllocationSession sessionFor(FleetMemberAPI member) {
        return new TreeAllocationSession(member, member.getVariant(), mock(BaseRefitButton.class), mock(NodeSearch.class));
    }

    @Test
    void clickingAnAnchorExitEmptiesItsStableLocationAsTheSocketEditorWould() {
        FleetMemberAPI clickedShip = shipWithOpenVolume("clicked");
        FleetMemberAPI emptiedShip = shipWithOpenVolume("emptied");
        TreeAllocationSession clickedSession = sessionFor(clickedShip);
        TreeAllocationSession emptiedSession = sessionFor(emptiedShip);

        clickedSession.clickNode(exit, false);
        String clickWarning = clickedSession.releaseWarning(exit);
        emptiedSession.sockets().emptySocket(stableLocation);
        String emptyWarning = emptiedSession.releaseWarning(stableLocation);
        ShipSkillData clicked = ShipSkillDataManager.get(clickedShip.getId());
        assertNotNull(clickWarning);
        assertEquals(emptyWarning, clickWarning);
        assertTrue(clicked.isAllocated(volumeNotable.getId()));

        clickedSession.clickNode(exit, false);
        emptiedSession.sockets().emptySocket(stableLocation);

        ShipSkillData emptied = ShipSkillDataManager.get(emptiedShip.getId());
        assertEquals(emptied.getAllocatedNodeIds(), clicked.getAllocatedNodeIds());
        assertEquals(emptied.getSocketedItems(), clicked.getSocketedItems());
        assertEquals(Set.of(root.getId(), path.getId(), stableLocation.getId()), Set.copyOf(clicked.getAllocatedNodeIds()));
        assertNull(clicked.getSocketedItem(stableLocation.getId()));
        assertFalse(clicked.isAllocated(exit.getId()));
    }

    @Test
    void respeccingAnAnchorExitEmptiesItsStableLocationInsteadOfReopeningTheExit() {
        FleetMemberAPI member = shipWithOpenVolume("respecced");
        TreeAllocationSession session = sessionFor(member);

        session.respec(exit);
        session.respec(exit);

        ShipSkillData respecced = ShipSkillDataManager.get(member.getId());
        assertEquals(Set.of(root.getId(), path.getId(), stableLocation.getId()), Set.copyOf(respecced.getAllocatedNodeIds()));
        assertNull(respecced.getSocketedItem(stableLocation.getId()));
    }
}
