package exiledsector.charts.anomaly.stormfront;

import com.fs.starfarer.api.campaign.LocationAPI;
import exiledsector.charts.run.ChartRun;
import exiledsector.loot.Loot;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ThunderDuelTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void anOfficerFoughtOutsideTheStormDropsNothingExtra() {
        LocationAPI system = mock(LocationAPI.class);
        when(system.getTerrainCopy()).thenReturn(List.of());
        when(game.playerFleet().getContainingLocation()).thenReturn(system);
        ChartRun run = new ChartRun("run1", "origin", 0f, 0f, 1);

        assertSame(ThunderDuel.NONE, ThunderDuel.at(game.sector(), run));
        assertSame(ThunderDuel.NONE, ThunderDuel.at(game.sector(), null));
        assertSame(ThunderDuel.NONE, ThunderDuel.at(null, run));
        assertSame(Loot.NONE, ThunderDuel.NONE.extraLoot(game.sector(), null, run));
    }
}
