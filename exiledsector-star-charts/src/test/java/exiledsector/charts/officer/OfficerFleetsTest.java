package exiledsector.charts.officer;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.content.FakeChartContentEngine;
import exiledsector.charts.effect.ChartFleetDifficulty;
import exiledsector.charts.loot.ChartFleetLedger;
import exiledsector.charts.officer.scar.ScarMemory;
import exiledsector.charts.officer.scar.Scars;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestPerson;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OfficerFleetsTest {

    private static FleetMemberAPI member(String memberId) {
        return TestMember.member(memberId).build();
    }

    private static MemoryAPI fleetMemory(String flagshipId, String treeSeed) {
        MemoryAPI memory = mock(MemoryAPI.class);
        when(memory.getString(OfficerFleets.FLAGSHIP_MEMORY_KEY)).thenReturn(flagshipId);
        when(memory.getString(OfficerFleets.TREE_SEED_MEMORY_KEY)).thenReturn(treeSeed);
        return memory;
    }

    @Test
    void aRunNodeNamesItsOfficerByRecordId() {
        assertEquals(12, OfficerFleets.recordIdOfRunData("12"));
        assertNull(OfficerFleets.recordIdOfRunData(null));
        assertNull(OfficerFleets.recordIdOfRunData("officer twelve"));
    }

    @Test
    void foughtFleetsNameTheirOfficersInOrder() {
        CampaignFleetAPI firstOfficerFleet = TestFleet.fleet().build();
        firstOfficerFleet.getMemoryWithoutUpdate().set(OfficerFleets.RECORD_MEMORY_KEY, 4);
        CampaignFleetAPI plainFleet = TestFleet.fleet().build();
        CampaignFleetAPI secondOfficerFleet = TestFleet.fleet().build();
        secondOfficerFleet.getMemoryWithoutUpdate().set(OfficerFleets.RECORD_MEMORY_KEY, 2);

        assertEquals(List.of(4, 2), OfficerFleets.recordIdsIn(List.of(firstOfficerFleet, plainFleet, secondOfficerFleet)));
        assertTrue(OfficerFleets.recordIdsIn(null).isEmpty());
    }

    @Test
    void onlyTheOfficersFlagshipGetsTheOfficersTreeSeed() {
        MemoryAPI memory = fleetMemory("flagship-1", "abc123");

        assertEquals(OfficerFleets.TREE_SEED_PREFIX + "abc123", OfficerFleets.flagshipTreeSeed(memory, member("flagship-1")));
        assertNull(OfficerFleets.flagshipTreeSeed(memory, member("escort-2")));
    }

    @Test
    void aFleetWithoutAnOfficerFlagshipGivesNoTreeSeed() {
        assertNull(OfficerFleets.flagshipTreeSeed(fleetMemory(null, null), member("flagship-1")));
        assertNull(OfficerFleets.flagshipTreeSeed(fleetMemory("flagship-1", null), member("flagship-1")));
        assertNull(OfficerFleets.flagshipTreeSeed(null, member("flagship-1")));
        assertNull(OfficerFleets.flagshipTreeSeed(fleetMemory("flagship-1", "abc123"), null));
    }

    private static MemoryAPI scarMemory(String flagshipId, String encodedScars) {
        MemoryAPI memory = mock(MemoryAPI.class);
        when(memory.get(ScarMemory.FLAGSHIP_ID_KEY)).thenReturn(flagshipId);
        when(memory.get(ScarMemory.SCARS_KEY)).thenReturn(encodedScars);
        return memory;
    }

    @Test
    void onlyTheScarredFlagshipGainsTheScarsExtraLevels() {
        MemoryAPI memory = scarMemory("flagship-1", "veteran:2");

        int levels = OfficerFleets.flagshipExtraLevels(memory, member("flagship-1"));

        assertEquals(Scars.extraLevels(Map.of("veteran", 2)), levels);
        assertTrue(levels > 0);
        assertEquals(0, OfficerFleets.flagshipExtraLevels(memory, member("escort-2")));
    }

    @Test
    void anUnscarredOrMissingFlagshipGainsNoLevels() {
        assertEquals(0, OfficerFleets.flagshipExtraLevels(scarMemory("flagship-1", null), member("flagship-1")));
        assertEquals(0, OfficerFleets.flagshipExtraLevels(scarMemory(null, "veteran:1"), member("flagship-1")));
        assertEquals(0, OfficerFleets.flagshipExtraLevels(null, member("flagship-1")));
        assertEquals(0, OfficerFleets.flagshipExtraLevels(scarMemory("flagship-1", "veteran:1"), null));
    }

    private static AtlasOfficer officerWithFlagship() {
        return AtlasOfficer.waiting(7, "hegemony", OfficerRanks.lowest().id(), "steady", new AtlasOfficer.OfficerSeeds(1L, 2L, 3L, 4L),
                new FlagshipCatalogue.Flagship("onslaught", "onslaught_Elite"));
    }

    private static CampaignFleetAPI fleetGainingAFlagship(FleetMemberAPI escort, FleetMemberAPI officerFlagship) {
        CampaignFleetAPI fleet = TestFleet.fleet().members(escort).build();
        when(fleet.getFlagship()).thenReturn(escort, officerFlagship);
        return fleet;
    }

    @Test
    void theOfficersAddedFlagshipRaisesTheLootLedgerStartOfAFleetThatHasOne() {
        FakeChartContentEngine.install(new FakeChartContentEngine());
        FleetMemberAPI escort = TestMember.member("escort").deploymentPoints(30f).fleetPoints(15).build();
        FleetMemberAPI officerFlagship = TestMember.member("officer-flagship").variant(TestVariant.variant().build())
                .deploymentPoints(20f).fleetPoints(12).build();
        CampaignFleetAPI fleet = fleetGainingAFlagship(escort, officerFlagship);
        when(fleet.getFleetPoints()).thenReturn(15);
        ChartFleetLedger.recordStart(fleet);

        OfficerFleets.dress(fleet, officerWithFlagship(), mock(FactionAPI.class), 0);

        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        assertEquals(50f, memory.getFloat(ChartIds.START_DP_MEMORY_KEY), 0.001f);
        assertEquals(27f, ChartFleetLedger.recordedStartFleetPoints(memory), 0.001f);
    }

    @Test
    void theOfficersAddedFlagshipGivesNoLedgerToAFleetWithout() {
        FakeChartContentEngine.install(new FakeChartContentEngine());
        FleetMemberAPI escort = TestMember.member("escort").deploymentPoints(30f).fleetPoints(15).build();
        FleetMemberAPI officerFlagship = TestMember.member("officer-flagship").variant(TestVariant.variant().build())
                .deploymentPoints(20f).fleetPoints(12).build();
        CampaignFleetAPI fleet = fleetGainingAFlagship(escort, officerFlagship);

        OfficerFleets.dress(fleet, officerWithFlagship(), mock(FactionAPI.class), 0);

        assertFalse(ChartFleetLedger.hasLootLedger(fleet));
        assertFalse(fleet.getMemoryWithoutUpdate().contains(ChartIds.START_FP_MEMORY_KEY));
    }

    @Test
    void onlyAPersonCarryingAnAtlasOfficerRecordKeepsHisOwnSkillsAndPersonality() {
        PersonAPI atlasOfficer = TestPerson.officer().build();
        atlasOfficer.getMemoryWithoutUpdate().set(OfficerFleets.RECORD_MEMORY_KEY, "record");
        PersonAPI ordinaryOfficer = TestPerson.officer().build();

        assertTrue(ChartFleetDifficulty.INSTANCE.keepsOwnOfficer(atlasOfficer));
        assertFalse(ChartFleetDifficulty.INSTANCE.keepsOwnOfficer(ordinaryOfficer));
        assertFalse(OfficerFleets.isAtlasOfficer(null));
    }
}
