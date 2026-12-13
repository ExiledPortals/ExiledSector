package exiledsector.effects;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import exiledsector.skills.npc.level.NpcLevelLimit;
import exiledsector.skills.npc.theme.NpcFleetThemeRecord;
import exiledsector.skills.npc.theme.TestFleetThemes;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
}
