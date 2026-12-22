package exiledsector.effects;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import exiledsector.Seeds;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.level.NpcLevelLimit;
import exiledsector.skills.npc.level.TestLevelCaps;
import exiledsector.skills.npc.role.NpcFleetDoctrine;
import exiledsector.skills.npc.theme.NpcFleetThemeRecord;
import exiledsector.skills.npc.theme.TestFleetThemes;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFleetLevellerQualityTest {

    private static final int FLEETS = 40;
    private static final int RATE_FLEETS = 400;
    private static final float RATE_TOLERANCE = 0.075f;
    private static final String HEGEMONY = "hegemony";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        TestFleetThemes.load(game.settings(), new JSONArray("[{\"theme\": \"plain\", \"factions\": \"hegemony:1\", \"fleet_types\": \"patrolLarge:1\","
                + " \"roles\": \"brawler:1\"}]"));
        hegemonyEliteSharePercent(50);
    }

    private void hegemonyEliteSharePercent(int elitePercent) throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"hegemony\", \"category\": \"faction\", \"cap\": \"\", \"elite\": \""
                + elitePercent + "\"}]"));
    }

    private CampaignFleetAPI fleet(String fleetId) {
        return TestFleetThemes.spawnedFleet(game, HEGEMONY, TestFleetThemes.PATROL_LARGE, fleetId);
    }

    private CampaignFleetAPI routeFleet(String fleetId, String routeSeed) {
        CampaignFleetAPI fleet = fleet(fleetId);
        fleet.getMemoryWithoutUpdate().set(NpcFleetThemeRecord.SEED_MEMORY_KEY, routeSeed);
        fleet.getMemoryWithoutUpdate().set(NpcFleetThemeRecord.THEME_MEMORY_KEY, "plain");
        return fleet;
    }

    private static NpcBuildQuality levellerQualityOf(CampaignFleetAPI fleet) {
        return NpcFleetLeveller.FleetLevelContext.of(fleet, NpcLevelLimit.UNCAPPED).buildQuality();
    }

    private static NpcBuildQuality freshRollOf(CampaignFleetAPI fleet) {
        String seedText = NpcFleetLeveller.FleetSeeds.of(fleet).prefix() + NpcFleetLeveller.BUILD_QUALITY_SEED_SUFFIX;
        return NpcBuildQuality.rolled(fleet, () -> Seeds.random(seedText));
    }

    @Test
    void theQualityTheInflaterDecidesBeforeTheFleetSeedAppearsIsTheOneTheLevellerSeesAfterwards() {
        int fleetsAFreshRollWouldChange = 0;
        for (int index = 0; index < FLEETS; index++) {
            CampaignFleetAPI fleet = fleet("raider_" + index);
            MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
            fleetMemory.set(MemFlags.MEMORY_KEY_RAIDER, true);

            NpcBuildQuality inflaterQuality = NpcFleetLeveller.buildQualityOf(fleet);
            assertFalse(NpcFleetThemeRecord.isRolled(fleetMemory), fleet.getId());
            fleetMemory.set(MemFlags.MEMORY_KEY_RAIDER, false);
            NpcBuildQuality levellerQuality = levellerQualityOf(fleet);

            assertTrue(NpcFleetThemeRecord.isRolled(fleetMemory), fleet.getId());
            assertEquals(inflaterQuality, levellerQuality, fleet.getId());
            assertEquals(inflaterQuality, NpcFleetLeveller.buildQualityOf(fleet), fleet.getId());
            fleetsAFreshRollWouldChange += freshRollOf(fleet) != inflaterQuality ? 1 : 0;
        }
        assertTrue(fleetsAFreshRollWouldChange > 0, "the new seed key never changed a roll, so the test proves nothing");
    }

    @Test
    void theLevellerAndALaterInflationSeeTheSameQuality() {
        Set<NpcBuildQuality> seen = EnumSet.noneOf(NpcBuildQuality.class);
        for (int index = 0; index < FLEETS; index++) {
            CampaignFleetAPI fleet = fleet("patrol_" + index);

            NpcBuildQuality levellerQuality = levellerQualityOf(fleet);

            assertEquals(levellerQuality, NpcFleetLeveller.buildQualityOf(fleet), fleet.getId());
            assertEquals(levellerQuality.name(), fleet.getMemoryWithoutUpdate().getString(NpcBuildQuality.MEMORY_KEY));
            seen.add(levellerQuality);
        }
        assertEquals(EnumSet.of(NpcBuildQuality.FACTION, NpcBuildQuality.UNCAPPED), seen);
    }

    @Test
    void fleetsRespawnedOnOneRouteGetTheSameQualityWhateverTheirIds() {
        Set<NpcBuildQuality> seen = EnumSet.noneOf(NpcBuildQuality.class);
        for (int index = 0; index < FLEETS; index++) {
            String routeSeed = Long.toString(index, Character.MAX_RADIX);
            NpcBuildQuality first = NpcFleetLeveller.buildQualityOf(routeFleet("first_" + index, routeSeed));
            NpcBuildQuality respawned = NpcFleetLeveller.buildQualityOf(routeFleet("respawned_" + index, routeSeed));

            assertEquals(first, respawned, routeSeed);
            seen.add(first);
        }
        assertEquals(EnumSet.of(NpcBuildQuality.FACTION, NpcBuildQuality.UNCAPPED), seen);
    }

    @Test
    void rollingTheQualityLeavesTheDoctrineAndShipSeedsAsTheyWouldBeWithoutIt() {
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

    @Test
    void aboutTheSquareOfTheEliteShareOfFleetsBuildElite() throws Exception {
        for (int elitePercent : new int[]{30, 70}) {
            hegemonyEliteSharePercent(elitePercent);
            int eliteFleets = 0;
            for (int index = 0; index < RATE_FLEETS; index++) {
                eliteFleets += NpcFleetLeveller.buildQualityOf(fleet("rate_" + elitePercent + "_" + index)) == NpcBuildQuality.UNCAPPED ? 1 : 0;
            }
            float share = elitePercent / 100f;

            assertEquals(share * share, eliteFleets / (float) RATE_FLEETS, RATE_TOLERANCE, "elite share " + share);
        }
    }
}
