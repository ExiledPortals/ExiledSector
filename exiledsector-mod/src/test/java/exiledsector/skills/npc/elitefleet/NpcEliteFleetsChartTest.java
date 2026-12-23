package exiledsector.skills.npc.elitefleet;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import exiledsector.charts.content.ChartFleetMarks;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@RecordedKitMocks
class NpcEliteFleetsChartTest {

    private static final String RUN_ID = "run_1";
    private static final int TIER = 5;
    private static final long FLEET_SEED = 42L;

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() throws Exception {
        TestElitePlans.loadSiegeAndRaiders(game.settings());
    }

    @Test
    void aStarChartBossGetsAnElitePlanAndKeepsItsChartName() {
        CampaignFleetAPI boss = spawned("chart_boss");
        ChartFleetMarks.markRunFleet(boss.getMemoryWithoutUpdate(), RUN_ID, TIER, FLEET_SEED);
        ChartFleetMarks.markBoss(boss.getMemoryWithoutUpdate());

        NpcEliteFleets.decide(boss);

        assertNotNull(NpcElitePlanRecord.planOf(boss));
        assertEquals("siege", NpcElitePlanRecord.planIdOf(boss.getMemoryWithoutUpdate()));
        verify(boss, never()).setName(anyString());
    }

    @Test
    void aRegularStarChartFleetGetsNoPlanAndStoresNothing() {
        CampaignFleetAPI chartFleet = spawned("chart_fleet");
        ChartFleetMarks.markRunFleet(chartFleet.getMemoryWithoutUpdate(), RUN_ID, TIER, FLEET_SEED);

        NpcEliteFleets.decide(chartFleet);

        assertNull(NpcElitePlanRecord.planOf(chartFleet));
        assertFalse(NpcElitePlanRecord.isRolled(chartFleet.getMemoryWithoutUpdate()));
    }

    private CampaignFleetAPI spawned(String fleetId) {
        return TestElitePlans.spawnedFleet(game, "hegemony", TestElitePlans.PATROL_LARGE, fleetId);
    }
}
