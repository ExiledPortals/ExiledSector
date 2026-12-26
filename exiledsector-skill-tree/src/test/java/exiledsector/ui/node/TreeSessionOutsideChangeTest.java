package exiledsector.ui.node;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.skills.shiptree.NodeGrants;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import lunalib.lunaRefit.BaseRefitButton;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class TreeSessionOutsideChangeTest {

    private static final String CACHE = "cache_1";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final Map<String, List<String>> grantedNodesByItemId = new HashMap<>();
    private SkillNode root;
    private SkillNode socket;
    private SkillNode grantedNotable;

    @BeforeEach
    void setUp() {
        game.settings();
        root = TestTrees.node("root_1", SkillTier.ROOT, "socket_1");
        socket = TestTrees.node("socket_1", SkillTier.SOCKET, "root_1");
        grantedNotable = TestTrees.node("granted_notable_1", SkillTier.NOTABLE);
        NodeGrants.install(new NodeGrants.GrantLookup() {
            @Override
            public List<String> grantedNodeIds(String socketedItemId) {
                return grantedNodesByItemId.getOrDefault(socketedItemId, List.of());
            }

            @Override
            public int revision() {
                return grantedNodesByItemId.hashCode();
            }
        });
    }

    @Test
    void aChangeMadeOutsideTheOpenTreeIsSettledAgainstTheViewsVariantAndRefreshesItOnce() {
        FleetMemberAPI member = TestMember.member("ship-1").hullSize(HullSize.CRUISER).build();
        ShipSkillData shipData = ShipSkillDataManager.get(member.getId());
        StartingRoots.choose(shipData, root);
        ShipTrees.allocate(shipData, socket, 1);
        shipData.socketItem(socket.getId(), CACHE);
        ShipVariantAPI refitVariant = TestVariant.of(HullSize.CRUISER);
        BaseRefitButton refitButton = mock(BaseRefitButton.class);
        TreeAllocationSession session = new TreeAllocationSession(member, refitVariant, refitButton, mock(NodeSearch.class));
        session.advance(0f);
        verify(refitButton, never()).refreshVariant();

        grantedNodesByItemId.put(CACHE, List.of(grantedNotable.getId()));
        shipData.markChanged();
        assertFalse(shipData.isAllocated(grantedNotable.getId()));
        session.advance(0f);
        session.advance(0f);

        assertTrue(shipData.isAllocated(grantedNotable.getId()));
        verify(refitButton, times(1)).refreshVariant();
    }
}
