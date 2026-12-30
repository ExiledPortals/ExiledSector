package exiledsector.effects;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.EngagementResultForFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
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
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
}
