package exiledsector.ui.inspect;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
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

class ShipTreeLookupTest {

    private static final String NPC_TAG = "exiledSector_npcTree|bulwark|2|root_1,a_1";

    @RegisterExtension
    final TestGame game = new TestGame();

    private Map<String, Object> persistentData;

    @BeforeEach
    void setUp() {
        TestTrees.root("root_1", "Root");
        TestTrees.node("a_1", TestTrees.type("a", "A", SkillTier.SMALL).tags(List.of("ballistic")).build(), "root_1");
        persistentData = game.persistentData();
    }

    private static FleetMemberAPI member(String id, boolean playerFleet, String... tags) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        when(fleet.isPlayerFleet()).thenReturn(playerFleet);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleetData.getFleet()).thenReturn(fleet);
        return TestMember.member(id).variantTags(tags).fleetData(fleetData).build();
    }

    @Test
    void aLevelledNpcShowsItsTaggedTreeAndABuildLabelFromItsMainThemes() {
        ShipTreeLookup.ShipTree tree = ShipTreeLookup.find(member("npc", false, NPC_TAG));

        assertNotNull(tree);
        assertEquals(List.of("ballistic"), tree.buildThemes());
        assertEquals(List.of("root_1", "a_1"), List.copyOf(tree.skillData().getAllocatedNodeIds()));
        assertTrue(persistentData.isEmpty());
    }

    @Test
    void anUnlevelledNpcHasNothingToShowAndLeavesTheSaveUntouched() {
        assertNull(ShipTreeLookup.find(member("npc", false)));
        assertTrue(persistentData.isEmpty());
    }

    @Test
    void aPlayerShipShowsItsSavedTreeOnceItHasOne() {
        FleetMemberAPI ship = member("mine", true);
        assertNull(ShipTreeLookup.find(ship));
        assertNull(ShipSkillDataManager.find("mine"));

        ShipSkillDataManager.get("mine").incrementLevel();
        ShipTreeLookup.ShipTree tree = ShipTreeLookup.find(ship);

        assertNotNull(tree);
        assertTrue(tree.buildThemes().isEmpty());
        assertEquals(1, tree.skillData().getLevel());
    }

    @Test
    void onlyNpcTaggedShipsCountAsLevelledNpcs() {
        assertTrue(ShipTreeLookup.isLevelledNpc(member("npc", false, NPC_TAG)));
        assertFalse(ShipTreeLookup.isLevelledNpc(member("npc", false)));
        assertFalse(ShipTreeLookup.isLevelledNpc(null));
    }
}
