package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcFleetAuditsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static CampaignFleetAPI fleetWith(FleetMemberAPI... members) {
        return TestFleet.of(members);
    }

    private static FleetMemberAPI member(String memberId) {
        return TestMember.member(memberId).variant(TestVariant.create()).build();
    }

    private void sectorWith(CampaignFleetAPI... fleets) {
        LocationAPI location = mock(LocationAPI.class);
        when(location.getFleets()).thenReturn(List.of(fleets));
        List<LocationAPI> locations = List.of(location);
        when(game.sector().getAllLocations()).thenReturn(locations);
    }

    @Test
    void aStoredRepairAndItsSlotSwapsAreReadBackForItsShipOnly() {
        FleetMemberAPI repaired = member("repaired");
        FleetMemberAPI untouched = member("untouched");
        MemoryAPI fleetMemory = fleetWith(repaired, untouched).getMemoryWithoutUpdate();
        NpcAuditRepair repair = NpcAuditRepair.weapons("repaired", NpcRangeBandCheck.ID).withSwaps(Map.of("WS1", "heavymauler"));

        NpcFleetAudits.storeRepair(fleetMemory, repair);

        assertEquals(repair, NpcFleetAudits.repairOf(fleetMemory, repaired));
        assertEquals(Map.of("WS1", "heavymauler"), NpcFleetAudits.swapsOf(fleetMemory, repaired));
        assertNull(NpcFleetAudits.repairOf(fleetMemory, untouched));
        assertEquals(Map.of(), NpcFleetAudits.swapsOf(fleetMemory, untouched));
        assertEquals(Map.of("repaired", repair.encode()), fleetMemory.get(NpcFleetAudits.MEMORY_KEY));
    }

    @Test
    void aFleetInTheMiddleOfItsAuditIsNotAuditedUntilItFinishes() {
        MemoryAPI fleetMemory = fleetWith(member("a")).getMemoryWithoutUpdate();
        NpcAuditProgress started = NpcAuditProgress.START.started(new NpcAuditProgress.Trial("a", NpcPointDefenseCheck.ID, 1.5f,
                List.of(NpcDamageCoverageCheck.ID, NpcRangeBandCheck.ID), NpcShipJobs.LINE, "brawler"));

        NpcFleetAudits.storeProgress(fleetMemory, started);

        assertFalse(NpcFleetAudits.isAudited(fleetMemory));
        assertEquals(started, NpcFleetAudits.progressOf(fleetMemory));
        NpcFleetAudits.finish(fleetMemory);
        assertTrue(NpcFleetAudits.isAudited(fleetMemory));
        assertNull(NpcFleetAudits.progressOf(fleetMemory));
    }

    @Test
    void aTrialKeepsItsSwappedSlotsMountCountAndOtherFilledSlotsAcrossASave() {
        MemoryAPI fleetMemory = fleetWith(member("a")).getMemoryWithoutUpdate();
        NpcAuditProgress started = NpcAuditProgress.START.started(new NpcAuditProgress.Trial("a", NpcRangeBandCheck.ID, 0.5f,
                List.of(NpcPointDefenseCheck.ID), NpcShipJobs.LINE, "brawler", List.of("WS0001", "WS0003"), 2, List.of("WS0002", "MS0001/WS0001")));
        NpcAuditProgress roleStarted = NpcAuditProgress.START.started(new NpcAuditProgress.Trial("a", NpcElitePlanRoleCheck.ID, 0.5f,
                List.of(), NpcShipJobs.LINE, "brawler", List.of(), 0));

        NpcFleetAudits.storeProgress(fleetMemory, started);
        assertEquals(started, NpcFleetAudits.progressOf(fleetMemory));
        NpcFleetAudits.storeProgress(fleetMemory, roleStarted);
        assertEquals(roleStarted, NpcFleetAudits.progressOf(fleetMemory));
    }

    @Test
    void forgettingAnUndoneRepairLeavesTheOthers() {
        MemoryAPI fleetMemory = fleetWith(member("a"), member("b")).getMemoryWithoutUpdate();
        NpcFleetAudits.storeRepair(fleetMemory, NpcAuditRepair.job("a", NpcShipJobs.ESCORT));
        NpcFleetAudits.storeRepair(fleetMemory, NpcAuditRepair.role("b", "artillery"));

        NpcFleetAudits.forgetRepair(fleetMemory, "a");

        assertEquals(List.of(NpcAuditRepair.role("b", "artillery")), NpcFleetAudits.repairsOf(fleetMemory));
    }

    @Test
    void anOlderSavesInflatedOrLevelledFleetsReadAsAuditedSoTheyKeepTheShipsThePlayerMayHaveMet() {
        CampaignFleetAPI levelled = fleetWith(member("a"), member("b"));
        NpcTreeRecords.of(levelled.getMemoryWithoutUpdate()).put("a", "record");
        CampaignFleetAPI inflated = fleetWith(member("c"), member("d"));
        when(inflated.isInflated()).thenReturn(true);
        CampaignFleetAPI unfitted = fleetWith(member("e"), member("f"));
        sectorWith(levelled, inflated, unfitted);

        NpcFleetAudits.markOlderFleetsAudited(game.sector());

        assertTrue(NpcFleetAudits.isAudited(levelled.getMemoryWithoutUpdate()));
        assertTrue(NpcFleetAudits.isAudited(inflated.getMemoryWithoutUpdate()));
        assertEquals(List.of(), NpcFleetAudits.repairsOf(inflated.getMemoryWithoutUpdate()));
        assertFalse(NpcFleetAudits.isAudited(unfitted.getMemoryWithoutUpdate()));
        assertTrue(game.memory().getBoolean(NpcFleetAudits.AUDITED_SECTOR_MEMORY_KEY));
    }

    @Test
    void aSectorAuditedFromItsStartMarksNothingOnLoad() {
        NpcFleetAudits.markAuditedFromStart(game.sector());
        CampaignFleetAPI inflated = fleetWith(member("a"), member("b"));
        when(inflated.isInflated()).thenReturn(true);
        sectorWith(inflated);

        NpcFleetAudits.markOlderFleetsAudited(game.sector());

        assertFalse(NpcFleetAudits.isAudited(inflated.getMemoryWithoutUpdate()));
    }
}
