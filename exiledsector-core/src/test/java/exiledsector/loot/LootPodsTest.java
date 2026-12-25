package exiledsector.loot;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.impl.campaign.CargoPodsEntityPlugin;
import com.fs.starfarer.api.impl.campaign.ids.Entities;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LootPodsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static CustomCampaignEntityAPI podsLandingIn(LocationAPI location) {
        CustomCampaignEntityAPI pods = mock(CustomCampaignEntityAPI.class);
        when(pods.getLocation()).thenReturn(new Vector2f());
        when(pods.getVelocity()).thenReturn(new Vector2f());
        when(pods.getCargo()).thenReturn(mock(CargoAPI.class));
        when(pods.getCustomPlugin()).thenReturn(mock(CargoPodsEntityPlugin.class));
        when(location.addCustomEntity(any(), any(), eq(Entities.CARGO_PODS), any())).thenReturn(pods);
        return pods;
    }

    @Test
    void podsLandWhereTheLootFellAndExpireLikeVanillaPodsUnlessADomainClaimsThem() {
        LocationAPI system = mock(LocationAPI.class);
        CustomCampaignEntityAPI pods = podsLandingIn(system);
        CargoAPI dropped = mock(CargoAPI.class);

        assertSame(pods, LootPods.drop(system, new Vector2f(300f, -200f), dropped));

        assertEquals(new Vector2f(300f, -200f), pods.getLocation());
        verify(pods.getCargo()).addAll(dropped);
        verify((CargoPodsEntityPlugin) pods.getCustomPlugin(), never()).setNeverExpire(true);
    }

    @Test
    void emptyCargoDropsNoPods() {
        LocationAPI system = mock(LocationAPI.class);
        CargoAPI empty = mock(CargoAPI.class);
        when(empty.isEmpty()).thenReturn(true);

        assertNull(LootPods.drop(system, new Vector2f(), empty));

        verify(system, never()).addCustomEntity(any(), any(), any(), any());
    }

    @Test
    void lootWhoseFallenFleetIsUnknownLandsBesideThePlayerFleet() {
        LocationAPI playerSystem = mock(LocationAPI.class);
        CustomCampaignEntityAPI pods = podsLandingIn(playerSystem);
        CampaignFleetAPI playerFleet = game.playerFleet();
        when(playerFleet.getContainingLocation()).thenReturn(playerSystem);
        when(playerFleet.getLocation()).thenReturn(new Vector2f(40f, 50f));

        assertSame(pods, LootPods.drop(null, mock(CargoAPI.class)));

        assertEquals(new Vector2f(40f, 50f), pods.getLocation());
    }

    @Test
    void aFallenFleetsSpotIsKeptEvenAfterTheFleetMovesOn() {
        LocationAPI battleSystem = mock(LocationAPI.class);
        CustomCampaignEntityAPI pods = podsLandingIn(battleSystem);
        CampaignFleetAPI fallenFleet = mock(CampaignFleetAPI.class);
        Vector2f fleetPosition = new Vector2f(-70f, 10f);
        when(fallenFleet.getContainingLocation()).thenReturn(battleSystem);
        when(fallenFleet.getLocation()).thenReturn(fleetPosition);
        LootPods.Spot fallenAt = LootPods.Spot.of(fallenFleet);
        fleetPosition.set(900f, 900f);

        LootPods.drop(fallenAt, mock(CargoAPI.class));

        assertEquals(new Vector2f(-70f, 10f), pods.getLocation());
        assertNull(LootPods.Spot.of(mock(CampaignFleetAPI.class)));
    }
}
