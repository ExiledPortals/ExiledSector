package exiledsector.charts.officer.turn;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.atlas.AtlasRunNode;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.officer.OfficerFleets;
import exiledsector.charts.run.ChartRun;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestMember;
import exiledsector.charts.atlas.AtlasGenerator;
import exiledsector.charts.atlas.AtlasRegion;
import exiledsector.charts.atlas.AtlasRules;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.territory.TerritoryContext;
import exiledsector.charts.atlas.TestAtlasRules;
import exiledsector.charts.atlas.territory.TestTerritories;
import exiledsector.charts.officer.AtlasOfficer;
import exiledsector.charts.officer.OfficerRolls;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OfficerTurnsTest {

    private static final long SEED = 0x2c4eL;

    private static AtlasGenerator generator(AtlasState state) {
        AtlasRules rules = TestAtlasRules.over(TestAtlasRules.region(AtlasRegion.NORMAL, 5f)).factionWeights(Map.of("pirates", 1f, "hegemony", 1f)).build();
        return new AtlasGenerator(SEED, rules, TestAtlasRules.NO_UNLOCKS, AtlasEffects.NONE, state);
    }

    @Test
    void otherBossKillsTakeATurnOnlyOnceEnoughHaveFallen() {
        AtlasState state = new AtlasState(SEED);
        AtlasGenerator generator = generator(state);
        int killsPerTurn = OfficerTurnTables.rules().otherBossKillsPerTurn();

        for (int kill = 1; kill < killsPerTurn; kill++) {
            assertNull(OfficerTurns.bossKilled(generator, state, null, TestTerritories.NO_CONTEXT));
            assertEquals(kill, state.otherBossKills());
        }
        TurnResult result = OfficerTurns.bossKilled(generator, state, null, TestTerritories.NO_CONTEXT);

        assertNotNull(result);
        assertEquals(TurnCause.bossKills(), result.cause());
        assertEquals(0, state.otherBossKills());
        assertEquals(1, state.officerTurn());
        assertTrue(OfficerTurns.hasUnseenTurn(state));
        state.markOfficerTurnSeen();
        assertFalse(OfficerTurns.hasUnseenTurn(state));
    }

    @Test
    void beatingAnOfficerTakesATurnAtOnceAndResetsTheKillCount() {
        AtlasState state = new AtlasState(SEED);
        AtlasGenerator generator = generator(state);
        int recordId = TestTerritories.establish(state, new AtlasCell(4, 0), "pirates").recordId();
        state.addOtherBossKill();

        TurnResult result = OfficerTurns.bossKilled(generator, state, recordId, TestTerritories.NO_CONTEXT);

        assertEquals(TurnCause.officerDefeated(recordId), result.cause());
        assertEquals(0, state.otherBossKills());
        assertEquals(result, OfficerTurns.lastTurn(state));
        assertTrue(state.officer(recordId).hasFled());
        assertTrue(state.officer(recordId).lastChance());
    }

    private static CampaignFleetAPI officerFleet(int recordId, String flagshipId, String... memberIds) {
        FleetMemberAPI[] members = Arrays.stream(memberIds).map(memberId -> TestMember.member(memberId).build()).toArray(FleetMemberAPI[]::new);
        CampaignFleetAPI fleet = TestFleet.of(members);
        fleet.getMemoryWithoutUpdate().set(OfficerFleets.RECORD_MEMORY_KEY, recordId);
        fleet.getMemoryWithoutUpdate().set(OfficerFleets.FLAGSHIP_MEMORY_KEY, flagshipId);
        return fleet;
    }

    @Test
    void onlyAnOfficerWhoseFlagshipStillFliesAndWasNotBeatenInTheRunWinsALostBattle() {
        ChartRun run = new ChartRun("victoryRun", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1);
        run.recordContent(new ChartContent(7, "hegemony", "boss", 4, 6));
        run.recordAtlasNode(new AtlasRunNode(1L, "hegemony", List.of(), List.of()).withAnomalyData(AtlasOfficer.RUN_DATA_KEY, "6"));
        CampaignFleetAPI flagshipLost = officerFleet(5, "flagship5", "escort5");
        CampaignFleetAPI flagshipFlying = officerFleet(6, "flagship6", "flagship6", "escort6");

        assertNull(OfficerTurns.victoriousOfficerIn(List.of(flagshipLost), run));
        assertEquals(6, OfficerTurns.victoriousOfficerIn(List.of(flagshipLost, flagshipFlying), run));

        run.markObjectiveComplete();

        assertNull(OfficerTurns.victoriousOfficerIn(List.of(flagshipLost, flagshipFlying), run));
    }

    @Test
    void anUnknownOfficerCountsAsAnotherBossKill() {
        AtlasState state = new AtlasState(SEED);

        assertNull(OfficerTurns.bossKilled(generator(state), state, 42, TestTerritories.NO_CONTEXT));
        assertEquals(1, state.otherBossKills());
    }

    @Test
    void bothOfficersOfTheOpenRunSitTheTurnOut() {
        AtlasState state = new AtlasState(SEED);
        AtlasCell openRunCell = new AtlasCell(4, 0);
        int holderId = TestTerritories.establish(state, openRunCell, "pirates").recordId();

        assertEquals(Set.of(holderId), OfficerTurns.openRunOfficerIds(state, TurnCause.forced(), openRunCell, Set.of()));
        assertEquals(Set.of(), OfficerTurns.openRunOfficerIds(state, TurnCause.forced(), new AtlasCell(9, 9), Set.of()));
        assertEquals(Set.of(), OfficerTurns.openRunOfficerIds(state, TurnCause.forced(), null, Set.of()));
        assertEquals(Set.of(7, holderId), OfficerTurns.openRunOfficerIds(state, TurnCause.officerVictorious(7), openRunCell, Set.of()));
        assertEquals(Set.of(5, 6), OfficerTurns.openRunOfficerIds(state, TurnCause.forced(), new AtlasCell(9, 9), Set.of(5, 6)), "both officers fighting on a cell neither holds");
        assertEquals(Set.of(5, 6, holderId), OfficerTurns.openRunOfficerIds(state, TurnCause.forced(), openRunCell, Set.of(5, 6)));
    }

    @Test
    void listenersHearEveryTurnUntilRemovedAndAFailingListenerIsContained() {
        AtlasState state = new AtlasState(SEED);
        AtlasGenerator generator = generator(state);
        List<TurnResult> heard = new ArrayList<>();
        OfficerTurnListener recorder = (turnGenerator, turnState, result, openRunCell) -> heard.add(result);
        OfficerTurnListener failing = (turnGenerator, turnState, result, openRunCell) -> {
            throw new IllegalStateException("listener failed");
        };
        OfficerTurns.addListener(failing);
        OfficerTurns.addListener(recorder);
        try {
            TurnResult result = OfficerTurns.take(generator, state, TurnCause.forced(), TestTerritories.NO_CONTEXT);
            assertEquals(List.of(result), heard);
        } finally {
            OfficerTurns.removeListener(failing);
            OfficerTurns.removeListener(recorder);
        }
        OfficerTurns.take(generator, state, TurnCause.forced(), TestTerritories.NO_CONTEXT);
        assertEquals(1, heard.size());
    }

    @Test
    void aTurnFirstHandsOverTheCommissionFactionsTerritoriesAndShowsTheReplacements() {
        AtlasState state = new AtlasState(SEED);
        AtlasGenerator generator = generator(state);
        AtlasCell centre = new AtlasCell(4, 0);
        AtlasOfficer predecessor = TestTerritories.establish(state, centre, "pirates");

        TurnResult result = OfficerTurns.take(generator, state, TurnCause.forced(), new TerritoryContext("pirates", null, Set.of(), OfficerRolls.NONE));

        AtlasOfficer successor = state.officerAt(centre);
        assertEquals("hegemony", successor.factionId());
        assertEquals(predecessor.rankId(), successor.rankId());
        assertTrue(result.replacements().contains(new TurnResult.Replacement(predecessor.recordId(), successor.recordId())));
        assertEquals(predecessor, result.fallen().get(predecessor.recordId()));
        assertNull(standingChange(result, predecessor.recordId()).after());
        assertNull(standingChange(result, successor.recordId()).before());
        assertEquals(result, OfficerTurns.lastTurn(state));
    }

    private static TurnResult.StandingChange standingChange(TurnResult result, int recordId) {
        return result.standingChanges().stream().filter(change -> change.recordId() == recordId).findFirst().orElse(null);
    }
}
