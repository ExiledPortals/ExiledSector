package exiledsector.ui.node;

import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.Industry;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Industries;
import com.fs.starfarer.api.loading.IndustrySpecAPI;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.LogisticsNodes;
import exiledsector.skills.shiptree.NodeGrants;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import lunalib.lunaRefit.BaseRefitButton;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SocketEditLogisticsTest {

    private static final String CARGO_CACHE = "cargo_cache";
    private static final String ARMOR_CACHE = "armor_cache";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SkillNode root;
    private SkillNode socket;
    private FleetMemberAPI member;
    private ShipSkillData shipData;
    private NodeAllocator allocator;

    @BeforeEach
    void setUp() {
        root = TestTrees.node("root_1", SkillTier.ROOT, "path_1");
        SkillNode path = TestTrees.node("path_1", SkillTier.SMALL, "root_1", "socket_1");
        socket = TestTrees.node("socket_1", SkillTier.SOCKET, "path_1");
        SkillNode cargoNotable = TestTrees.node("cargo_notable_1",
                TestTrees.registered(TestTrees.type("cargo_notable", SkillTier.NOTABLE).tags(List.of(LogisticsNodes.TAG)).build()));
        SkillNode armorNotable = TestTrees.node("armor_notable_1", SkillTier.NOTABLE);
        Map<String, List<String>> grantedNodesByItemId = Map.of(CARGO_CACHE, List.of(cargoNotable.getId()), ARMOR_CACHE, List.of(armorNotable.getId()));
        NodeGrants.install(new NodeGrants.GrantLookup() {
            @Override
            public List<String> grantedNodeIds(String socketedItemId) {
                return grantedNodesByItemId.getOrDefault(socketedItemId, List.of());
            }

            @Override
            public int revision() {
                return 0;
            }
        });
        member = TestMember.member("ship-1").hullSize(HullSize.CRUISER).build();
        shipData = ShipSkillDataManager.get(member.getId());
        StartingRoots.choose(shipData, root);
        ShipTrees.allocate(shipData, path, 1);
        ShipTrees.allocate(shipData, socket, 1);
        shipData.socketItem(socket.getId(), CARGO_CACHE);
        ShipTrees.allocateGranted(shipData, cargoNotable);
        allocator = new NodeAllocator(member, member.getVariant(), () -> root);
    }

    private void dockAtSpaceport() {
        IndustrySpecAPI spaceportSpec = mock(IndustrySpecAPI.class);
        when(spaceportSpec.hasTag(Industries.TAG_SPACEPORT)).thenReturn(true);
        Industry spaceport = mock(Industry.class);
        when(spaceport.getSpec()).thenReturn(spaceportSpec);
        MarketAPI market = mock(MarketAPI.class);
        when(market.getIndustries()).thenReturn(List.of(spaceport));
        SectorEntityToken station = mock(SectorEntityToken.class);
        when(station.getMarket()).thenReturn(market);
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        when(dialog.getInteractionTarget()).thenReturn(station);
        when(game.campaignUI().getCurrentInteractionDialog()).thenReturn(dialog);
    }

    @Test
    void awayFromASpaceportEmptyingOrSwappingASocketCannotReleaseAGrantedLogisticsNode() {
        assertNotNull(allocator.socketEditLogisticsRefusal(planned -> planned.unsocketItem(socket.getId())));
        assertNotNull(allocator.socketEditLogisticsRefusal(planned -> planned.socketItem(socket.getId(), ARMOR_CACHE)));
    }

    @Test
    void emptyingTheSocketAwayFromASpaceportKeepsItsItemAndTheLogisticsNode() {
        game.settings();
        TreeAllocationSession treeSession = new TreeAllocationSession(member, member.getVariant(), mock(BaseRefitButton.class), mock(NodeSearch.class));

        assertFalse(treeSession.sockets().emptySocket(socket));
        assertEquals(CARGO_CACHE, shipData.getSocketedItem(socket.getId()));
        assertTrue(shipData.isAllocated("cargo_notable_1"));
    }

    @Test
    void atASpaceportTheSocketCanBeEmptied() {
        dockAtSpaceport();

        assertNull(allocator.socketEditLogisticsRefusal(planned -> planned.unsocketItem(socket.getId())));
    }

    @Test
    void aSocketWhoseEditReleasesNoLogisticsNodeCanBeEditedAnywhere() {
        shipData.unsocketItem(socket.getId());
        ShipTrees.releaseUngrantedFreeNodes(shipData, SkillTree.topology(), root.getId());
        shipData.socketItem(socket.getId(), ARMOR_CACHE);

        assertNull(allocator.socketEditLogisticsRefusal(planned -> planned.unsocketItem(socket.getId())));
    }
}
