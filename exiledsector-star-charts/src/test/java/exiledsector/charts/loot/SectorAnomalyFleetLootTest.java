package exiledsector.charts.loot;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.MockSector;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.LootShaper;
import exiledsector.charts.anomaly.SectorHostSystems;
import exiledsector.loot.Loot;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

class SectorAnomalyFleetLootTest {

    private static final String SIGNATURE = "exiledSector_test_signature";

    private final List<ChartLootContext> rolledWith = new ArrayList<>();
    private MockSector mockSector;

    private final class SignatureReward implements LootShaper {

        @Override
        public String id() {
            return "signature";
        }

        @Override
        public Loot fleetLoot(FleetClaim claim, ChartLootContext loot, ChartFleetLoot.Battle battle, Random random) {
            rolledWith.add(loot);
            return new Loot(List.of(), List.of(), Map.of(SIGNATURE, 1));
        }
    }

    @BeforeEach
    void setUp() {
        mockSector = new MockSector();
        ChartAnomalies.useForTests(List.of(new SignatureReward()), List.of());
    }

    @AfterEach
    void tearDown() {
        ChartAnomalies.resetForTests();
        mockSector.close();
    }

    @Test
    void aSectorAnomalyFleetDropsOnlyItsAnomalysRewardAtTierOne() {
        StarSystemAPI system = SectorHostSystems.hosting("corvus", "signature");
        CampaignFleetAPI guardians = ChartFleetFixtures.chartFleet("guardians", ChartIds.sectorHostId(system), 40f);
        when(guardians.getContainingLocation()).thenReturn(system);

        assertSame(system, ChartFleetLedger.sectorHostOf(guardians).system());
        Loot loot = ChartFleetLoot.roll(mockSector.sector, guardians, 40f, ChartFleetLoot.Battle.of(40f), new Random(1L));

        assertEquals(Map.of(SIGNATURE, 1), loot.materials());
        assertEquals(List.of(), loot.items());
        assertEquals(1, rolledWith.size());
        assertEquals(1, rolledWith.get(0).tier());
        assertEquals(Loot.NONE, ChartFleetLoot.roll(mockSector.sector, guardians, 40f, ChartFleetLoot.Battle.of(40f), new Random(1L)));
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
        assertEquals(Loot.NONE, ChartFleetLoot.roll(mockSector.sector, stranger, 40f, ChartFleetLoot.Battle.of(40f), new Random(1L)));
        assertEquals(Loot.NONE, ChartFleetLoot.sectorAnomalyLoot(unhosted, (AnomalyRun) null, 40f, ChartFleetLoot.Battle.of(40f), new Random(1L)));
        assertEquals(0, rolledWith.size());
    }
}
