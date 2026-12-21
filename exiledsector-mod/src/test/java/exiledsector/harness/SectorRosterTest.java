package exiledsector.harness;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMocks;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class SectorRosterTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final List<CampaignFleetAPI> systemFleets = new ArrayList<>();
    private final List<CampaignFleetAPI> hyperspaceFleets = new ArrayList<>();
    private final List<SectorEntityToken> hyperspaceEntities = new ArrayList<>();
    private StarSystemAPI system;

    @BeforeEach
    void setUp() {
        game.clock();
        system = TestMocks.mock(StarSystemAPI.class);
        when(system.getName()).thenReturn("Corvus Star System");
        when(system.getFleets()).thenAnswer(call -> new ArrayList<>(systemFleets));
        LocationAPI hyperspace = TestMocks.mock(LocationAPI.class);
        when(hyperspace.getName()).thenReturn("Hyperspace");
        when(hyperspace.getFleets()).thenAnswer(call -> new ArrayList<>(hyperspaceFleets));
        when(hyperspace.getAllEntities()).thenAnswer(call -> {
            List<SectorEntityToken> allEntities = new ArrayList<>(hyperspaceEntities);
            allEntities.addAll(hyperspaceFleets);
            return allEntities;
        });
        when(game.sector().getStarSystems()).thenReturn(List.of(system));
        when(game.sector().getHyperspace()).thenReturn(hyperspace);
    }

    private CampaignFleetAPI fleetIn(LocationAPI location, String name, String factionId) {
        CampaignFleetAPI fleet = TestFleet.fleet().name(name).faction(factionId).build();
        when(fleet.getId()).thenReturn(name.toLowerCase().replace(' ', '_'));
        when(fleet.getContainingLocation()).thenReturn(location);
        when(fleet.getLocation()).thenReturn(new Vector2f(100f, -200f));
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_FLEET_TYPE, "patrolLarge");
        return fleet;
    }

    @Test
    void onlyFleetsAndHyperspaceEntitiesThatAppearedSinceTheEarlierRosterAreNamed() {
        systemFleets.add(fleetIn(system, "Old Patrol", "hegemony"));
        SectorRoster before = SectorRoster.take(game.sector());
        systemFleets.add(fleetIn(system, "Carina Sentinel", "persean"));
        CustomCampaignEntityAPI renderer = TestMocks.mock(CustomCampaignEntityAPI.class);
        when(renderer.getId()).thenReturn("luna_campaign_renderer_1");
        when(renderer.getCustomEntityType()).thenReturn("luna_campaign_renderer");
        when(renderer.getLocation()).thenReturn(new Vector2f());
        hyperspaceEntities.add(renderer);

        List<String> arrivals = SectorRoster.take(game.sector()).arrivalsSince(before);

        assertEquals(2, arrivals.size(), arrivals.toString());
        assertTrue(arrivals.get(0).startsWith("fleet \"Carina Sentinel\" (id carina_sentinel, "), arrivals.get(0));
        assertTrue(arrivals.get(0).endsWith(", fleet type patrolLarge, faction persean, at Corvus Star System (100, -200))"), arrivals.get(0));
        assertTrue(arrivals.get(1).startsWith("hyperspace entity \"null\" (id luna_campaign_renderer_1, "), arrivals.get(1));
        assertTrue(arrivals.get(1).contains(", entity type luna_campaign_renderer, faction none, at nowhere (0, 0))"), arrivals.get(1));
    }

    @Test
    void aFleetThatLeftAndAFleetThatStayedAreNotArrivals() {
        CampaignFleetAPI leaving = fleetIn(system, "Leaving", "hegemony");
        systemFleets.add(leaving);
        systemFleets.add(fleetIn(system, "Staying", "hegemony"));
        SectorRoster before = SectorRoster.take(game.sector());
        systemFleets.remove(leaving);

        assertTrue(SectorRoster.take(game.sector()).arrivalsSince(before).isEmpty());
    }
}
