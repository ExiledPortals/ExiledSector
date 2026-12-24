package exiledsector.charts.layout;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.combat.ViewportAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SystemOverlayTerrainTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static final class BrokenOverlay extends SystemOverlayTerrain {

        private int updateAttempts;

        @Override
        protected void advanceWhilePlayerInside(float amount, LocationAPI location) {
            updateAttempts++;
            throw new IllegalStateException("broken overlay");
        }

        @Override
        protected void renderOverlay(ViewportAPI viewport) {
            throw new UnsupportedOperationException();
        }
    }

    @Test
    void aFailingOverlayUpdateIsLoggedInsteadOfStoppingTheCampaign() {
        LocationAPI system = mock(LocationAPI.class);
        CampaignFleetAPI playerFleet = game.playerFleet();
        when(playerFleet.getContainingLocation()).thenReturn(system);
        SectorEntityToken overlayEntity = mock(SectorEntityToken.class);
        when(overlayEntity.getContainingLocation()).thenReturn(system);
        BrokenOverlay overlay = new BrokenOverlay();
        overlay.init("overlay", overlayEntity, null);

        assertDoesNotThrow(() -> overlay.advance(0.1f));
        assertDoesNotThrow(() -> overlay.advance(0.1f));
        assertEquals(2, overlay.updateAttempts);
    }
}
