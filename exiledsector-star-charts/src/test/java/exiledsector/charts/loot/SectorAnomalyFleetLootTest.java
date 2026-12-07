package exiledsector.charts.loot;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.SectorHostSystems;
import exiledsector.loot.Loot;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

class SectorAnomalyFleetLootTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static ChartFleetLoot.Battle battle() {
        return new ChartFleetLoot.Battle(40f, 1f, List.of(), 1f);
    }

    @Test
    void fleetsFromOtherSystemsOrWithoutTheHostsMarkDropNothingExtra() {
        StarSystemAPI system = SectorHostSystems.hosting("corvus", "signature");
        CampaignFleetAPI stranger = ChartFleetFixtures.chartFleet("stranger", ChartIds.sectorHostId(SectorHostSystems.system("elsewhere")), 40f);
        when(stranger.getContainingLocation()).thenReturn(system);
        CampaignFleetAPI unhosted = ChartFleetFixtures.chartFleet("unhosted", ChartIds.sectorHostId(system), 40f);
        StarSystemAPI plain = SectorHostSystems.system("plain");
        when(unhosted.getContainingLocation()).thenReturn(plain);

        assertNull(ChartFleetLedger.sectorHostOf(stranger));
        assertNull(ChartFleetLedger.sectorHostOf(unhosted));
        assertEquals(Loot.NONE, ChartFleetLoot.roll(game.sector(), stranger, 40f, battle(), new Random(1L)));
        assertEquals(Loot.NONE, ChartFleetLoot.sectorAnomalyLoot(unhosted, (AnomalyRun) null, 40f, battle(), new Random(1L)));
    }
}
