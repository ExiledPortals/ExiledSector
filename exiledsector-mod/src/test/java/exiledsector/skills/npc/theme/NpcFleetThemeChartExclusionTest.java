package exiledsector.skills.npc.theme;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import exiledsector.charts.content.ChartFleetMarks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFleetThemeChartExclusionTest {

    private static final String RUN_ID = "run_1";
    private static final int TIER = 5;
    private static final long FLEET_SEED = 42L;

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() throws Exception {
        TestFleetThemes.loadSiegeAndRaiders(game.settings());
    }

    @Test
    void starChartFleetsAndBossesKeepTheirOwnIdentity() {
        CampaignFleetAPI chartFleet = spawned("chart_fleet");
        ChartFleetMarks.markRunFleet(chartFleet.getMemoryWithoutUpdate(), RUN_ID, TIER, FLEET_SEED);
        CampaignFleetAPI boss = spawned("chart_boss");
        ChartFleetMarks.markRunFleet(boss.getMemoryWithoutUpdate(), RUN_ID, TIER, FLEET_SEED);
        ChartFleetMarks.markBoss(boss.getMemoryWithoutUpdate());

        assertFalse(NpcFleetThemeRoll.mayRoll(chartFleet));
        assertFalse(NpcFleetThemeRoll.mayRoll(boss));
        assertTrue(NpcFleetThemeRoll.mayRoll(spawned("sector_patrol")));
    }

    private CampaignFleetAPI spawned(String fleetId) {
        return TestFleetThemes.spawnedFleet(game, "hegemony", TestFleetThemes.PATROL_LARGE, fleetId);
    }
}
