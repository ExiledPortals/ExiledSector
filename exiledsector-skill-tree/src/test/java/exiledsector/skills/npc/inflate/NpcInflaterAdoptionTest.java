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

    private static CampaignFleetAPI levelled(DefaultFleetInflater vanillaInflater) {
        CampaignFleetAPI fleet = fleetWithVanillaInflater(vanillaInflater);
        FleetMemberAPI member = fleet.getFleetData().getMembersListCopy().get(0);
        NpcTreeRecords.of(fleet.getMemoryWithoutUpdate()).put(member.getId(), "grown");
        return fleet;
    }

    private void locationWith(CampaignFleetAPI... fleets) {
        LocationAPI location = mock(LocationAPI.class);
        when(location.getFleets()).thenReturn(List.of(fleets));
        when(game.sector().getAllLocations()).thenReturn(List.of(location));
    }

    @Test
    void aFleetMarkedWhenAnOlderSaveFirstLoadedKeepsTheVanillaInflaterAndItsOldFits() {
        DefaultFleetInflater vanillaInflater = new DefaultFleetInflater(new DefaultFleetInflaterParams());
        CampaignFleetAPI levelledBeforeTheUpdate = levelled(vanillaInflater);
        NpcInflaterAdoption.keepVanillaInflater(levelledBeforeTheUpdate);

        NpcInflaterAdoption.adopt(levelledBeforeTheUpdate);

        assertSame(vanillaInflater, levelledBeforeTheUpdate.getInflater());
    }

    @Test
    void aFleetLevelledUnderThisVersionIsAdoptedWheneverAVanillaInflaterShowsUp() {
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        CampaignFleetAPI levelledNow = levelled(new DefaultFleetInflater(params));

        NpcInflaterAdoption.adopt(levelledNow);

        assertInstanceOf(NpcFleetInflater.class, levelledNow.getInflater());
        assertSame(params, ((NpcFleetInflater) levelledNow.getInflater()).getParams());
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
    void loadingAnOlderSaveMarksAndAuditsItsLevelledFleetsOnceWhileUnlevelledOnesAreAdoptedAndLeftToBeAudited() {
        DefaultFleetInflater levelledInflater = new DefaultFleetInflater(new DefaultFleetInflaterParams());
        CampaignFleetAPI levelled = levelled(levelledInflater);
        CampaignFleetAPI unlevelled = fleetWithVanillaInflater(new DefaultFleetInflater(new DefaultFleetInflaterParams()));
        locationWith(levelled, unlevelled);

        NpcFleetAudits.markOlderFleetsAudited(game.sector());
        NpcInflaterAdoption.adoptAll(game.sector());

        assertTrue(NpcInflaterAdoption.keepsItsLevelledBuilds(levelled));
        assertTrue(NpcFleetAudits.isAudited(levelled.getMemoryWithoutUpdate()));
        assertSame(levelledInflater, levelled.getInflater());
        assertFalse(NpcInflaterAdoption.keepsItsLevelledBuilds(unlevelled));
        assertFalse(NpcFleetAudits.isAudited(unlevelled.getMemoryWithoutUpdate()));
        assertInstanceOf(NpcFleetInflater.class, unlevelled.getInflater());
    }

    @Test
    void aSectorAuditedFromItsStartMarksNoFleetSoItsLevelledFleetsAreAdopted() {
        CampaignFleetAPI levelled = levelled(new DefaultFleetInflater(new DefaultFleetInflaterParams()));
        locationWith(levelled);
        NpcFleetAudits.markAuditedFromStart(game.sector());

        NpcFleetAudits.markOlderFleetsAudited(game.sector());
        NpcInflaterAdoption.adoptAll(game.sector());

        assertFalse(NpcInflaterAdoption.keepsItsLevelledBuilds(levelled));
        assertInstanceOf(NpcFleetInflater.class, levelled.getInflater());
    }
}
