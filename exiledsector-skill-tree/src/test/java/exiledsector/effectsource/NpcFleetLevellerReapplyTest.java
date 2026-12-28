package exiledsector.effectsource;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.SkillNode;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.level.NpcFleetRules;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcFleetLevellerReapplyTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void reapplyingALevelledShipWithoutCapTagsTagsItWithoutRollingADoctrine() {
        SkillNode root = TestTrees.root("root_1", "Root");
        String treeTag = NpcTreeTag.encode(TestTrees.allocated(root, TestTrees.small("plain_node", "root_1")), null);
        FleetMemberAPI untaggedShip = TestMember.member("untagged").hullSize(HullSize.CRUISER).build();
        CampaignFleetAPI fleet = TestFleet.fleet().faction("hegemony").members(untaggedShip).build();
        LocationAPI location = mock(LocationAPI.class);
        when(fleet.getContainingLocation()).thenReturn(location);
        NpcTreeRecords.of(fleet.getMemoryWithoutUpdate()).put(untaggedShip.getId(), treeTag);

        NpcFleetLeveller.applyGrownTrees(fleet);

        assertTrue(NpcFleetRules.isTagged(untaggedShip.getVariant()));
        assertFalse(fleet.getMemoryWithoutUpdate().contains(NpcFleetLeveller.DOCTRINE_MEMORY_KEY));
    }
    @Test
    void reapplyingAnAlreadyLevelledFleetRollsNoDoctrine() {
        SkillNode root = TestTrees.root("root_1", "Root");
        String treeTag = NpcTreeTag.encode(TestTrees.allocated(root, TestTrees.small("plain_node", "root_1")), null);
        FleetMemberAPI levelledShip = TestMember.member("levelled").hullSize(HullSize.CRUISER).build();
        NpcFleetRules.tag(levelledShip.getVariant(), null, 0f);
        CampaignFleetAPI fleet = TestFleet.fleet().faction("hegemony").members(levelledShip).build();
        LocationAPI location = mock(LocationAPI.class);
        when(fleet.getContainingLocation()).thenReturn(location);
        NpcTreeRecords.of(fleet.getMemoryWithoutUpdate()).put(levelledShip.getId(), treeTag);

        NpcFleetLeveller.applyGrownTrees(fleet);

        assertTrue(NpcTreeRecords.isLevelled(NpcTreeRecords.peek(fleet.getMemoryWithoutUpdate()).get(levelledShip.getId())));
        assertFalse(fleet.getMemoryWithoutUpdate().contains(NpcFleetLeveller.DOCTRINE_MEMORY_KEY));
    }
}
