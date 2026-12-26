package exiledsector.skills.progression;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.EngagementResultForFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.FleetEncounterContext;
import com.fs.starfarer.api.ui.LabelAPI;
import exiledsector.effectsource.PlayerEngagementPipeline;
import exiledsector.effectsource.ShipTreeSync;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.TestTrees;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.awt.Color;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class CombatXpAwardTest {

    private static final float XP_PER_DEPLOYMENT_POINT = 2f;
    private static final float DESTROYED_DP = 40f;
    private static final float EARNED_XP = DESTROYED_DP * XP_PER_DEPLOYMENT_POINT;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private FleetDataAPI fleetData;
    private TextPanelAPI textPanel;
    private InteractionDialogAPI dialog;

    @BeforeEach
    void setUp() {
        game.luna().set(ShipLevelConfig.XP_PER_DEPLOYMENT_POINT_FIELD_ID, XP_PER_DEPLOYMENT_POINT);
        game.luna().set(ShipLevelConfig.XP_BASE_FIELD_ID, 10000);
        fleetData = game.playerFleetData();
        when(fleetData.getMembersListCopy()).thenReturn(List.of());

        dialog = mock(InteractionDialogAPI.class);
        textPanel = mock(TextPanelAPI.class);
        when(game.campaignUI().getCurrentInteractionDialog()).thenReturn(dialog);
        when(dialog.getTextPanel()).thenReturn(textPanel);

        when(game.settings().getColor("buttonShortcut")).thenReturn(Color.YELLOW);
        when(game.settings().getColor("textFriendColor")).thenReturn(Color.GREEN);
        FactionAPI playerFaction = mock(FactionAPI.class);
        when(playerFaction.getBaseUIColor()).thenReturn(Color.CYAN);
        when(game.sector().getPlayerFaction()).thenReturn(playerFaction);
    }

    private static void syncTreesThenAwardXp(EngagementResultAPI result) {
        new PlayerEngagementPipeline(Map.of(
                PlayerEngagementPipeline.Stage.SYNC_TREES, engagement -> ShipTreeSync.afterPlayerEngagement(Global.getSector().getPlayerFleet()),
                PlayerEngagementPipeline.Stage.AWARD_XP, CombatXpAward::award)).reportPlayerEngagement(result);
    }

    @Test
    void levelledShipsAreMarkedForAStatRebuildSoTheirReserveFollowsTheNewFreeNodes() {
        game.luna().set(ShipLevelConfig.XP_BASE_FIELD_ID, 30);
        FleetMemberAPI levelling = member("ship-a");
        when(fleetData.getMembersListCopy()).thenReturn(List.of(levelling));

        syncTreesThenAwardXp(engagement(true, 40f));

        verify(levelling).setStatUpdateNeeded(true);
        verify(fleetData).setSyncNeeded();
    }

    private static FleetMemberAPI member(String id) {
        return member(id, TestVariant.variant().hullSpec(TestHullSpec.hullSpec().hullName("Wolf").build()).mods(SkillTreeHullMod.ID).build());
    }

    private static FleetMemberAPI member(String id, ShipVariantAPI variant) {
        return TestMember.member(id).shipName("ISS " + id).variant(variant).build();
    }

    private static EngagementResultAPI engagement(boolean playerWon, float enemyDpDestroyed) {
        EngagementResultAPI result = mock(EngagementResultAPI.class);
        EngagementResultForFleetAPI enemy = mock(EngagementResultForFleetAPI.class);
        FleetMemberAPI destroyed = TestMember.member().deploymentPoints(enemyDpDestroyed).build();
        when(enemy.getDestroyed()).thenReturn(List.of(destroyed));
        when(result.didPlayerWin()).thenReturn(playerWon);
        if (playerWon) {
            when(result.getLoserResult()).thenReturn(enemy);
        } else {
            when(result.getWinnerResult()).thenReturn(enemy);
        }
        return result;
    }

    @Test
    void awardsEveryFleetMemberXpForEnemyDeploymentPointsDestroyed() {
        List<FleetMemberAPI> members = List.of(member("ship-a"), member("ship-b"));
        when(fleetData.getMembersListCopy()).thenReturn(members);

        syncTreesThenAwardXp(engagement(true, 40f));

        assertEquals(EARNED_XP, ShipSkillDataManager.get("ship-a").getXp());
        assertEquals(EARNED_XP, ShipSkillDataManager.get("ship-b").getXp());
    }

    @Test
    void withTheTreeSwitchedOffNoShipEarnsXp() {
        List<FleetMemberAPI> members = List.of(member("ship-a"));
        when(fleetData.getMembersListCopy()).thenReturn(members);
        SkillTreeSetting.setEnabledForTests(false);

        syncTreesThenAwardXp(engagement(true, 40f));

        assertEquals(0f, ShipSkillDataManager.get("ship-a").getXp());
    }

    @Test
    void countsDisabledEnemyShipsAlongsideDestroyedOnes() {
        List<FleetMemberAPI> members = List.of(member("ship-a"));
        when(fleetData.getMembersListCopy()).thenReturn(members);
        EngagementResultAPI result = engagement(true, 40f);
        List<FleetMemberAPI> disabledShips = List.of(TestMember.member().deploymentPoints(15f).build());
        when(result.getLoserResult().getDisabled()).thenReturn(disabledShips);

        syncTreesThenAwardXp(result);

        assertEquals((DESTROYED_DP + 15f) * XP_PER_DEPLOYMENT_POINT, ShipSkillDataManager.get("ship-a").getXp());
    }

    @Test
    void appliesTheLossMultiplierWhenThePlayerLost() {
        List<FleetMemberAPI> members = List.of(member("ship-a"));
        when(fleetData.getMembersListCopy()).thenReturn(members);

        syncTreesThenAwardXp(engagement(false, 40f));

        assertEquals(EARNED_XP * ShipLevelConfig.DEFAULT_XP_LOSS_MULTIPLIER, ShipSkillDataManager.get("ship-a").getXp());
        verify(textPanel).addPara(eq("%s"), (Color) any(), (Color) any(), contains("reduced because the battle was lost"));
    }

    @Test
    void aCapturedNpcShipThatFightsAgainBeforeItsTreeIsAdoptedStillKeepsTheTree() {
        game.luna().set(ShipLevelConfig.XP_BASE_FIELD_ID, 10000);
        TestTrees.node("root_1", TestTrees.type("root", "Root", SkillTier.ROOT).build());
        TestTrees.node("a_1", TestTrees.type("a", "A", SkillTier.SMALL).build(), "root_1");
        ShipVariantAPI variant = TestVariant.variant().tags("exiledSector_npcTree|bulwark|3|root_1,a_1").build();
        FleetMemberAPI captured = member("captured", variant);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(captured));

        syncTreesThenAwardXp(engagement(true, 40f));

        ShipSkillData data = ShipSkillDataManager.get("captured");
        assertEquals(List.of("root_1", "a_1"), List.copyOf(data.getAllocatedNodeIds()));
        assertEquals(3, data.getLevel());
        assertTrue(variant.getTags().isEmpty());
        verify(textPanel, never()).addPara(eq("%s"), (Color) any(), (Color) any(), contains("reached level"));
    }

    @Test
    void awardsXpForAutoresolvedPursuitsWhichCarryNoCombatData() {
        List<FleetMemberAPI> members = List.of(member("ship-a"));
        when(fleetData.getMembersListCopy()).thenReturn(members);
        EngagementResultAPI autoresolvedPursuit = engagement(true, 40f);
        when(autoresolvedPursuit.getLastCombatDamageData()).thenReturn(null);

        syncTreesThenAwardXp(autoresolvedPursuit);

        assertEquals(EARNED_XP, ShipSkillDataManager.get("ship-a").getXp());
        verify(textPanel).addPara(eq("%s"), (Color) any(), (Color) any(), contains(String.valueOf((int) EARNED_XP)));
    }

    @Test
    void writesTheXpEarnedAndAnyLevelUpsToThePostBattleReport() {
        game.luna().set(ShipLevelConfig.XP_BASE_FIELD_ID, 30);
        List<FleetMemberAPI> members = List.of(member("ship-a"));
        when(fleetData.getMembersListCopy()).thenReturn(members);
        LabelAPI label = mock(LabelAPI.class);
        when(textPanel.addPara(anyString(), (Color) any(), (Color) any(), any(String[].class))).thenReturn(label);

        syncTreesThenAwardXp(engagement(true, 40f));

        assertTrue(ShipSkillDataManager.get("ship-a").getLevel() >= 1);
        verify(textPanel).addPara(eq("%s"), (Color) any(), (Color) any(), contains(String.valueOf((int) EARNED_XP)));
        verify(textPanel).addPara(eq("%s"), (Color) any(), (Color) any(), contains("reached level"));
    }

    private void oneShipFleetThatWontLevelUp() {
        game.luna().set(ShipLevelConfig.XP_BASE_FIELD_ID, 10000);
        List<FleetMemberAPI> members = List.of(member("ship-a"));
        when(fleetData.getMembersListCopy()).thenReturn(members);
    }

    private void encounterWithDifficulty(Object context) {
        InteractionDialogPlugin plugin = mock(InteractionDialogPlugin.class);
        when(plugin.getContext()).thenReturn(context);
        when(dialog.getPlugin()).thenReturn(plugin);
    }

    private static FleetEncounterContext encounterContext(float difficulty, boolean computed) {
        FleetEncounterContext context = mock(FleetEncounterContext.class);
        when(context.getDifficulty()).thenReturn(difficulty);
        when(context.isComputedDifficulty()).thenReturn(computed);
        return context;
    }

    record DifficultyCase(String scenario, Supplier<Object> context, Float strength, Float cap, boolean won, float destroyedDp,
            float difficultyMultiplier, String reportFragment) {
        @Override
        public String toString() {
            return scenario;
        }
    }

    static Stream<DifficultyCase> difficultyCases() {
        return Stream.of(
                new DifficultyCase("vanilla's battle difficulty multiplies the XP and is reported", () -> encounterContext(2f, true), 1f, null,
                        true, DESTROYED_DP, 2f, "Includes +100% for the overall battle difficulty."),
                new DifficultyCase("a lost battle applies both the loss and difficulty multipliers", () -> encounterContext(3f, true), 1f, null,
                        false, DESTROYED_DP, 3f, "Includes +200%"),
                new DifficultyCase("a fractional difficulty is applied exactly and reported to the nearest percent", () -> encounterContext(1.234f, true),
                        1f, null, true, DESTROYED_DP, 1.234f, "Includes +23%"),
                new DifficultyCase("a fight that earned no XP does not advertise a difficulty bonus", () -> encounterContext(4f, true), 1f, null,
                        true, 0f, 4f, null),
                new DifficultyCase("an easier battle never reduces the XP", () -> encounterContext(0.4f, true), 1f, null, true, DESTROYED_DP, 1f, null),
                new DifficultyCase("an uncomputed difficulty gives no bonus", () -> encounterContext(4f, false), 1f, null, true, DESTROYED_DP, 1f, null),
                new DifficultyCase("a non-vanilla encounter context gives no bonus", Object::new, 1f, null, true, DESTROYED_DP, 1f, null),
                new DifficultyCase("by default battle difficulty adds no XP", () -> encounterContext(3f, true), null, null, true, DESTROYED_DP, 1f, null),
                new DifficultyCase("the strength setting scales only the bonus above one", () -> encounterContext(3f, true), 0.5f, 6f,
                        true, DESTROYED_DP, 2f, "Includes +100%"),
                new DifficultyCase("the max multiplier setting caps the bonus", () -> encounterContext(5f, true), 1f, 2f,
                        true, DESTROYED_DP, 2f, "Includes +100%"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("difficultyCases")
    void battleDifficultyScalesTheXpByTheSettingsAndReportsAnyBonus(DifficultyCase difficultyCase) {
        oneShipFleetThatWontLevelUp();
        if (difficultyCase.strength() != null) {
            game.luna().set(ShipLevelConfig.XP_DIFFICULTY_STRENGTH_FIELD_ID, difficultyCase.strength());
        }
        if (difficultyCase.cap() != null) {
            game.luna().set(ShipLevelConfig.XP_DIFFICULTY_MAX_MULTIPLIER_FIELD_ID, difficultyCase.cap());
        }
        encounterWithDifficulty(difficultyCase.context().get());

        syncTreesThenAwardXp(engagement(difficultyCase.won(), difficultyCase.destroyedDp()));

        float lossMultiplier = difficultyCase.won() ? 1f : ShipLevelConfig.DEFAULT_XP_LOSS_MULTIPLIER;
        assertEquals(difficultyCase.destroyedDp() * XP_PER_DEPLOYMENT_POINT * lossMultiplier * difficultyCase.difficultyMultiplier(),
                ShipSkillDataManager.get("ship-a").getXp(), 1e-3f);
        if (difficultyCase.reportFragment() == null) {
            verify(textPanel, never()).addPara(eq("%s"), (Color) any(), (Color) any(), contains("battle difficulty"));
        } else {
            verify(textPanel).addPara(eq("%s"), (Color) any(), (Color) any(), contains(difficultyCase.reportFragment()));
        }
    }
}
