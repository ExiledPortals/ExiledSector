package exiledsector.items.drop;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.loot.ChartFleetLedger;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.loot.BattleEngagement;
import exiledsector.loot.BattleLoot;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FactionFleetDropShareTest {

    private static final String RUN_ID = "shareRun";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() {
        ChartRuns.store(new ChartRun(RUN_ID, ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1));
    }

    private static CampaignFleetAPI chartFleet(String factionId, FleetMemberAPI member) {
        CampaignFleetAPI fleet = TestFleet.fleet().faction(factionId).members(member).build();
        fleet.getMemoryWithoutUpdate().set(ChartIds.fleetRunKey(RUN_ID), true);
        fleet.getMemoryWithoutUpdate().set(ChartIds.START_DP_MEMORY_KEY, 10f);
        return fleet;
    }

    @Test
    void feedstockOnlyAndSpentFleetsAddNothingTowardFactionFleetDrops() {
        FleetMemberAPI feedstockShip = TestMember.member("feedstock").deploymentPoints(10f).build();
        FleetMemberAPI spentShip = TestMember.member("spent").deploymentPoints(10f).build();
        FleetMemberAPI guardShip = TestMember.member("guard").deploymentPoints(10f).build();
        CampaignFleetAPI feedstockOnly = chartFleet("hegemony", feedstockShip);
        feedstockOnly.getMemoryWithoutUpdate().set(ChartIds.FEEDSTOCK_ONLY_MEMORY_KEY, true);
        CampaignFleetAPI spent = chartFleet("hegemony", spentShip);
        ChartFleetLedger.spendLoot(spent);
        CampaignFleetAPI guard = chartFleet("pirates", guardShip);
        Map<FleetMemberAPI, CampaignFleetAPI> sourceFleets = Map.of(feedstockShip, feedstockOnly, spentShip, spent, guardShip, guard);
        BattleLoot battle = new BattleLoot(new Random(1L), new Random(2L));

        SkillTreeLootSource.INSTANCE.recordEngagement(battle,
                new BattleEngagement(sourceFleets::get, 1f, 30f, List.of(feedstockShip, spentShip, guardShip)));

        Map<String, Float> defeatedByFaction = battle.state(SkillTreeLootSource.INSTANCE, LinkedHashMap::new);
        assertEquals(Map.of("pirates", 10f), defeatedByFaction);
    }
}
