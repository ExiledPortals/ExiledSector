package exiledsector.charts.anomaly.convoy;

import com.fs.starfarer.api.campaign.CargoAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.MarketCMD.RaidDangerLevel;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.anomaly.RaidDangerLevels;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class ConvoyCacheObjectiveTest {

    @BeforeAll
    static void loadDangerLevels() {
        RaidDangerLevels.load();
    }

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() {
        game.settings();
    }

    @Test
    void anObjectiveTakesTheTokensOfItsDangerLevelAndShowsNoValueColumns() {
        ConvoySystem convoySystem = new ConvoySystem(4);
        SupplyConvoy.INSTANCE.generate(convoySystem.site(ChartGenContext.none()));

        ConvoyCacheObjective objective = new ConvoyCacheObjective(null, convoySystem.script(), 0, RaidDangerLevel.MEDIUM);

        assertEquals(RaidDangerLevel.MEDIUM.marineTokens, objective.getMarinesRequired());
        assertEquals(RaidDangerLevel.MEDIUM, objective.getDangerLevel());
        assertEquals("", objective.getValueString(3));
        assertEquals(0, objective.getProjectedCreditsValue());
    }

    @Test
    void anyRaidTakesTheWholeCacheRolledAtDeliveryOnce() {
        ConvoySystem convoySystem = new ConvoySystem(4);
        SupplyConvoy.INSTANCE.generate(convoySystem.site(ChartGenContext.none()));
        ConvoyState convoy = convoySystem.script().convoys().get(0);
        convoy.deliver();
        CargoAPI cache = mock(CargoAPI.class);
        convoy.storeCache(cache);
        CargoAPI loot = mock(CargoAPI.class);
        ConvoyCacheObjective objective = new ConvoyCacheObjective(null, convoySystem.script(), 0, RaidDangerLevel.LOW);

        objective.performRaid(loot, new Random(1L), 0.1f, null);
        objective.performRaid(loot, new Random(1L), 3f, null);

        verify(loot, times(1)).addAll(cache);
        assertTrue(convoy.isCacheTaken());
        assertFalse(convoy.hasCache());
    }

    @Test
    void withNothingDeliveredARaidTakesNothingAndLeavesTheCacheAlone() {
        ConvoySystem convoySystem = new ConvoySystem(4);
        SupplyConvoy.INSTANCE.generate(convoySystem.site(ChartGenContext.none()));
        ConvoyState convoy = convoySystem.script().convoys().get(0);
        CargoAPI loot = mock(CargoAPI.class);

        int xp = new ConvoyCacheObjective(null, convoySystem.script(), 0, RaidDangerLevel.LOW).performRaid(loot, new Random(1L), 1f, null);

        assertEquals(0, xp);
        verify(loot, never()).addAll(any());
        assertFalse(convoy.isCacheTaken());
    }
}
