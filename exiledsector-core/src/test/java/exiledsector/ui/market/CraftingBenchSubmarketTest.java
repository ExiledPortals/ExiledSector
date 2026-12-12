package exiledsector.ui.market;

import com.fs.starfarer.api.campaign.CampaignUIAPI.CoreUITradeMode;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.CoreUIAPI;
import com.fs.starfarer.api.campaign.SubmarketPlugin.PlayerEconomyImpactMode;
import com.fs.starfarer.api.campaign.SubmarketPlugin.TransferAction;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CraftingBenchSubmarketTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final CraftingBenchSubmarket bench = new CraftingBenchSubmarket();

    @Test
    void theBenchCostsNothingAndStaysOutOfTheEconomy() {
        assertTrue(bench.isFreeTransfer());
        assertEquals(0f, bench.getTariff());
        assertFalse(bench.isParticipatesInEconomy());
        assertEquals(PlayerEconomyImpactMode.NONE, bench.getPlayerEconomyImpactMode());
    }

    @Test
    void theBenchIsOnlyOfferedOnTheCargoScreen() {
        assertTrue(bench.showInCargoScreen());
        assertFalse(bench.showInFleetScreen());
    }

    @Test
    void theBenchOpensInEveryTradeModeIncludingTransponderOff() {
        for (CoreUITradeMode mode : CoreUITradeMode.values()) {
            CoreUIAPI ui = mock(CoreUIAPI.class);
            when(ui.getTradeMode()).thenReturn(mode);
            assertTrue(bench.isEnabled(ui), mode.name());
        }
    }

    @Test
    void nothingCanBeMovedIntoOrOutOfTheBench() {
        for (TransferAction action : TransferAction.values()) {
            assertTrue(bench.isIllegalOnSubmarket("supplies", action));
            assertTrue(bench.isIllegalOnSubmarket(mock(CargoStackAPI.class), action));
            assertTrue(bench.isIllegalOnSubmarket(mock(FleetMemberAPI.class), action));
        }
    }
}
