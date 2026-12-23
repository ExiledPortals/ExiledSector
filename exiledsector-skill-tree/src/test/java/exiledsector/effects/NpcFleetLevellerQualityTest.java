package exiledsector.effects;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.level.NpcLevelLimit;
import exiledsector.skills.npc.level.TestLevelCaps;
import exiledsector.skills.npc.role.NpcFleetDoctrine;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.npc.elitefleet.TestElitePlans;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFleetLevellerQualityTest {

    private static final int FLEETS = 40;
    private static final String HEGEMONY = "hegemony";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        TestElitePlans.load(game.settings(), new JSONArray("[{\"plan\": \"plain\", \"factions\": \"hegemony:1\", \"roles\": \"brawler:1\"}]"));
        hegemonyEliteSharePercent(50);
    }

    private void hegemonyEliteSharePercent(int elitePercent) throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"hegemony\", \"category\": \"faction\", \"cap\": \"\", \"elite\": \""
                + elitePercent + "\"}]"));
    }

    private CampaignFleetAPI fleet(String fleetId) {
        return TestElitePlans.spawnedFleet(game, HEGEMONY, TestElitePlans.PATROL_LARGE, fleetId);
    }

    private CampaignFleetAPI routeFleet(String fleetId, String routeSeed) {
        CampaignFleetAPI fleet = fleet(fleetId);
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.SEED_MEMORY_KEY, routeSeed);
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.PLAN_MEMORY_KEY, "plain");
        return fleet;
    }

    private static NpcBuildQuality levellerQualityOf(CampaignFleetAPI fleet) {
        return NpcFleetLeveller.FleetLevelContext.of(fleet, NpcLevelLimit.UNCAPPED).buildQuality();
    }

    @Test
    void anEliteFleetAlwaysBuildsUncappedAndAnyOtherFleetAtItsLevelQuality() throws Exception {
        for (int elitePercent : new int[]{1, 50, 100}) {
            hegemonyEliteSharePercent(elitePercent);
            for (int index = 0; index < FLEETS; index++) {
                assertEquals(NpcBuildQuality.UNCAPPED, NpcFleetLeveller.buildQualityOf(fleet("elite_" + elitePercent + "_" + index)));
            }
        }
        hegemonyEliteSharePercent(0);
        for (int index = 0; index < FLEETS; index++) {
            assertEquals(NpcBuildQuality.FACTION, NpcFleetLeveller.buildQualityOf(fleet("regular_" + index)));
        }
    }

    @Test
    void theLevellerAndALaterInflationSeeTheSameStoredQuality() {
        for (int index = 0; index < FLEETS; index++) {
            CampaignFleetAPI fleet = fleet("patrol_" + index);

            NpcBuildQuality levellerQuality = levellerQualityOf(fleet);

            assertEquals(NpcBuildQuality.UNCAPPED, levellerQuality, fleet.getId());
            assertEquals(levellerQuality, NpcFleetLeveller.buildQualityOf(fleet), fleet.getId());
            assertEquals(levellerQuality.name(), fleet.getMemoryWithoutUpdate().getString(NpcBuildQuality.MEMORY_KEY));
        }
    }

    @Test
    void aQualityStoredBeforeThisChangeIsKept() {
        CampaignFleetAPI fleet = fleet("older");
        fleet.getMemoryWithoutUpdate().set(NpcBuildQuality.MEMORY_KEY, NpcBuildQuality.FACTION.name());

        assertEquals(NpcBuildQuality.FACTION, NpcFleetLeveller.buildQualityOf(fleet));
    }

    @Test
    void decidingTheQualityLeavesTheDoctrineAndShipSeedsAsTheyWouldBeWithoutIt() {
        Set<String> doctrines = new HashSet<>();
        for (int index = 0; index < FLEETS; index++) {
            String routeSeed = Long.toString(index, Character.MAX_RADIX);
            CampaignFleetAPI rolling = routeFleet("rolling_" + index, routeSeed);
            CampaignFleetAPI alreadyDecided = routeFleet("decided_" + index, routeSeed);
            alreadyDecided.getMemoryWithoutUpdate().set(NpcBuildQuality.MEMORY_KEY, NpcBuildQuality.LOW.name());

            NpcFleetLeveller.FleetLevelContext rollingContext = NpcFleetLeveller.FleetLevelContext.of(rolling, NpcLevelLimit.UNCAPPED);
            NpcFleetLeveller.FleetLevelContext decidedContext = NpcFleetLeveller.FleetLevelContext.of(alreadyDecided, NpcLevelLimit.UNCAPPED);
            NpcFleetDoctrine rollingDoctrine = rollingContext.doctrine();

            assertEquals(NpcBuildQuality.LOW, decidedContext.buildQuality());
            assertEquals(decidedContext.doctrine(), rollingDoctrine, routeSeed);
            assertEquals(decidedContext.seeds().prefix(), rollingContext.seeds().prefix(), routeSeed);
            doctrines.add(rollingDoctrine.doctrineRoleId());
        }
        assertTrue(doctrines.size() > 1, doctrines.toString());
    }
}
