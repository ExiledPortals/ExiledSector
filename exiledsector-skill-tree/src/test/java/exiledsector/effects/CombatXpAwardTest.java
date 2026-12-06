package exiledsector.effects;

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
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.TestTrees;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.awt.Color;
import java.util.List;
import java.util.Map;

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

class CombatXpAwardTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private FleetDataAPI fleetData;
    private TextPanelAPI textPanel;
    private InteractionDialogAPI dialog;

    @BeforeEach
    void setUp() {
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

        assertEquals(40f, ShipSkillDataManager.get("ship-a").getXp());
        assertEquals(40f, ShipSkillDataManager.get("ship-b").getXp());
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

        assertEquals(55f, ShipSkillDataManager.get("ship-a").getXp());
    }

    @Test
    void appliesTheLossMultiplierWhenThePlayerLost() {
        List<FleetMemberAPI> members = List.of(member("ship-a"));
        when(fleetData.getMembersListCopy()).thenReturn(members);

        syncTreesThenAwardXp(engagement(false, 40f));

        assertEquals(40f * ShipLevelConfig.DEFAULT_XP_LOSS_MULTIPLIER, ShipSkillDataManager.get("ship-a").getXp());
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

        assertEquals(40f, ShipSkillDataManager.get("ship-a").getXp());
        verify(textPanel).addPara(eq("%s"), (Color) any(), (Color) any(), contains("40"));
    }

    @Test
    void writesTheXpEarnedAndAnyLevelUpsToThePostBattleReport() {
        game.luna().set(ShipLevelConfig.XP_BASE_FIELD_ID, 30);
        List<FleetMemberAPI> members = List.of(member("ship-a"));
        when(fleetData.getMembersListCopy()).thenReturn(members);
        LabelAPI label = mock(LabelAPI.class);
        when(textPanel.addPara(anyString(), (Color) any(), (Color) any(), any(String[].class))).thenReturn(label);

        syncTreesThenAwardXp(engagement(true, 40f));

        ShipSkillData data = ShipSkillDataManager.get("ship-a");
        assertTrue(data.getLevel() >= 1);
        verify(textPanel).addPara("%s", Color.CYAN, Color.CYAN, "ExiledSector skill tree");
        verify(textPanel).addPara(eq("%s"), (Color) any(), (Color) any(),
                eq("Every ship in your fleet earned 40 XP from 40 enemy deployment points destroyed or disabled."));
        verify(label).setHighlight("40", "40");
        verify(label).setHighlightColors(Color.YELLOW, Color.YELLOW);
        verify(textPanel).addPara(eq("%s"), eq(Color.GREEN), eq(Color.GREEN), contains("ISS ship-a (Wolf-class) reached level"));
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

    @Test
    void vanillasBattleDifficultyMultipliesTheXpAndIsReported() {
        oneShipFleetThatWontLevelUp();
        vanillaDifficultyBonusOn();
        encounterWithDifficulty(encounterContext(2f, true));

        syncTreesThenAwardXp(engagement(true, 40f));

        assertEquals(80f, ShipSkillDataManager.get("ship-a").getXp());
        verify(textPanel).addPara(eq("%s"), (Color) any(), (Color) any(),
                eq("Includes +100% for the overall battle difficulty."));
    }

    @Test
    void aLostBattleAppliesBothTheLossAndDifficultyMultipliers() {
        oneShipFleetThatWontLevelUp();
        vanillaDifficultyBonusOn();
        encounterWithDifficulty(encounterContext(3f, true));

        syncTreesThenAwardXp(engagement(false, 40f));

        assertEquals(40f * ShipLevelConfig.DEFAULT_XP_LOSS_MULTIPLIER * 3f, ShipSkillDataManager.get("ship-a").getXp());
        verify(textPanel).addPara(eq("%s"), (Color) any(), (Color) any(), contains("Includes +200%"));
    }

    @Test
    void aFractionalDifficultyIsAppliedExactlyAndReportedToTheNearestPercent() {
        oneShipFleetThatWontLevelUp();
        vanillaDifficultyBonusOn();
        encounterWithDifficulty(encounterContext(1.234f, true));

        syncTreesThenAwardXp(engagement(true, 40f));

        assertEquals(40f * 1.234f, ShipSkillDataManager.get("ship-a").getXp(), 1e-4f);
        verify(textPanel).addPara(eq("%s"), (Color) any(), (Color) any(), contains("Includes +23%"));
    }

    @Test
    void aFightThatEarnedNoXpDoesNotAdvertiseADifficultyBonus() {
        oneShipFleetThatWontLevelUp();
        vanillaDifficultyBonusOn();
        encounterWithDifficulty(encounterContext(4f, true));

        syncTreesThenAwardXp(engagement(true, 0f));

        assertEquals(0f, ShipSkillDataManager.get("ship-a").getXp());
        verify(textPanel, never()).addPara(eq("%s"), (Color) any(), (Color) any(), contains("battle difficulty"));
    }

    @Test
    void anEasierBattleNeverReducesTheXp() {
        oneShipFleetThatWontLevelUp();
        vanillaDifficultyBonusOn();
        encounterWithDifficulty(encounterContext(0.4f, true));

        syncTreesThenAwardXp(engagement(true, 40f));

        assertEquals(40f, ShipSkillDataManager.get("ship-a").getXp());
        verify(textPanel, never()).addPara(eq("%s"), (Color) any(), (Color) any(), contains("battle difficulty"));
    }

    @Test
    void anUncomputedOrNonVanillaEncounterContextGivesNoBonus() {
        oneShipFleetThatWontLevelUp();
        vanillaDifficultyBonusOn();

        encounterWithDifficulty(encounterContext(4f, false));
        syncTreesThenAwardXp(engagement(true, 40f));
        encounterWithDifficulty(new Object());
        syncTreesThenAwardXp(engagement(true, 40f));

        assertEquals(80f, ShipSkillDataManager.get("ship-a").getXp());
        verify(textPanel, never()).addPara(eq("%s"), (Color) any(), (Color) any(), contains("battle difficulty"));
    }

    private void vanillaDifficultyBonusOn() {
        game.luna().set(ShipLevelConfig.XP_DIFFICULTY_STRENGTH_FIELD_ID, 1f);
    }

    @Test
    void byDefaultBattleDifficultyAddsNoXp() {
        oneShipFleetThatWontLevelUp();
        encounterWithDifficulty(encounterContext(3f, true));

        syncTreesThenAwardXp(engagement(true, 40f));

        assertEquals(40f, ShipSkillDataManager.get("ship-a").getXp());
        verify(textPanel, never()).addPara(eq("%s"), (Color) any(), (Color) any(), contains("battle difficulty"));
    }

    private float xpWithDifficultySettings(float difficulty, float strength, float cap) {
        oneShipFleetThatWontLevelUp();
        game.luna().set(ShipLevelConfig.XP_DIFFICULTY_STRENGTH_FIELD_ID, strength);
        game.luna().set(ShipLevelConfig.XP_DIFFICULTY_MAX_MULTIPLIER_FIELD_ID, cap);
        encounterWithDifficulty(encounterContext(difficulty, true));

        syncTreesThenAwardXp(engagement(true, 40f));

        return ShipSkillDataManager.get("ship-a").getXp();
    }

    @Test
    void theStrengthSettingScalesOnlyTheBonusAboveOne() {
        assertEquals(80f, xpWithDifficultySettings(3f, 0.5f, 6f));
    }

    @Test
    void theMaxMultiplierSettingCapsTheBonus() {
        assertEquals(80f, xpWithDifficultySettings(5f, 1f, 2f));
    }
}
