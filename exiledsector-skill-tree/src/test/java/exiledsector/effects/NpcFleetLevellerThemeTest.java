package exiledsector.effects;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.Seeds;
import exiledsector.skills.npc.level.NpcLevelLimit;
import exiledsector.skills.npc.role.NpcFleetDoctrine;
import exiledsector.skills.npc.theme.NpcFleetThemeRecord;
import exiledsector.skills.npc.theme.TestFleetThemes;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class NpcFleetLevellerThemeTest {

    private static final int FLEETS = 20;
    private static final String SCREEN_THEME = "screen";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        TestFleetThemes.load(game.settings(), new JSONArray("[{\"theme\": \"screen\", \"factions\": \"hegemony:1\", \"fleet_types\": \"patrolLarge:1\","
                + " \"roles\": \"support:10000\"}]"));
    }

    @Test
    void theFleetThemeLeansTheDoctrineTheLevellerRolls() {
        for (int index = 0; index < FLEETS; index++) {
            CampaignFleetAPI fleet = TestFleetThemes.spawnedFleet(game, "hegemony", TestFleetThemes.PATROL_LARGE, "fleet_" + index);
            fleet.getMemoryWithoutUpdate().set(NpcFleetThemeRecord.SEED_MEMORY_KEY, Long.toString(index, Character.MAX_RADIX));
            fleet.getMemoryWithoutUpdate().set(NpcFleetThemeRecord.THEME_MEMORY_KEY, SCREEN_THEME);

            NpcFleetLeveller.FleetLevelContext context = NpcFleetLeveller.FleetLevelContext.of(fleet, NpcLevelLimit.UNCAPPED);

            assertEquals("support", context.doctrine().doctrineRoleId(), fleet.getId());
        }
    }

    @Test
    void aFleetLevelledBeforeTheSpawnListenerReachesItRollsItsThemeFirst() {
        CampaignFleetAPI fleet = TestFleetThemes.spawnedFleet(game, "hegemony", TestFleetThemes.PATROL_LARGE, "fleet_from_an_old_save");

        NpcFleetLeveller.FleetLevelContext.of(fleet, NpcLevelLimit.UNCAPPED);

        assertTrue(NpcFleetThemeRecord.isRolled(fleet.getMemoryWithoutUpdate()));
    }

    @Test
    void fleetsSharingARouteSeedRollTheSameDoctrineWhateverTheirIds() throws Exception {
        TestFleetThemes.load(game.settings(), new JSONArray("[{\"theme\": \"plain\", \"factions\": \"hegemony:1\", \"fleet_types\": \"patrolLarge:1\","
                + " \"roles\": \"brawler:1\"}]"));
        Set<String> rolledDoctrines = new HashSet<>();
        for (int index = 0; index < FLEETS; index++) {
            String routeSeed = Long.toString(index, Character.MAX_RADIX);
            NpcFleetDoctrine first = doctrineOf(routeFleet("first_" + index, routeSeed));
            NpcFleetDoctrine second = doctrineOf(routeFleet("second_" + index, routeSeed));

            assertEquals(first, second, routeSeed);
            rolledDoctrines.add(first.doctrineRoleId());
        }
        assertTrue(rolledDoctrines.size() > 1, rolledDoctrines.toString());
    }

    @Test
    void fleetsSharingARouteSeedSeedEachShipsTreeTheSameWhateverTheMemberIds() {
        CampaignFleetAPI first = crewedFleet("first", "a", "7k");
        CampaignFleetAPI second = crewedFleet("second", "b", "7k");
        CampaignFleetAPI otherRoute = crewedFleet("third", "c", "8k");
        List<FleetMemberAPI> firstMembers = first.getFleetData().getMembersListCopy();
        List<FleetMemberAPI> secondMembers = second.getFleetData().getMembersListCopy();
        List<FleetMemberAPI> otherRouteMembers = otherRoute.getFleetData().getMembersListCopy();
        Set<String> seedTexts = new HashSet<>();

        for (int memberIndex = 0; memberIndex < firstMembers.size(); memberIndex++) {
            String firstSeed = NpcFleetLeveller.FleetSeeds.of(first).memberSeedText(firstMembers, memberIndex);
            assertEquals(firstSeed, NpcFleetLeveller.FleetSeeds.of(second).memberSeedText(secondMembers, memberIndex));
            assertNotEquals(firstSeed, NpcFleetLeveller.FleetSeeds.of(otherRoute).memberSeedText(otherRouteMembers, memberIndex));
            assertEquals(Seeds.random(firstSeed).nextLong(),
                    NpcFleetLeveller.FleetLevelContext.of(second, NpcLevelLimit.UNCAPPED).randomFor(secondMembers, memberIndex).nextLong());
            seedTexts.add(firstSeed);
        }
        assertEquals(firstMembers.size(), seedTexts.size());
    }

    @Test
    void aFleetWithoutAStoredSeedKeysEachShipByItsMemberId() {
        CampaignFleetAPI first = crewedFleet("first", "a", null);
        CampaignFleetAPI second = crewedFleet("first", "b", null);
        List<FleetMemberAPI> firstMembers = first.getFleetData().getMembersListCopy();
        List<FleetMemberAPI> secondMembers = second.getFleetData().getMembersListCopy();

        assertNotEquals(NpcFleetLeveller.FleetSeeds.of(first).memberSeedText(firstMembers, 0),
                NpcFleetLeveller.FleetSeeds.of(second).memberSeedText(secondMembers, 0));
    }

    private CampaignFleetAPI crewedFleet(String fleetId, String memberIdPrefix, String routeSeed) {
        game.sector();
        CampaignFleetAPI fleet = TestFleet.fleet().faction("hegemony").name("Patrol").members(
                TestMember.member(memberIdPrefix + "_1").shipName("HSS Vigilant").hullId("enforcer").hullSize(HullSize.DESTROYER).flagship().build(),
                TestMember.member(memberIdPrefix + "_2").shipName("HSS Lantern").hullId("lasher").hullSize(HullSize.FRIGATE).build(),
                TestMember.member(memberIdPrefix + "_3").shipName("HSS Lantern").hullId("lasher").hullSize(HullSize.FRIGATE).build(),
                TestMember.member(memberIdPrefix + "_4").shipName("HSS Lantern").hullId("wolf").hullSize(HullSize.FRIGATE).build()).build();
        when(fleet.getId()).thenReturn(fleetId);
        if (routeSeed != null) {
            fleet.getMemoryWithoutUpdate().set(NpcFleetThemeRecord.SEED_MEMORY_KEY, routeSeed);
            fleet.getMemoryWithoutUpdate().set(NpcFleetThemeRecord.THEME_MEMORY_KEY, SCREEN_THEME);
        }
        return fleet;
    }

    private CampaignFleetAPI routeFleet(String fleetId, String routeSeed) {
        CampaignFleetAPI fleet = TestFleetThemes.spawnedFleet(game, "hegemony", TestFleetThemes.PATROL_LARGE, fleetId);
        fleet.getMemoryWithoutUpdate().set(NpcFleetThemeRecord.SEED_MEMORY_KEY, routeSeed);
        fleet.getMemoryWithoutUpdate().set(NpcFleetThemeRecord.THEME_MEMORY_KEY, "plain");
        return fleet;
    }

    private static NpcFleetDoctrine doctrineOf(CampaignFleetAPI fleet) {
        return NpcFleetLeveller.FleetLevelContext.of(fleet, NpcLevelLimit.UNCAPPED).doctrine();
    }
}
