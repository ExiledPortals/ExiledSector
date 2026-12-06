package exiledsector.items.hull;

import exiledsector.charts.StarChartSettings;
import exiledsector.items.ItemUnlock;
import exiledsector.skills.ShipSkillData;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.awt.Color;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StarChartProgressPointsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() {
        when(game.settings().getColor(anyString())).thenReturn(Color.GREEN);
        game.campaignUI();
        HullUpgradePoints.install();
        game.luna().set(HullUpgradesSetting.POINTS_FIELD_ID, HullUpgradesSetting.STAR_CHART_PROGRESS);
        HullUpgradesSetting.reloadSettings();
    }

    @Test
    void everyPlayerShipFollowsTheHighestClearedTierAndStoredPointsDoNotCount() {
        ShipSkillData freshShip = new ShipSkillData();
        ShipSkillData schematicShip = new ShipSkillData();
        schematicShip.setStoredHullUpgradePoints(5);

        List<Integer> tierSteps = HullUpgradePoints.CHART_TIER_STEPS;
        int startingPoints = HullUpgradePoints.STARTING_POINTS;

        assertTrue(HullUpgradePoints.chartsEnabled());
        assertEquals(startingPoints, HullUpgradePoints.of(freshShip));
        ItemUnlock.recordChartCleared(game.sector(), tierSteps.get(1) - 1);
        assertEquals(startingPoints + 1, HullUpgradePoints.of(freshShip));
        assertEquals(startingPoints + 1, HullUpgradePoints.of(schematicShip));
        ItemUnlock.recordChartCleared(game.sector(), tierSteps.get(1));
        assertEquals(startingPoints + 2, HullUpgradePoints.of(freshShip));
        ItemUnlock.recordChartCleared(game.sector(), tierSteps.get(2));
        assertEquals(startingPoints + 3, HullUpgradePoints.of(schematicShip));
        assertEquals(5, schematicShip.getStoredHullUpgradePoints());
    }

    @Test
    void aClearThatRaisesThePointsSaysSoAndOneThatDoesNotStaysQuiet() {
        List<Integer> tierSteps = HullUpgradePoints.CHART_TIER_STEPS;
        ItemUnlock.recordChartCleared(game.sector(), tierSteps.get(0) - 1);
        verify(game.campaignUI(), never()).addMessage(anyString(), any(Color.class));

        ItemUnlock.recordChartCleared(game.sector(), tierSteps.get(0));
        verify(game.campaignUI(), times(1)).addMessage(contains(String.valueOf(HullUpgradePoints.STARTING_POINTS + 1)), any(Color.class));

        ItemUnlock.recordChartCleared(game.sector(), (tierSteps.get(0) + tierSteps.get(1)) / 2);
        verify(game.campaignUI(), times(1)).addMessage(anyString(), any(Color.class));
    }

    @Test
    void withStarChartsSwitchedOffEveryShipStaysAtOnePoint() {
        game.luna().set(StarChartSettings.ENABLED_FIELD_ID, false);
        StarChartSettings.reloadSettings();
        game.memory().set("$exiledSector_chartsClearedTier", 15);

        assertEquals(1, HullUpgradePoints.of(new ShipSkillData()));
    }
}
