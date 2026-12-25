package exiledsector.charts.officer.turn;

import exiledsector.charts.atlas.AtlasGenerator;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.atlas.territory.AtlasTerritoryTransfer;
import exiledsector.charts.atlas.TestBorders;
import exiledsector.charts.atlas.TestBorders.Border;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static exiledsector.charts.officer.turn.TurnBoard.declare;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContestOutcomesTest {

    private AtlasState state;
    private AtlasGenerator generator;
    private Border border;

    private Intent push() {
        return Intent.push(border.attacker().recordId(), border.contested(), border.defender().recordId());
    }

    private Intent challenge() {
        return Intent.challenge(border.attacker().recordId(), border.defender().recordId());
    }

    private int renownOf(int recordId) {
        return state.officer(recordId).renown();
    }

    @BeforeEach
    void setUp() {
        state = new AtlasState(TestBorders.SEED);
        generator = TestBorders.generator(state);
        border = TestBorders.border(generator, state, "tritachyon", "hegemony");
    }

    @Test
    void anAttackerWinMovesTheSystemAndSettlesThePush() {
        Intent defend = Intent.defend(border.defender().recordId());
        declare(state, push(), defend);
        int renownBefore = renownOf(border.attacker().recordId());

        assertTrue(ContestOutcomes.settle(generator, state, push(), border.contested(), true, false, false));

        assertEquals(border.attacker().commandCentre(), state.commandCentreOf(border.contested()));
        assertEquals(List.of(defend), OfficerTurns.declaredIntents(state));
        assertEquals(renownBefore + OfficerTurnTables.rules().renownPerClaim(), renownOf(border.attacker().recordId()));
    }

    @Test
    void aDefenderWinKeepsTheSystemAndRewardsTheDeclaredDefence() {
        declare(state, push(), Intent.defend(border.defender().recordId()));
        int renownBefore = renownOf(border.defender().recordId());

        assertFalse(ContestOutcomes.settle(generator, state, push(), border.contested(), false, false, false));

        assertEquals(border.defender().commandCentre(), state.commandCentreOf(border.contested()));
        assertEquals(List.of(Intent.defend(border.defender().recordId())), OfficerTurns.declaredIntents(state));
        assertEquals(renownBefore + OfficerTurnTables.rules().renownPerDefendHeld(), renownOf(border.defender().recordId()));
    }

    @Test
    void aChallengeWonInTheSkirmishAlsoTakesTheSystemAndStoresTheVerdict() {
        declare(state, challenge());

        assertTrue(ContestOutcomes.settle(generator, state, challenge(), border.contested(), true, false, false));

        assertEquals(border.attacker().commandCentre(), state.commandCentreOf(border.contested()));
        assertEquals(Boolean.TRUE, state.decidedContest(challenge().encode()));
        assertEquals(List.of(challenge()), OfficerTurns.declaredIntents(state));
    }

    @Test
    void aChallengeVerdictRemembersWhetherThePlayerBeatTheLoserUntilCleared() {
        declare(state, challenge());

        ContestOutcomes.settle(generator, state, challenge(), border.contested(), true, true, false);
        assertTrue(state.contestLoserBeatenByPlayer(challenge().encode()));

        state.clearDecidedContests();
        assertFalse(state.contestLoserBeatenByPlayer(challenge().encode()));
    }

    @Test
    void aDroppedFightLeavesTheOtherDeclaredIntentsAndStoresNoVerdict() {
        Intent defend = Intent.defend(border.defender().recordId());
        declare(state, challenge(), defend);

        ContestOutcomes.drop(state, challenge());

        assertEquals(List.of(defend), OfficerTurns.declaredIntents(state));
        assertNull(state.decidedContest(challenge().encode()));
    }

    @Test
    void aDefenderDismissedDuringTheRunStillLosesTheSystemToTheAttacker() {
        declare(state, push());
        AtlasTerritoryTransfer.dismissOfficer(state, border.defender().commandCentre());

        assertTrue(ContestOutcomes.settle(generator, state, push(), border.contested(), true, false, false));

        assertEquals(border.attacker().commandCentre(), state.commandCentreOf(border.contested()));
    }

    @Test
    void anUndeclaredChallengeStoresNoVerdict() {
        declare(state);

        ContestOutcomes.settle(generator, state, challenge(), border.contested(), false, false, false);

        assertNull(state.decidedContest(challenge().encode()));
    }

    @Test
    void aSystemTheDefenderNoLongerHoldsIsNotTakenAgain() {
        declare(state, push());
        state.claim(border.contested(), border.attacker().commandCentre());
        int renownBefore = renownOf(border.attacker().recordId());

        assertFalse(ContestOutcomes.settle(generator, state, push(), border.contested(), true, false, false));
        assertTrue(OfficerTurns.declaredIntents(state).isEmpty());
        assertEquals(renownBefore, renownOf(border.attacker().recordId()));
    }

    @Test
    void aCompletedSystemIsNeverClaimedButThePushStillCounts() {
        declare(state, push());
        state.add(border.contested(), AtlasState.COMPLETED);
        state.release(border.contested());
        int renownBefore = renownOf(border.attacker().recordId());

        assertFalse(ContestOutcomes.settle(generator, state, push(), border.contested(), true, false, false));

        assertNull(state.commandCentreOf(border.contested()));
        assertTrue(OfficerTurns.declaredIntents(state).isEmpty());
        assertEquals(renownBefore + OfficerTurnTables.rules().renownPerClaim(), renownOf(border.attacker().recordId()));
    }
}
