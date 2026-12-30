package exiledsector.charts.officer.turn;

import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.atlas.AtlasGenerator;
import exiledsector.charts.atlas.AtlasRegion;
import exiledsector.charts.atlas.AtlasRules;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.TerritoryContext;
import exiledsector.charts.atlas.TestAtlasRules;
import exiledsector.charts.atlas.TestTerritories;
import exiledsector.charts.officer.AtlasOfficer;
import exiledsector.charts.officer.OfficerRolls;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OfficerTurnsTest {

    private static final long SEED = 0x2c4eL;

    private static AtlasGenerator generator(AtlasState state) {
        AtlasRules rules = TestAtlasRules.over(TestAtlasRules.region(AtlasRegion.NORMAL, 5f)).factionWeights(Map.of("pirates", 1f, "hegemony", 1f)).build();
        return new AtlasGenerator(SEED, rules, TestAtlasRules.NO_UNLOCKS, AtlasEffects.NONE, state);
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
