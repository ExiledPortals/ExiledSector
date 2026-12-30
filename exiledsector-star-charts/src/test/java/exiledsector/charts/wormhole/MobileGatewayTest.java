package exiledsector.charts.wormhole;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.util.MutableValue;
import exiledsector.charts.ChartIds;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MobileGatewayTest {

    private static final MobileGateway.Cost COST = new MobileGateway.Cost(1000, 20, 30);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private SectorAPI sector;
    private CampaignFleetAPI fleet;
    private CargoAPI cargo;
    private MutableValue credits;
    private StarSystemAPI system;
    private CustomCampaignEntityAPI placed;

    /*
     * @sps mobile-gateway-test.set-up
     * @what Put a player fleet that can pay the cost in an ordinary star system.
     * @params none
     * @sideEffects Replaces the test's campaign objects.
     */
    @BeforeEach
    void setUp() {
        sector = game.sector();
        fleet = game.playerFleet();
        cargo = game.cargo();
        credits = new MutableValue(1500f);
        when(cargo.getCredits()).thenReturn(credits);
        when(cargo.getFuel()).thenReturn(20f);
        when(cargo.getSupplies()).thenReturn(30f);
        system = mock(StarSystemAPI.class);
        placed = mock(CustomCampaignEntityAPI.class);
        when(system.addCustomEntity(anyString(), any(), anyString(), anyString())).thenReturn(placed);
        when(fleet.getContainingLocation()).thenReturn(system);
        when(fleet.getLocation()).thenReturn(new Vector2f(100f, 200f));
    }

    /*
     * @sps mobile-gateway-test.moving
     * @what Check that moving the gateway removes the old one, places one at the fleet and charges the full price once.
     * @params none
     * @sideEffects none
     */
    @Test
    void movingTheGatewayReplacesTheOldOneAndChargesTheFleet() {
        SectorEntityToken previous = mock(SectorEntityToken.class);
        LocationAPI oldLocation = mock(LocationAPI.class);
        when(previous.getContainingLocation()).thenReturn(oldLocation);
        when(sector.getEntityById(MobileGateway.ENTITY_ID)).thenReturn(previous);

        assertEquals(MobileGateway.Blocker.NONE, MobileGateway.place(sector, COST));

        verify(oldLocation).removeEntity(previous);
        verify(placed).setFixedLocation(100f + MobileGateway.FLEET_OFFSET, 200f);
        assertEquals(500f, credits.get());
        verify(cargo).removeFuel(20f);
        verify(cargo).removeSupplies(30f);
    }

    /*
     * @sps mobile-gateway-test.refused
     * @what Check that a refused placement leaves the old gateway and the cargo alone.
     * @params none
     * @sideEffects none
     */
    @Test
    void aRefusedPlacementChangesNothing() {
        when(cargo.getSupplies()).thenReturn(29f);
        assertEquals(MobileGateway.Blocker.CANNOT_AFFORD, MobileGateway.place(sector, COST));

        when(cargo.getSupplies()).thenReturn(30f);
        when(system.hasTag(ChartIds.SYSTEM_TAG)).thenReturn(true);
        assertEquals(MobileGateway.Blocker.IN_CHART, MobileGateway.place(sector, COST));

        LocationAPI hyperspace = mock(LocationAPI.class);
        when(fleet.getContainingLocation()).thenReturn(hyperspace);
        assertEquals(MobileGateway.Blocker.NOT_IN_SYSTEM, MobileGateway.place(sector, COST));

        verify(system, never()).addCustomEntity(anyString(), any(), anyString(), anyString());
        verify(cargo, never()).removeFuel(anyFloat());
        assertEquals(1500f, credits.get());
    }

    /*
     * @sps mobile-gateway-test.tier-limit
     * @what Check that the gateway opens wormholes with a tier 5 limit that applies only while visiting it.
     * @params none
     * @sideEffects none
     */
    @Test
    void visitingTheGatewayOpensChartsUpToTierFive() {
        assertEquals(ChartTiers.HIGHEST_TIER, GatewayTierLimit.maxTier(sector));

        CampaignUIAPI campaignUI = game.campaignUI();
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        when(placed.getId()).thenReturn(MobileGateway.ENTITY_ID);
        when(dialog.getInteractionTarget()).thenReturn(placed);
        when(campaignUI.getCurrentInteractionDialog()).thenReturn(dialog);

        assertEquals(WormholeGateway.Status.WORKING, WormholeGateway.statusAt(placed));
        assertEquals(5, GatewayTierLimit.maxTier(sector));
    }
}
