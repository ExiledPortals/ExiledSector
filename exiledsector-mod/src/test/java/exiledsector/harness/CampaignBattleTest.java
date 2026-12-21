package exiledsector.harness;

import com.fs.starfarer.api.FactoryAPI;
import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.combat.BattleCreationContext;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatFleetManagerAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.fleet.FleetGoal;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.RepairTrackerAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.mission.FleetSide;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestShip;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CampaignBattleTest {

    private static final float STARTING_COMMAND_POINTS = 3f;
    private static final long MAP_SEED = 77L;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final LocationAPI location = mock(LocationAPI.class);
    private FleetMemberAPI playerFrigate;
    private FleetMemberAPI playerCapital;
    private RepairTrackerAPI capitalRepairs;
    private RepairTrackerAPI frigateRepairs;
    private CampaignFleetAPI playerFleet;
    private CampaignFleetAPI pipelineFleet;
    private CampaignFleetAPI vanillaFleet;
    private BattleAPI battle;
    private MutableStat playerCommandPoints;
    private MutableStat enemyCommandPoints;

    @BeforeEach
    void setUp() {
        playerFrigate = TestMember.member("frigate").hullId("wolf").deploymentPoints(5f).build();
        playerCapital = TestMember.member("capital").hullId("onslaught").deploymentPoints(40f).flagship().build();
        capitalRepairs = trackedRepairs(playerCapital);
        frigateRepairs = trackedRepairs(playerFrigate);
        game.global().when(Global::getCurrentState).thenReturn(GameState.CAMPAIGN);
        playerFleet = TestFleet.fleet().player().members(playerCapital, playerFrigate).build();
        when(playerFleet.getContainingLocation()).thenReturn(location);
        when(game.sector().getPlayerFleet()).thenReturn(playerFleet);
        pipelineFleet = npcFleet("pipeline");
        vanillaFleet = npcFleet("vanilla");
        HarnessNpcFleet.remember(HarnessNpcFleet.Kind.PIPELINE, pipelineFleet);
        HarnessNpcFleet.remember(HarnessNpcFleet.Kind.VANILLA, vanillaFleet);
        when(game.settings().getFloat(HarnessBattle.COMMAND_POINTS_SETTING)).thenReturn(STARTING_COMMAND_POINTS);
        playerCommandPoints = new MutableStat(STARTING_COMMAND_POINTS);
        playerCommandPoints.modifyFlat("skill_tactical_drills", 2f);
        enemyCommandPoints = new MutableStat(STARTING_COMMAND_POINTS);
        battle = mock(BattleAPI.class);
        when(battle.getSideOne()).thenReturn(List.of(playerFleet));
        CampaignFleetAPI playerCombined = combined(playerCommandPoints);
        CampaignFleetAPI enemyCombined = combined(enemyCommandPoints);
        when(battle.getPlayerCombined()).thenReturn(playerCombined);
        when(battle.getNonPlayerCombined()).thenReturn(enemyCombined);
        FactoryAPI factory = mock(FactoryAPI.class);
        when(factory.createBattle(any(), any())).thenReturn(battle);
        game.global().when(Global::getFactory).thenReturn(factory);
    }

    private static RepairTrackerAPI trackedRepairs(FleetMemberAPI member) {
        RepairTrackerAPI repairs = mock(RepairTrackerAPI.class);
        when(member.getRepairTracker()).thenReturn(repairs);
        return repairs;
    }

    private CampaignFleetAPI npcFleet(String name) {
        CampaignFleetAPI npcFleet = TestFleet.fleet().name(name).members(TestMember.create()).build();
        when(npcFleet.getContainingLocation()).thenReturn(location);
        return npcFleet;
    }

    private static CampaignFleetAPI combined(MutableStat commandPoints) {
        MutableCharacterStatsAPI commanderStats = mock(MutableCharacterStatsAPI.class);
        when(commanderStats.getCommandPoints()).thenReturn(commandPoints);
        CampaignFleetAPI combinedFleet = TestFleet.of();
        when(combinedFleet.getCommanderStats()).thenReturn(commanderStats);
        return combinedFleet;
    }

    private static CampaignBattleStep.Options options(CampaignBattleStep.PipelineSide pipelineSide) {
        return new CampaignBattleStep.Options(pipelineSide, MAP_SEED, true, false, CampaignBattleStep.DEFAULT_START_SECONDS);
    }

    private HarnessBattle begin(CampaignBattleStep.PipelineSide pipelineSide) {
        boolean pipelineAllied = pipelineSide == CampaignBattleStep.PipelineSide.ALLY;
        return HarnessBattle.begin(playerFleet, pipelineAllied ? pipelineFleet : vanillaFleet, pipelineAllied ? vanillaFleet : pipelineFleet, options(pipelineSide));
    }

    @Test
    void theBattleSeedsItsMapPutsTheAllyBesideThePlayerAndPinsBothSidesToTheStartingCommandPoints() throws Exception {
        HarnessBattle harnessBattle = begin(CampaignBattleStep.PipelineSide.ALLY);

        verify(Global.getFactory()).createBattle(playerFleet, vanillaFleet);
        assertEquals(MAP_SEED, vanillaFleet.getMemoryWithoutUpdate().getLong(MemFlags.SALVAGE_SEED));
        verify(battle).join(pipelineFleet, BattleAPI.BattleSide.ONE);
        verify(battle).genCombined();
        assertEquals(STARTING_COMMAND_POINTS, playerCommandPoints.getModifiedValue(), 1e-4);
        assertEquals(STARTING_COMMAND_POINTS, enemyCommandPoints.getModifiedValue(), 1e-4);
        verify(capitalRepairs).setMothballed(true);
        verify(frigateRepairs, never()).setMothballed(true);
        assertSame(harnessBattle, HarnessBattle.open());
        JSONObject setup = harnessBattle.toJson();
        assertEquals("ally", setup.getString("pipelineSide"));
        assertEquals(MAP_SEED, setup.getLong("mapSeed"));
        assertTrue(setup.getBoolean("forceObjectivesOnMap"));
        assertFalse(setup.getBoolean("aiRetreatAllowed"));
        assertEquals(3, setup.getInt("commandPoints"));
        assertEquals("wolf", setup.getString("playerShip"));
    }

    @Test
    void theReverseOrientationMakesThePipelineFleetTheEnemyAndTheTwinTheAlly() {
        begin(CampaignBattleStep.PipelineSide.ENEMY);

        verify(Global.getFactory()).createBattle(playerFleet, pipelineFleet);
        verify(battle).join(vanillaFleet, BattleAPI.BattleSide.ONE);
        assertEquals(MAP_SEED, pipelineFleet.getMemoryWithoutUpdate().getLong(MemFlags.SALVAGE_SEED));
    }

    @Test
    void finishingTheBattleOnceUndoesEverythingTheBattleChanged() {
        HarnessBattle harnessBattle = begin(CampaignBattleStep.PipelineSide.ALLY);

        harnessBattle.finish();
        when(battle.isDone()).thenReturn(true);
        HarnessBattle.finishOpen();
        harnessBattle.finish();

        verify(battle).finish(BattleAPI.BattleSide.NO_JOIN, false);
        verify(capitalRepairs).setMothballed(false);
        assertEquals(5f, playerCommandPoints.getModifiedValue(), 1e-4);
        assertEquals(STARTING_COMMAND_POINTS, enemyCommandPoints.getModifiedValue(), 1e-4);
        assertNull(HarnessBattle.open());
    }

    @Test
    void theDialogStartsTheBattleOnceItIsOpenAndFinishesItBeforeDismissingItself() {
        HarnessBattle harnessBattle = begin(CampaignBattleStep.PipelineSide.ALLY);
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        AtomicReference<HarnessBattleDialog> opened = new AtomicReference<>();
        when(game.campaignUI().showInteractionDialog(any(), eq(playerFleet))).thenAnswer(call -> {
            opened.set(call.getArgument(0));
            return true;
        });

        assertTrue(harnessBattle.openDialog(game.campaignUI(), playerFleet));
        assertFalse(harnessBattle.startWhenDialogReady());
        opened.get().init(dialog);
        assertTrue(harnessBattle.startWhenDialogReady());
        assertFalse(harnessBattle.startWhenDialogReady());
        opened.get().backFromEngagement(null);

        ArgumentCaptor<BattleCreationContext> context = ArgumentCaptor.forClass(BattleCreationContext.class);
        verify(dialog).startBattle(context.capture());
        assertSame(battle.getPlayerCombined(), context.getValue().getPlayerFleet());
        assertSame(battle.getNonPlayerCombined(), context.getValue().getOtherFleet());
        assertEquals(FleetGoal.ATTACK, context.getValue().getPlayerGoal());
        assertEquals(FleetGoal.ATTACK, context.getValue().getOtherGoal());
        assertTrue(context.getValue().forceObjectivesOnMap);
        assertFalse(context.getValue().aiRetreatAllowed);
        assertEquals(3, context.getValue().getPlayerCommandPoints());
        InOrder finishThenDismiss = inOrder(battle, dialog);
        finishThenDismiss.verify(battle).finish(BattleAPI.BattleSide.NO_JOIN, false);
        finishThenDismiss.verify(dialog).dismiss();
        assertTrue(harnessBattle.finishedByDialog());
        assertNull(HarnessBattle.open());
    }

    @Test
    void theStepOpensTheBattleDialogFromTheCampaignAndRefusesWhenItsFleetsAreGone() throws Throwable {
        when(game.campaignUI().showInteractionDialog(any(), eq(playerFleet))).thenReturn(true);
        CampaignBattleStep step = new CampaignBattleStep(options(CampaignBattleStep.PipelineSide.ALLY));

        StepOutcome opening = step.advance(HarnessStepsTest.context(new HarnessLog(), 0, 0f));

        assertFalse(opening.finished(), opening.detail());
        verify(battle).join(pipelineFleet, BattleAPI.BattleSide.ONE);
        HarnessBattle.finishOpen();
        when(vanillaFleet.getContainingLocation()).thenReturn(null);
        StepOutcome refused = new CampaignBattleStep(options(CampaignBattleStep.PipelineSide.ALLY)).advance(HarnessStepsTest.context(new HarnessLog(), 0, 0f));
        assertTrue(refused.finished() && !refused.passed());
        assertTrue(refused.detail().contains("isn't beside the player fleet"), refused.detail());
    }

    @Test
    void aRefusedDialogFinishesTheBattleItJustBuilt() throws Throwable {
        game.campaignUI();

        StepOutcome outcome = new CampaignBattleStep(options(CampaignBattleStep.PipelineSide.ALLY)).advance(HarnessStepsTest.context(new HarnessLog(), 0, 0f));

        assertTrue(outcome.finished() && !outcome.passed());
        verify(battle).finish(BattleAPI.BattleSide.NO_JOIN, false);
        verify(capitalRepairs).setMothballed(false);
        assertNull(HarnessBattle.open());
    }

    @Test
    void thePlayersKeptShipIsSidelinedIfItEverDeploys() {
        HarnessBattle harnessBattle = begin(CampaignBattleStep.PipelineSide.ALLY);
        CombatEngineAPI engine = game.engine();
        CombatFleetManagerAPI playerSide = mock(CombatFleetManagerAPI.class);
        when(engine.getFleetManager(FleetSide.PLAYER)).thenReturn(playerSide);

        assertFalse(harnessBattle.sidelineDeployedPlayerShip(engine));
        ShipAPI deployedFrigate = TestShip.ship().owner(CombatShips.PLAYER_SIDE).build();
        when(playerSide.getShipFor(playerFrigate)).thenReturn(deployedFrigate);

        assertTrue(harnessBattle.sidelineDeployedPlayerShip(engine));
        assertFalse(harnessBattle.sidelineDeployedPlayerShip(engine));
        assertTrue(SpawnFleetStep.isSidelined(deployedFrigate));
        assertTrue(harnessBattle.describePlayerShip().contains("sidelined"));
    }

    @Test
    void theSmallestShipStaysWithTheFlagshipWinningATie() {
        FleetMemberAPI flagshipFrigate = TestMember.member("flag").deploymentPoints(5f).flagship().build();

        assertSame(playerFrigate, PlayerFleetBench.smallest(List.of(playerCapital, playerFrigate)));
        assertSame(flagshipFrigate, PlayerFleetBench.smallest(List.of(playerFrigate, flagshipFrigate)));
    }

    @Test
    void aPinnedStatReadsThePinnedValueThroughPercentModsAndLetsGoCleanly() {
        MutableStat commandPoints = new MutableStat(3f);
        commandPoints.modifyFlat("skill", 2f);
        commandPoints.modifyPercent("doctrine", 50f);

        CommandPointPin pin = CommandPointPin.pin(commandPoints, 3f);

        assertEquals(3f, commandPoints.getModifiedValue(), 1e-4);
        pin.release();
        assertEquals(6.5f, commandPoints.getModifiedValue(), 1e-4);
    }

    private AtomicBoolean trackedCampaignPause(boolean paused) {
        AtomicBoolean campaignPaused = new AtomicBoolean(paused);
        when(game.sector().isPaused()).thenAnswer(call -> campaignPaused.get());
        doAnswer(call -> {
            campaignPaused.set(call.getArgument(0));
            return null;
        }).when(game.sector()).setPaused(anyBoolean());
        return campaignPaused;
    }

    @Test
    void endBattleEndsTheCombatAndPassesOnceTheDialogHasFinishedTheBattleWithTheCampaignPausedAgain() throws Throwable {
        AtomicBoolean campaignPaused = trackedCampaignPause(true);
        HarnessBattle harnessBattle = begin(CampaignBattleStep.PipelineSide.ALLY);
        CombatEngineAPI engine = game.engine();
        when(engine.getTimeMult()).thenReturn(new MutableStat(1f));
        AtomicReference<FleetSide> endedFor = new AtomicReference<>();
        doAnswer(call -> {
            endedFor.set(call.getArgument(1));
            return null;
        }).when(engine).endCombat(anyFloat(), any(FleetSide.class));
        EndBattleStep step = new EndBattleStep();

        assertFalse(step.advance(HarnessStepsTest.context(new HarnessLog(), 0, 0f)).finished());
        assertEquals(FleetSide.PLAYER, endedFor.get());
        harnessBattle.finishFromDialog();
        campaignPaused.set(false);
        game.global().when(Global::getCurrentState).thenReturn(GameState.CAMPAIGN);
        StepOutcome ended = step.advance(HarnessStepsTest.context(new HarnessLog(), 1, 0f));

        assertTrue(ended.passed(), ended.detail());
        assertEquals("the battle dialog finished the battle and closed, with the campaign paused as before the battle", ended.detail());
        assertTrue(campaignPaused.get());
    }

    @Test
    void endBattleFinishesAStrandedBattleItselfAndFails() throws Throwable {
        begin(CampaignBattleStep.PipelineSide.ALLY);
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        when(game.campaignUI().getCurrentInteractionDialog()).thenReturn(dialog);
        EndBattleStep step = new EndBattleStep();
        StepOutcome outcome = StepOutcome.RUNNING;

        for (int frame = 0; frame < EndBattleStep.DIALOG_GRACE_FRAMES && !outcome.finished(); frame++) {
            outcome = step.advance(HarnessStepsTest.context(new HarnessLog(), frame, 0f));
        }

        assertTrue(outcome.finished() && !outcome.passed());
        InOrder finishThenDismiss = inOrder(battle, dialog);
        finishThenDismiss.verify(battle).finish(BattleAPI.BattleSide.NO_JOIN, false);
        finishThenDismiss.verify(dialog).dismiss();
    }

    @Test
    void clearFleetsWaitsForTheBattleToBeFinished() throws Throwable {
        begin(CampaignBattleStep.PipelineSide.ALLY);

        StepOutcome outcome = new ClearFleetsStep(0f).advance(HarnessStepsTest.context(new HarnessLog(), 0, 0f));

        assertTrue(outcome.finished() && !outcome.passed());
        verify(location, never()).getFleets();
    }

    @Test
    void theTeardownFinishesAnOpenBattleBeforeClosingItsDialog() {
        begin(CampaignBattleStep.PipelineSide.ALLY);
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        when(game.campaignUI().getCurrentInteractionDialog()).thenReturn(dialog);

        assertTrue(SuiteSteps.TeardownStep.finishBattleAndCloseDialog(game.sector()));

        InOrder finishThenDismiss = inOrder(battle, dialog);
        finishThenDismiss.verify(battle).finish(BattleAPI.BattleSide.NO_JOIN, false);
        finishThenDismiss.verify(dialog).dismiss();
        verify(capitalRepairs).setMothballed(false);
        assertNull(HarnessBattle.open());
    }
}
