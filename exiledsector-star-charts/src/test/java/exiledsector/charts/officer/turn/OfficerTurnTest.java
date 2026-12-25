package exiledsector.charts.officer.turn;

import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.officer.AtlasOfficer;
import exiledsector.charts.officer.OfficerRanks;
import exiledsector.charts.officer.OfficerText;
import exiledsector.charts.officer.reward.CarriedItem;
import exiledsector.charts.officer.reward.RewardKind;
import exiledsector.charts.officer.turn.TurnResult.LossKind;
import exiledsector.charts.officer.turn.TurnResult.OfficerLoss;
import exiledsector.charts.officer.turn.TurnResult.ResolvedIntent;
import exiledsector.charts.officer.turn.TurnResult.StandingChange;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.charts.officer.turn.TurnBoard.ATTACKER_WINS;
import static exiledsector.charts.officer.turn.TurnBoard.DEFENDER_WINS;
import static exiledsector.charts.officer.turn.TurnBoard.SEED;
import static exiledsector.charts.officer.turn.TurnBoard.crowdedBoard;
import static exiledsector.charts.officer.turn.TurnBoard.declare;
import static exiledsector.charts.officer.turn.TurnBoard.place;
import static exiledsector.charts.officer.turn.TurnBoard.setup;
import static exiledsector.charts.officer.turn.TurnBoard.take;
import static exiledsector.charts.officer.turn.TurnBoard.update;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OfficerTurnTest {

    private static final AtlasCell HEGEMONY_CENTRE = new AtlasCell(0, 0);
    private static final AtlasCell HEGEMONY_BORDER = new AtlasCell(1, 0);
    private static final AtlasCell PIRATE_BORDER = new AtlasCell(2, 0);
    private static final AtlasCell PIRATE_CENTRE = new AtlasCell(3, 0);
    private static final int HEGEMONY_OFFICER = 1;
    private static final int PIRATE_OFFICER = 2;
    private static final int THIRD_OFFICER = 3;

    private static AtlasState borderingTerritories() {
        AtlasState state = new AtlasState(SEED);
        place(state, HEGEMONY_OFFICER, "hegemony", "commander", HEGEMONY_CENTRE, HEGEMONY_BORDER);
        place(state, PIRATE_OFFICER, "pirates", "lieutenant", PIRATE_CENTRE, PIRATE_BORDER);
        return state;
    }

    private static ResolvedIntent resolved(TurnResult result, IntentKind kind) {
        return result.resolvedIntents().stream().filter(intent -> intent.kind() == kind).findFirst().orElse(null);
    }

    private static OfficerLoss lossOf(TurnResult result, int recordId) {
        return result.losses().stream().filter(loss -> loss.recordId() == recordId).findFirst().orElse(null);
    }

    private static StandingChange standingChange(TurnResult result, int recordId) {
        return result.standingChanges().stream().filter(change -> change.recordId() == recordId).findFirst().orElse(null);
    }

    @Test
    void theSameStateSeedAndCounterTakeTheSameTurns() {
        AtlasState first = crowdedBoard(SEED);
        AtlasState second = crowdedBoard(SEED);
        int resolvedCount = 0;
        for (int turn = 0; turn < 8; turn++) {
            TurnResult firstResult = take(first, TurnCause.forced(), setup(OfficerTurnTables.DEFAULTS));
            TurnResult secondResult = take(second, TurnCause.forced(), setup(OfficerTurnTables.DEFAULTS));
            assertEquals(firstResult.encode(), secondResult.encode());
            assertEquals(first.declaredIntents(), second.declaredIntents());
            resolvedCount += firstResult.resolvedIntents().size();
        }
        assertEquals(first.officers(), second.officers());
        assertEquals(first.claims(), second.claims());
        assertTrue(resolvedCount > 0);
    }

    @Test
    void aDifferentSeedDeclaresDifferently() {
        AtlasState first = crowdedBoard(SEED);
        AtlasState second = crowdedBoard(SEED + 1);
        take(first, TurnCause.forced(), setup(OfficerTurnTables.DEFAULTS));
        take(second, TurnCause.forced(), setup(OfficerTurnTables.DEFAULTS));

        assertNotEquals(first.declaredIntents(), second.declaredIntents());
    }

    @Test
    void aTurnAdvancesTheCounterAndSavesItsResult() {
        AtlasState state = borderingTerritories();
        TurnResult result = take(state, TurnCause.forced(), setup(ATTACKER_WINS));

        assertEquals(1, state.officerTurn());
        assertEquals(1, result.turn());
        assertEquals(result, TurnResult.decode(state.lastTurnResult()));
        assertEquals(2, take(state, TurnCause.forced(), setup(ATTACKER_WINS)).turn());
    }

    @Test
    void everyOfficerDeclaresAtMostItsRanksActionsAndHoldsAreNotSaved() {
        AtlasState state = crowdedBoard(SEED);
        take(state, TurnCause.forced(), setup(OfficerTurnTables.DEFAULTS));

        List<Intent> declared = OfficerTurn.decodeIntents(state.declaredIntents());
        assertFalse(declared.isEmpty());
        for (AtlasOfficer officer : state.officers()) {
            long count = declared.stream().filter(intent -> intent.officerRecordId() == officer.recordId()).count();
            assertTrue(count <= OfficerRanks.rank(officer.rankId()).actions());
        }
        assertTrue(declared.stream().noneMatch(intent -> intent.kind() == IntentKind.HOLD));
    }

    @Test
    void anExpandClaimsAFreeBorderingSystem() {
        AtlasState state = borderingTerritories();
        AtlasCell target = new AtlasCell(0, 1);
        declare(state, Intent.expand(HEGEMONY_OFFICER, target));

        TurnResult result = take(state, TurnCause.forced(), setup(ATTACKER_WINS));

        assertEquals(HEGEMONY_CENTRE, state.commandCentreOf(target));
        assertEquals(1, state.officer(HEGEMONY_OFFICER).renown());
        assertTrue(resolved(result, IntentKind.EXPAND).succeeded());
    }

    @Test
    void anExpandToASystemOffTheBorderDoesNothing() {
        AtlasState state = borderingTerritories();
        AtlasCell target = new AtlasCell(0, 3);
        declare(state, Intent.expand(HEGEMONY_OFFICER, target));

        TurnResult result = take(state, TurnCause.forced(), setup(ATTACKER_WINS));

        assertFalse(state.isClaimed(target));
        assertEquals(0, state.officer(HEGEMONY_OFFICER).renown());
        assertNull(resolved(result, IntentKind.EXPAND));
    }

    @Test
    void aWonPushTakesTheBorderSystem() {
        AtlasState state = borderingTerritories();
        declare(state, Intent.push(HEGEMONY_OFFICER, PIRATE_BORDER, PIRATE_OFFICER));

        TurnResult result = take(state, TurnCause.forced(), setup(ATTACKER_WINS));

        assertEquals(HEGEMONY_CENTRE, state.commandCentreOf(PIRATE_BORDER));
        assertEquals(1, state.officer(HEGEMONY_OFFICER).renown());
        assertTrue(resolved(result, IntentKind.PUSH).succeeded());
    }

    @Test
    void aHeldDefenceKeepsTheSystemAndEarnsRenown() {
        AtlasState state = borderingTerritories();
        declare(state, Intent.push(HEGEMONY_OFFICER, PIRATE_BORDER, PIRATE_OFFICER), Intent.defend(PIRATE_OFFICER));

        TurnResult result = take(state, TurnCause.forced(), setup(DEFENDER_WINS));

        assertEquals(PIRATE_CENTRE, state.commandCentreOf(PIRATE_BORDER));
        assertEquals(DEFENDER_WINS.renownPerDefendHeld(), state.officer(PIRATE_OFFICER).renown());
        ResolvedIntent push = resolved(result, IntentKind.PUSH);
        assertFalse(push.succeeded());
        assertTrue(push.defended());
        assertTrue(result.losses().isEmpty());
    }

    @Test
    void aPushNeverReachesTheTerritoryHoldingTheOpenRun() {
        AtlasState state = borderingTerritories();
        AtlasCell openRunCell = new AtlasCell(4, 0);
        state.claim(openRunCell, PIRATE_CENTRE);
        declare(state, Intent.push(HEGEMONY_OFFICER, PIRATE_BORDER, PIRATE_OFFICER));

        TurnResult result = take(state, TurnCause.forced(), setup(ATTACKER_WINS, IntentResolvers.ABSTRACT, openRunCell, Intent.NO_OFFICER));

        assertEquals(PIRATE_CENTRE, state.commandCentreOf(PIRATE_BORDER));
        assertNull(resolved(result, IntentKind.PUSH));
        assertTrue(OfficerTurn.decodeIntents(state.declaredIntents()).stream().noneMatch(intent -> intent.kind() == IntentKind.PUSH));
    }

    @Test
    void theOpenRunOfficerNeitherActsNorIsTargeted() {
        AtlasState state = borderingTerritories();
        declare(state, Intent.expand(PIRATE_OFFICER, new AtlasCell(3, 1)), Intent.challenge(HEGEMONY_OFFICER, PIRATE_OFFICER));

        TurnResult result = take(state, TurnCause.forced(), setup(ATTACKER_WINS, IntentResolvers.ABSTRACT, PIRATE_CENTRE, PIRATE_OFFICER));

        assertTrue(result.resolvedIntents().isEmpty());
        assertTrue(OfficerTurn.decodeIntents(state.declaredIntents()).stream()
                .noneMatch(intent -> intent.officerRecordId() == PIRATE_OFFICER
                        || intent.kind().isConflict() && intent.targetRecordId() == PIRATE_OFFICER));
    }

    @Test
    void aChallengeDecidedInASkirmishReplacesTheRollAndIsForgottenAfterTheTurn() {
        AtlasState state = borderingTerritories();
        Intent challenge = Intent.challenge(HEGEMONY_OFFICER, PIRATE_OFFICER);
        declare(state, challenge);
        state.decideContest(challenge.encode(), true, false, false);

        TurnResult result = take(state, TurnCause.forced(), setup(DEFENDER_WINS));

        assertTrue(resolved(result, IntentKind.CHALLENGE).succeeded());
        assertEquals(OfficerTurn.CHALLENGE_WON_HISTORY, OfficerText.latestEntry(state.officer(HEGEMONY_OFFICER)).event());
        assertNull(state.decidedContest(challenge.encode()));
    }

    @Test
    void aChallengerLeadingTheOpenRunStillSettlesAChallengeDecidedThere() {
        AtlasState decided = borderingTerritories();
        Intent challenge = Intent.challenge(HEGEMONY_OFFICER, PIRATE_OFFICER);
        declare(decided, challenge);
        decided.decideContest(challenge.encode(), true, false, false);
        AtlasState undecided = borderingTerritories();
        declare(undecided, challenge);

        TurnResult decidedResult = take(decided, TurnCause.forced(), setup(DEFENDER_WINS, IntentResolvers.ABSTRACT, PIRATE_BORDER, HEGEMONY_OFFICER));
        TurnResult undecidedResult = take(undecided, TurnCause.forced(), setup(DEFENDER_WINS, IntentResolvers.ABSTRACT, PIRATE_BORDER, HEGEMONY_OFFICER));

        assertTrue(resolved(decidedResult, IntentKind.CHALLENGE).succeeded());
        assertNull(resolved(undecidedResult, IntentKind.CHALLENGE));
    }

    @Test
    void aChallengeWinnerTakesRenownAndTheLosersItems() {
        AtlasState state = borderingTerritories();
        update(state, HEGEMONY_OFFICER, officer -> officer.withRenown(4).withCarried(List.of(kernels(1))));
        update(state, PIRATE_OFFICER, officer -> officer.withRenown(6).withCarried(List.of(kernels(2), wards(1))));
        declare(state, Intent.challenge(HEGEMONY_OFFICER, PIRATE_OFFICER));

        TurnResult result = take(state, TurnCause.forced(), setup(ATTACKER_WINS));

        AtlasOfficer winner = state.officer(HEGEMONY_OFFICER);
        AtlasOfficer loser = state.officer(PIRATE_OFFICER);
        assertEquals(7, winner.renown());
        assertEquals(List.of(kernels(1), kernels(2), wards(1)), winner.carried());
        assertEquals(OfficerTurn.CHALLENGE_WON_HISTORY, OfficerText.latestEntry(winner).event());
        assertEquals(PIRATE_CENTRE, OfficerText.latestEntry(winner).latest());
        assertEquals(3, loser.renown());
        assertTrue(loser.carried().isEmpty());
        assertTrue(loser.lastChance());
        assertTrue(loser.isActive());
        assertEquals(OfficerTurn.CHALLENGE_LOST_HISTORY, OfficerText.latestEntry(loser).event());
        assertEquals(new OfficerLoss(PIRATE_OFFICER, LossKind.LOST_CHALLENGE, HEGEMONY_OFFICER, PIRATE_CENTRE, false, false),
                lossOf(result, PIRATE_OFFICER));
    }

    @Test
    void aChallengeLoserIsDealtAFreshRewardAfterHandingOverTheirItems() {
        AtlasState state = borderingTerritories();
        update(state, PIRATE_OFFICER, officer -> officer.withCarried(List.of(kernels(2))));
        declare(state, Intent.challenge(HEGEMONY_OFFICER, PIRATE_OFFICER));

        take(state, TurnCause.forced(), setup(ATTACKER_WINS, (officer, random) -> wards(1)));

        assertEquals(List.of(kernels(2)), state.officer(HEGEMONY_OFFICER).carried());
        assertEquals(List.of(wards(1)), state.officer(PIRATE_OFFICER).carried());
    }

    @Test
    void aLowerRankedChallengerWhoWinsTakesTheLosersRank() {
        AtlasState state = borderingTerritories();
        declare(state, Intent.challenge(PIRATE_OFFICER, HEGEMONY_OFFICER));

        TurnResult result = take(state, TurnCause.forced(), setup(ATTACKER_WINS));

        assertEquals("commander", state.officer(PIRATE_OFFICER).rankId());
        assertEquals("lieutenant", state.officer(HEGEMONY_OFFICER).rankId());
        assertFalse(state.officer(HEGEMONY_OFFICER).lastChance());
        assertEquals(2, result.rankChanges().size());
    }

    @Test
    void aChallengeLoserTakesNoFurtherPartThatTurn() {
        AtlasState state = borderingTerritories();
        declare(state, Intent.challenge(HEGEMONY_OFFICER, PIRATE_OFFICER), Intent.expand(PIRATE_OFFICER, new AtlasCell(3, 1)));

        take(state, TurnCause.forced(), setup(ATTACKER_WINS));

        assertFalse(state.isClaimed(new AtlasCell(3, 1)));
    }

    @Test
    void aMarkedLieutenantWhoLosesDiesAndARecruitTakesTheirCommand() {
        AtlasState state = borderingTerritories();
        update(state, PIRATE_OFFICER, officer -> officer.withLastChance(true));
        declare(state, Intent.challenge(HEGEMONY_OFFICER, PIRATE_OFFICER));

        TurnResult result = take(state, TurnCause.forced(), setup(ATTACKER_WINS));

        assertNull(state.officer(PIRATE_OFFICER));
        assertTrue(result.fallen().containsKey(PIRATE_OFFICER));
        assertTrue(lossOf(result, PIRATE_OFFICER).died());
        int recruitId = result.replacements().get(0).replacementRecordId();
        assertEquals(PIRATE_OFFICER, result.replacements().get(0).fallenRecordId());
        AtlasOfficer recruit = state.officerAt(PIRATE_CENTRE);
        assertEquals(recruitId, recruit.recordId());
        assertEquals("pirates", recruit.factionId());
        assertEquals(OfficerRanks.lowest().id(), recruit.rankId());
        assertEquals(PIRATE_CENTRE, state.commandCentreOf(PIRATE_BORDER));
        assertNull(standingChange(result, recruitId).before());
        assertNull(standingChange(result, PIRATE_OFFICER).after());
    }

    @Test
    void aRecruitStartsWithARolledItem() {
        AtlasState state = borderingTerritories();
        CarriedItem startingItem = CarriedItem.of(RewardKind.ENGRAM, "engram_start");
        update(state, PIRATE_OFFICER, officer -> officer.withLastChance(true));
        declare(state, Intent.challenge(HEGEMONY_OFFICER, PIRATE_OFFICER));

        TurnResult result = take(state, TurnCause.forced(), setup(ATTACKER_WINS, (officer, random) -> startingItem));

        assertTrue(state.officer(result.replacements().get(0).replacementRecordId()).carried().contains(startingItem));
    }

    @Test
    void anOfficerBeatenByThePlayerFleesTheTerritoryBreaksUpAndTheyDropARank() {
        AtlasState state = borderingTerritories();
        place(state, 3, "hegemony", "lieutenant", new AtlasCell(-4, 0));
        place(state, 4, "pirates", "lieutenant", new AtlasCell(-4, 4));
        update(state, 3, officer -> officer.withRenown(5));
        update(state, 4, officer -> officer.withRenown(2));

        TurnResult result = take(state, TurnCause.officerDefeated(HEGEMONY_OFFICER), setup(ATTACKER_WINS));

        AtlasOfficer beaten = state.officer(HEGEMONY_OFFICER);
        assertTrue(beaten.hasFled());
        assertEquals(1, beaten.defeats());
        assertEquals(HEGEMONY_CENTRE, OfficerText.fledFrom(beaten));
        assertFalse(state.isClaimed(HEGEMONY_CENTRE));
        assertFalse(state.isClaimed(HEGEMONY_BORDER));
        assertEquals("lieutenant", beaten.rankId());
        assertEquals("commander", state.officer(3).rankId());
        assertEquals("lieutenant", state.officer(4).rankId());
        assertEquals(new OfficerLoss(HEGEMONY_OFFICER, LossKind.BEATEN_BY_PLAYER, Intent.NO_OFFICER, HEGEMONY_CENTRE, true, false),
                lossOf(result, HEGEMONY_OFFICER));
    }

    @Test
    void aLieutenantBeatenByThePlayerIsMarkedAndDiesTheSecondTime() {
        AtlasState state = borderingTerritories();

        take(state, TurnCause.officerDefeated(PIRATE_OFFICER), setup(ATTACKER_WINS));
        assertTrue(state.officer(PIRATE_OFFICER).lastChance());

        TurnResult result = take(state, TurnCause.officerDefeated(PIRATE_OFFICER), setup(ATTACKER_WINS));
        assertNull(state.officer(PIRATE_OFFICER));
        assertTrue(lossOf(result, PIRATE_OFFICER).died());
        AtlasOfficer recruit = state.officer(result.replacements().get(0).replacementRecordId());
        assertTrue(recruit.neverPlaced());
        assertEquals("pirates", recruit.factionId());
    }

    @Test
    void anOfficerWhoBeatsThePlayerClearsTheMarkAndSwapsWithTheirSuperior() {
        AtlasState state = borderingTerritories();
        place(state, 5, "pirates", "commander", new AtlasCell(-4, 4));
        update(state, PIRATE_OFFICER, officer -> officer.withLastChance(true));
        update(state, HEGEMONY_OFFICER, officer -> officer.withRenown(9));
        update(state, 5, officer -> officer.withRenown(1));

        take(state, TurnCause.officerVictorious(PIRATE_OFFICER), setup(ATTACKER_WINS));

        assertFalse(state.officer(PIRATE_OFFICER).lastChance());
        assertEquals("commander", state.officer(PIRATE_OFFICER).rankId());
        assertEquals("lieutenant", state.officer(HEGEMONY_OFFICER).rankId());
        assertEquals("commander", state.officer(5).rankId());
    }

    @Test
    void renownLiftsAnOfficerPastTheLeastRenownedOfTheRankAbove() {
        AtlasState state = borderingTerritories();
        update(state, PIRATE_OFFICER, officer -> officer.withRenown(10));
        update(state, HEGEMONY_OFFICER, officer -> officer.withRenown(2));

        TurnResult result = take(state, TurnCause.forced(), setup(ATTACKER_WINS));

        assertEquals("commander", state.officer(PIRATE_OFFICER).rankId());
        assertEquals("lieutenant", state.officer(HEGEMONY_OFFICER).rankId());
        assertTrue(standingChange(result, PIRATE_OFFICER).rankChanged());
    }

    @Test
    void renownLiftsAnOfficerOnlyPastTheirOwnSuperior() {
        AtlasState state = borderingTerritories();
        place(state, 6, "tritachyon", "commander", new AtlasCell(-6, 0));
        place(state, 7, "tritachyon", "lieutenant", new AtlasCell(-6, 6));
        place(state, 8, "pirates", "lieutenant", new AtlasCell(6, 6));
        update(state, HEGEMONY_OFFICER, officer -> officer.withRenown(5));
        update(state, PIRATE_OFFICER, officer -> officer.withRenown(3));

        take(state, TurnCause.forced(), setup(ATTACKER_WINS));

        assertEquals("lieutenant", state.officer(PIRATE_OFFICER).rankId());
        assertEquals("commander", state.officer(6).rankId());
        assertEquals("lieutenant", state.officer(8).rankId());
    }

    @Test
    void aChallengeBetweenOfficersWhoAreNotSuperiorAndSubordinateIsDropped() {
        AtlasState state = borderingTerritories();
        place(state, 6, "pirates", "lieutenant", new AtlasCell(-6, 6));
        place(state, 7, "pirates", "lieutenant", new AtlasCell(6, 6), new AtlasCell(1, 1));
        declare(state, Intent.challenge(7, HEGEMONY_OFFICER), Intent.challenge(6, PIRATE_OFFICER));

        TurnResult result = take(state, TurnCause.forced(), setup(ATTACKER_WINS));

        assertNull(resolved(result, IntentKind.CHALLENGE));
        assertEquals("commander", state.officer(HEGEMONY_OFFICER).rankId());
        assertEquals("lieutenant", state.officer(7).rankId());
    }

    @Test
    void aChallengeDecidedInASkirmishStandsEvenWhenTheOfficersNoLongerAnswerToEachOther() {
        AtlasState state = borderingTerritories();
        place(state, 6, "pirates", "lieutenant", new AtlasCell(-6, 6));
        place(state, 7, "pirates", "lieutenant", new AtlasCell(6, 6));
        Intent challenge = Intent.challenge(7, HEGEMONY_OFFICER);
        declare(state, challenge);
        state.decideContest(challenge.encode(), true, false, false);

        TurnResult result = take(state, TurnCause.forced(), setup(DEFENDER_WINS));

        assertTrue(resolved(result, IntentKind.CHALLENGE).succeeded());
        assertEquals("commander", state.officer(7).rankId());
        assertEquals("lieutenant", state.officer(HEGEMONY_OFFICER).rankId());
    }

    @Test
    void aSkirmishLoserThePlayerBeatIsPunishedOnlyOnceForThatDefeat() {
        AtlasState state = borderingTerritories();
        update(state, PIRATE_OFFICER, officer -> officer.withRenown(6));
        Intent challenge = Intent.challenge(HEGEMONY_OFFICER, PIRATE_OFFICER);
        declare(state, challenge);
        state.decideContest(challenge.encode(), true, true, false);

        TurnResult result = take(state, TurnCause.officerDefeated(PIRATE_OFFICER), setup(DEFENDER_WINS));

        AtlasOfficer loser = state.officer(PIRATE_OFFICER);
        assertTrue(resolved(result, IntentKind.CHALLENGE).succeeded());
        assertEquals(3, loser.renown());
        assertTrue(loser.lastChance());
        assertEquals(List.of(LossKind.BEATEN_BY_PLAYER), result.losses().stream().map(OfficerLoss::kind).toList());
        assertEquals(OfficerTurn.CHALLENGE_WON_HISTORY, OfficerText.latestEntry(state.officer(HEGEMONY_OFFICER)).event());
    }

    @Test
    void aSkirmishWinnerThePlayerBeatGainsNothingFromTheWinAndKeepsItsLastChanceMark() {
        AtlasState state = borderingTerritories();
        update(state, PIRATE_OFFICER, officer -> officer.withRenown(6));
        Intent challenge = Intent.challenge(PIRATE_OFFICER, HEGEMONY_OFFICER);
        declare(state, challenge);
        state.decideContest(challenge.encode(), true, false, true);

        TurnResult result = take(state, TurnCause.officerDefeated(PIRATE_OFFICER), setup(DEFENDER_WINS));

        AtlasOfficer winner = state.officer(PIRATE_OFFICER);
        assertTrue(resolved(result, IntentKind.CHALLENGE).succeeded());
        assertEquals(3, winner.renown());
        assertTrue(winner.lastChance());
        assertEquals(LossKind.LOST_CHALLENGE, lossOf(result, HEGEMONY_OFFICER).kind());
    }

    @Test
    void aSkirmishLoserThePlayerBeatKeepsItsRankAgainstALaterChallengeThatTurn() {
        AtlasState state = borderingTerritories();
        place(state, THIRD_OFFICER, "tritachyon", "commander", new AtlasCell(0, 2), new AtlasCell(0, 1));
        Intent skirmish = Intent.challenge(THIRD_OFFICER, HEGEMONY_OFFICER);
        declare(state, skirmish, Intent.challenge(PIRATE_OFFICER, HEGEMONY_OFFICER));
        state.decideContest(skirmish.encode(), true, true, false);

        take(state, TurnCause.forced(), setup(ATTACKER_WINS));

        assertEquals("commander", state.officer(HEGEMONY_OFFICER).rankId());
        assertEquals("lieutenant", state.officer(PIRATE_OFFICER).rankId());
    }

    @Test
    void aChallengeDecidedInASkirmishStandsWhenThePlayerThenBeatsItsWinner() {
        AtlasState state = borderingTerritories();
        update(state, HEGEMONY_OFFICER, officer -> officer.withRenown(50));
        update(state, PIRATE_OFFICER, officer -> officer.withRenown(0));
        Intent challenge = Intent.challenge(HEGEMONY_OFFICER, PIRATE_OFFICER);
        declare(state, challenge);
        state.decideContest(challenge.encode(), false, false, false);

        TurnResult result = take(state, TurnCause.officerDefeated(PIRATE_OFFICER), setup(ATTACKER_WINS));

        assertFalse(resolved(result, IntentKind.CHALLENGE).succeeded());
        assertEquals(LossKind.LOST_CHALLENGE, lossOf(result, HEGEMONY_OFFICER).kind());
        assertEquals(OfficerTurn.CHALLENGE_LOST_HISTORY, OfficerText.latestEntry(state.officer(HEGEMONY_OFFICER)).event());
        assertEquals("commander", state.officer(HEGEMONY_OFFICER).rankId());
        assertEquals(PIRATE_CENTRE, OfficerText.fledFrom(state.officer(PIRATE_OFFICER)));
        assertNull(state.decidedContest(challenge.encode()));
    }

    @Test
    void aFightStillOpenInTheRunStaysDeclaredForTheNextTurn() {
        AtlasState state = borderingTerritories();
        Intent challenge = Intent.challenge(HEGEMONY_OFFICER, PIRATE_OFFICER);
        declare(state, challenge);

        TurnResult result = take(state, TurnCause.forced(),
                setup(ATTACKER_WINS, IntentResolvers.ABSTRACT, PIRATE_BORDER, Set.of(HEGEMONY_OFFICER, PIRATE_OFFICER)));

        assertNull(resolved(result, IntentKind.CHALLENGE));
        assertTrue(OfficerTurn.decodeIntents(state.declaredIntents()).contains(challenge));
    }

    @Test
    void heldSystemsEarnRenownEachTurn() {
        AtlasState state = new AtlasState(SEED);
        place(state, HEGEMONY_OFFICER, "hegemony", "commander", HEGEMONY_CENTRE, new AtlasCell(1, 0), new AtlasCell(0, 1), new AtlasCell(-1, 0));
        TurnRules rules = new TurnRules(4, 6f, 50f, 0f, 0f, 1, 3, 2, 2, 50, 6, 2, 3, Map.of());

        take(state, TurnCause.forced(), setup(rules));

        assertEquals(2, state.officer(HEGEMONY_OFFICER).renown());
    }

    @Test
    void theConflictCapStopsPushesAndChallenges() {
        AtlasState state = crowdedBoard(SEED);
        TurnRules rules = new TurnRules(4, 6f, 50f, 6.25f, 10f, 1, 3, 2, 4, 50, 0, 2, 3, Map.of());
        for (int turn = 0; turn < 6; turn++) {
            take(state, TurnCause.forced(), setup(rules));
            assertTrue(OfficerTurn.decodeIntents(state.declaredIntents()).stream().noneMatch(intent -> intent.kind().isConflict()));
        }
    }

    @Test
    void onlyATargetedOfficerDeclaresADefence() {
        AtlasState state = borderingTerritories();
        boolean defended = false;
        for (int turn = 0; turn < 40; turn++) {
            take(state, TurnCause.forced(), setup(DEFENDER_WINS));
            List<Intent> declared = OfficerTurn.decodeIntents(state.declaredIntents());
            for (Intent defence : declared.stream().filter(intent -> intent.kind() == IntentKind.DEFEND).toList()) {
                assertTrue(declared.stream().anyMatch(other -> other.kind().isConflict()
                        && other.targetRecordId() == defence.officerRecordId()));
                defended = true;
            }
        }
        assertTrue(defended);
    }

    private static CarriedItem kernels(int count) {
        return new CarriedItem(RewardKind.CRAFTING_ITEM, "kernel", null, count);
    }

    private static CarriedItem wards(int count) {
        return new CarriedItem(RewardKind.CRAFTING_ITEM, "ward", null, count);
    }
}
