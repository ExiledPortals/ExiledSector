package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import exiledsector.skills.npc.audit.NpcFleetAudits;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcInflaterAdoptionTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static CampaignFleetAPI fleetWithVanillaInflater(DefaultFleetInflater vanillaInflater) {
        CampaignFleetAPI fleet = TestFleet.of(TestMember.create());
        TestFleet.inflatesThrough(fleet, vanillaInflater);
        return fleet;
    }

    private static CampaignFleetAPI levelledBeforeTheUpdate(DefaultFleetInflater vanillaInflater) {
        CampaignFleetAPI fleet = fleetWithVanillaInflater(vanillaInflater);
        FleetMemberAPI member = fleet.getFleetData().getMembersListCopy().get(0);
        NpcTreeRecords.of(fleet.getMemoryWithoutUpdate()).put(member.getId(), "grown");
        return fleet;
    }

    @Test
    void aFleetLevelledBeforeTheUpdateKeepsTheVanillaInflaterAndItsOldFits() {
        DefaultFleetInflater vanillaInflater = new DefaultFleetInflater(new DefaultFleetInflaterParams());
        CampaignFleetAPI levelled = levelledBeforeTheUpdate(vanillaInflater);

        NpcInflaterAdoption.adopt(levelled);

        assertSame(vanillaInflater, levelled.getInflater());
    }

    @Test
    void aFleetNotYetLevelledIsAdoptedWithItsOwnParams() {
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        CampaignFleetAPI unlevelled = fleetWithVanillaInflater(new DefaultFleetInflater(params));

        NpcInflaterAdoption.adopt(unlevelled);

        assertInstanceOf(NpcFleetInflater.class, unlevelled.getInflater());
        assertSame(params, ((NpcFleetInflater) unlevelled.getInflater()).getParams());
    }

    @Test
    void onLoadALevelledFleetIsAuditedAndKeepsItsInflaterWhileAnUnlevelledOneIsAdoptedAndLeftToBeAudited() {
        DefaultFleetInflater levelledInflater = new DefaultFleetInflater(new DefaultFleetInflaterParams());
        CampaignFleetAPI levelled = levelledBeforeTheUpdate(levelledInflater);
        CampaignFleetAPI unlevelled = fleetWithVanillaInflater(new DefaultFleetInflater(new DefaultFleetInflaterParams()));
        LocationAPI location = mock(LocationAPI.class);
        when(location.getFleets()).thenReturn(List.of(levelled, unlevelled));
        when(game.sector().getAllLocations()).thenReturn(List.of(location));

        NpcFleetAudits.markOlderFleetsAudited(game.sector());
        NpcInflaterAdoption.adoptAll(game.sector());

        assertTrue(NpcFleetAudits.isAudited(levelled.getMemoryWithoutUpdate()));
        assertSame(levelledInflater, levelled.getInflater());
        assertFalse(NpcFleetAudits.isAudited(unlevelled.getMemoryWithoutUpdate()));
        assertInstanceOf(NpcFleetInflater.class, unlevelled.getInflater());
    }
}
