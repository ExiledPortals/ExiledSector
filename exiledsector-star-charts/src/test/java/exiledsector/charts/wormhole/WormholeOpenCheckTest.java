package exiledsector.charts.wormhole;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.Industry;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import exiledsector.MockSector;
import exiledsector.charts.ChartIds;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.charts.StarChartSettings;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.modifier.ItemRoll;
import exiledsector.items.ItemStore;
import exiledsector.items.starchart.StarChartFixtures;
import exiledsector.charts.wormhole.WormholeOpenCheck.Blocker;
import lunalib.lunaSettings.LunaSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WormholeOpenCheckTest {

    private final ItemStore store = ItemStore.forStarCharts();
    private final CampaignFleetAPI playerFleet = mock(CampaignFleetAPI.class);
    private final LocationAPI hyperspace = mock(LocationAPI.class);
    private Item chart;

    @BeforeEach
    void setUp() throws Exception {
        StarChartFixtures.registerShipped();
        chart = store.add(ItemData.rolled(ItemDefinitions.get("star_chart"), 4L, ItemRoll.atTier(3)));
        when(playerFleet.getContainingLocation()).thenReturn(hyperspace);
    }

    @AfterEach
    void tearDown() {
        StarChartFixtures.clear();
    }

    @Test
    void aStoredChartOpensWhenNothingStandsInTheWay() {
        Blocker blocker = WormholeOpenCheck.evaluate(chart, store, true, playerFleet);

        assertEquals(Blocker.NONE, blocker);
        assertTrue(blocker.allowsOpening());
    }

    @Test
    void openingNeedsAChartThatIsReallyInTheChartStore() {
        Item loose = ItemData.rolled(ItemDefinitions.get("star_chart"), 5L, ItemRoll.atTier(3)).preview();

        assertEquals(Blocker.NO_CHART, WormholeOpenCheck.evaluate(null, store, true, playerFleet));
        assertEquals(Blocker.NO_CHART, WormholeOpenCheck.evaluate(loose, store, true, playerFleet));
        assertEquals(Blocker.NO_CHART, WormholeOpenCheck.evaluate(chart, new ItemStore(), true, playerFleet));
        assertEquals(Blocker.NO_CHART, WormholeOpenCheck.evaluate(chart, null, true, playerFleet));
        store.remove(chart);
        assertEquals(Blocker.NO_CHART, WormholeOpenCheck.evaluate(chart, store, true, playerFleet));
    }

    private static StarSystemAPI chartSystem() {
        StarSystemAPI chartSystem = mock(StarSystemAPI.class);
        when(chartSystem.hasTag(ChartIds.SYSTEM_TAG)).thenReturn(true);
        return chartSystem;
    }

    private static SectorEntityToken colony(boolean playerOwned, Boolean gatewayFunctional) {
        SectorEntityToken colony = mock(SectorEntityToken.class);
        MarketAPI market = mock(MarketAPI.class);
        when(colony.getMarket()).thenReturn(market);
        when(market.isPlayerOwned()).thenReturn(playerOwned);
        if (gatewayFunctional != null) {
            Industry gateway = mock(Industry.class);
            when(gateway.isFunctional()).thenReturn(gatewayFunctional);
            when(market.getIndustry(WormholeGateway.INDUSTRY_ID)).thenReturn(gateway);
        }
        return colony;
    }

    @Test
    void withoutTheDevSwitchTheFleetMustBeDockedAtAPlayerColonyWithAWorkingGateway() {
        assertEquals(Blocker.NO_GATEWAY, WormholeOpenCheck.evaluate(chart, store, false, playerFleet));
        assertEquals(Blocker.NO_GATEWAY, WormholeOpenCheck.evaluate(chart, store, false, playerFleet, mock(SectorEntityToken.class)));
        assertEquals(Blocker.NO_GATEWAY, WormholeOpenCheck.evaluate(chart, store, false, playerFleet, colony(true, null)));
        assertEquals(Blocker.NO_GATEWAY, WormholeOpenCheck.evaluate(chart, store, false, playerFleet, colony(false, true)));
        assertEquals(Blocker.GATEWAY_INACTIVE, WormholeOpenCheck.evaluate(chart, store, false, playerFleet, colony(true, false)));
        assertEquals(Blocker.NONE, WormholeOpenCheck.evaluate(chart, store, false, playerFleet, colony(true, true)));
        assertFalse(Blocker.NO_GATEWAY.allowsOpening());
        assertFalse(Blocker.GATEWAY_INACTIVE.allowsOpening());
    }

    @Test
    void theDevSwitchOpensAnywhereWithoutAGateway() {
        assertEquals(Blocker.NONE, WormholeOpenCheck.evaluate(chart, store, true, playerFleet, colony(true, false)));
        assertEquals(Blocker.NONE, WormholeOpenCheck.evaluate(chart, store, true, playerFleet));
    }

    @Test
    void aWorkingGatewayNeverOverridesTheOtherBlockers() {
        SectorEntityToken gatewayColony = colony(true, true);

        assertEquals(Blocker.IN_FLEET_ENCOUNTER, WormholeOpenCheck.evaluate(chart, store, false, playerFleet, mock(CampaignFleetAPI.class)));
        StarSystemAPI chartSystem = chartSystem();
        when(playerFleet.getContainingLocation()).thenReturn(chartSystem);
        assertEquals(Blocker.IN_SYSTEM, WormholeOpenCheck.evaluate(chart, store, false, playerFleet, gatewayColony));
    }

    @Test
    void switchingStarChartsOffBlocksOpeningBeforeAnythingElse() {
        StarChartSettings.setEnabledForTests(false);
        try {
            assertEquals(Blocker.DISABLED, WormholeOpenCheck.evaluate(chart, store, true, playerFleet, colony(true, true)));
            assertEquals(Blocker.DISABLED, WormholeOpenCheck.evaluate(null, store, true, playerFleet));
            assertFalse(Blocker.DISABLED.allowsOpening());
        } finally {
            StarChartSettings.setEnabledForTests(StarChartSettings.DEFAULT_ENABLED);
        }
    }

    @Test
    void theFleetMustBeOutsideASystemAndNotMidJump() {
        assertEquals(Blocker.NO_FLEET, WormholeOpenCheck.evaluate(chart, store, true, null));
        when(playerFleet.isInHyperspaceTransition()).thenReturn(true);
        assertEquals(Blocker.IN_TRANSITION, WormholeOpenCheck.evaluate(chart, store, true, playerFleet));
        when(playerFleet.isInHyperspaceTransition()).thenReturn(false);
        StarSystemAPI chartSystem = chartSystem();
        when(playerFleet.getContainingLocation()).thenReturn(chartSystem);
        assertEquals(Blocker.IN_SYSTEM, WormholeOpenCheck.evaluate(chart, store, true, playerFleet));
        when(playerFleet.getContainingLocation()).thenReturn(null);
        assertEquals(Blocker.NO_FLEET, WormholeOpenCheck.evaluate(chart, store, true, playerFleet));
    }

    @Test
    void aFleetEncounterBlocksOpeningButADockedMarketDoesNot() {
        CampaignFleetAPI otherFleet = mock(CampaignFleetAPI.class);
        SectorEntityToken station = mock(SectorEntityToken.class);

        assertEquals(Blocker.IN_FLEET_ENCOUNTER, WormholeOpenCheck.evaluate(chart, store, true, playerFleet, otherFleet));
        assertFalse(Blocker.IN_FLEET_ENCOUNTER.allowsOpening());
        assertEquals(Blocker.NONE, WormholeOpenCheck.evaluate(chart, store, true, playerFleet, station));
        assertEquals(Blocker.NONE, WormholeOpenCheck.evaluate(chart, store, true, playerFleet, playerFleet));
        assertEquals(Blocker.NONE, WormholeOpenCheck.evaluate(chart, store, true, playerFleet, null));
    }

    @Test
    void theLiveCheckReadsTheCurrentDialogTarget() {
        try (MockSector mockSector = new MockSector();
             MockedStatic<LunaSettings> lunaMock = Mockito.mockStatic(LunaSettings.class)) {
            CampaignUIAPI campaignUi = mock(CampaignUIAPI.class);
            InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
            when(mockSector.sector.getPlayerFleet()).thenReturn(playerFleet);
            when(mockSector.sector.getCampaignUI()).thenReturn(campaignUi);
            when(campaignUi.getCurrentInteractionDialog()).thenReturn(dialog);
            when(dialog.getInteractionTarget()).thenReturn(mock(CampaignFleetAPI.class));

            assertEquals(Blocker.IN_FLEET_ENCOUNTER, WormholeOpenCheck.replacingRun(mockSector.sector, store, chart));
        }
    }

    @Test
    void theLiveCheckReadsTheSettingAndThePlayerFleetButIgnoresAnOpenRun() {
        try (MockSector mockSector = new MockSector();
             MockedStatic<LunaSettings> lunaMock = Mockito.mockStatic(LunaSettings.class)) {
            when(mockSector.sector.getPlayerFleet()).thenReturn(playerFleet);
            StarChartSettings.setNoColonyForTests(false);
            assertEquals(Blocker.NO_GATEWAY, WormholeOpenCheck.replacingRun(mockSector.sector, store, chart), "No Colony Requirement defaults to off");

            ChartRuns.store(new ChartRun("busy", ChartIds.HYPERSPACE_LOCATION_ID, 0f, 0f, 1));
            assertEquals(Blocker.NO_GATEWAY, WormholeOpenCheck.replacingRun(mockSector.sector, store, chart), "an open run is replaced");
            ChartRuns.delete("busy");

            StarChartSettings.setNoColonyForTests(true);
            assertEquals(Blocker.NONE, WormholeOpenCheck.replacingRun(mockSector.sector, store, chart));
            StarChartSettings.setNoColonyForTests(StarChartSettings.DEFAULT_NO_COLONY);
        }
    }
}
