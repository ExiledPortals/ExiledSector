package exiledsector.ui.market;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CoreUITabId;
import com.fs.starfarer.api.campaign.econ.EconomyAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MarketBenchTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final List<EveryFrameScript> transientScripts = new ArrayList<>();
    private CampaignUIAPI campaignUI;

    @BeforeEach
    void setUp() {
        SectorAPI sector = game.sector();
        campaignUI = game.campaignUI();
        doAnswer(invocation -> transientScripts.add(invocation.getArgument(0))).when(sector).addTransientScript(any());
    }

    @Test
    void openingTheDockedCargoScreenAddsTheBenchToThatMarket() {
        MarketAPI market = marketWith("open_market", "black_market");
        dockAt(market);

        new MarketBench().reportCargoScreenOpened();

        assertTrue(market.hasSubmarket(MarketBench.SUBMARKET_ID));
        assertEquals(1, transientScripts.size());
    }

    @Test
    void withTheSkillTreeOffNoMarketGetsABenchSinceNoHullItemsCanBeLoaded() {
        MarketAPI market = marketWith("open_market");
        dockAt(market);
        SkillTreeSetting.setEnabledForTests(false);

        new MarketBench().reportCargoScreenOpened();

        assertFalse(market.hasSubmarket(MarketBench.SUBMARKET_ID));
        assertTrue(transientScripts.isEmpty());
    }

    @Test
    void theCargoScreenInSpaceGetsNoBench() {
        new MarketBench().reportCargoScreenOpened();

        assertTrue(transientScripts.isEmpty());
    }

    @Test
    void aMarketWithoutSubmarketsGetsNoBench() {
        MarketAPI market = marketWith();
        dockAt(market);

        new MarketBench().reportCargoScreenOpened();

        assertFalse(market.hasSubmarket(MarketBench.SUBMARKET_ID));
        assertTrue(transientScripts.isEmpty());
    }

    @Test
    void aStorageOnlyStopGetsNoBench() {
        MarketAPI market = marketWith(MarketBench.STORAGE_ID);
        dockAt(market);

        new MarketBench().reportCargoScreenOpened();

        assertFalse(market.hasSubmarket(MarketBench.SUBMARKET_ID));
        assertTrue(transientScripts.isEmpty());
    }

    @Test
    void theBenchLeavesTheMarketWhenTheCargoScreenNeverShowsUp() {
        MarketAPI market = marketWith("open_market");
        dockAt(market);
        when(campaignUI.getCurrentCoreTab()).thenReturn(CoreUITabId.FLEET);
        new MarketBench().reportCargoScreenOpened();
        EveryFrameScript session = transientScripts.get(0);

        for (int frame = 0; frame < MarketBenchSession.MAX_WAIT_FRAMES; frame++) {
            session.advance(0f);
        }
        assertTrue(market.hasSubmarket(MarketBench.SUBMARKET_ID));
        session.advance(0f);

        assertTrue(session.isDone());
        assertFalse(market.hasSubmarket(MarketBench.SUBMARKET_ID));
    }

    @Test
    void savingRemovesTheBenchFirst() {
        MarketAPI market = marketWith("open_market");
        dockAt(market);
        new MarketBench().reportCargoScreenOpened();

        MarketBench.beforeGameSave();

        assertFalse(market.hasSubmarket(MarketBench.SUBMARKET_ID));
        assertTrue(transientScripts.get(0).isDone());
    }

    @Test
    void openingAnotherCargoScreenEndsTheEarlierVisit() {
        MarketAPI firstMarket = marketWith("open_market");
        MarketAPI secondMarket = marketWith("open_market");
        MarketBench listener = new MarketBench();
        dockAt(firstMarket);
        listener.reportCargoScreenOpened();
        dockAt(secondMarket);

        listener.reportCargoScreenOpened();

        assertFalse(firstMarket.hasSubmarket(MarketBench.SUBMARKET_ID));
        assertTrue(transientScripts.get(0).isDone());
        assertTrue(secondMarket.hasSubmarket(MarketBench.SUBMARKET_ID));
        assertFalse(transientScripts.get(1).isDone());
    }

    @Test
    void installingRemovesBenchesLeftInMarketsAndListensToCargoScreens() {
        MarketAPI market = marketWith("open_market", MarketBench.SUBMARKET_ID);
        EconomyAPI economy = mock(EconomyAPI.class);
        when(economy.getMarketsCopy()).thenReturn(List.of(market));
        ListenerManagerAPI listeners = mock(ListenerManagerAPI.class);
        SectorAPI sector = game.sector();
        when(sector.getEconomy()).thenReturn(economy);
        when(sector.getListenerManager()).thenReturn(listeners);

        MarketBench.install(sector);

        assertFalse(market.hasSubmarket(MarketBench.SUBMARKET_ID));
        verify(listeners).addListener(any(MarketBench.class), eq(true));
    }

    private static SubmarketAPI submarket(String specId) {
        SubmarketAPI submarket = mock(SubmarketAPI.class);
        when(submarket.getSpecId()).thenReturn(specId);
        return submarket;
    }

    private void dockAt(MarketAPI market) {
        SectorEntityToken station = mock(SectorEntityToken.class);
        when(station.getMarket()).thenReturn(market);
        InteractionDialogAPI dialog = mock(InteractionDialogAPI.class);
        when(dialog.getInteractionTarget()).thenReturn(station);
        when(campaignUI.getCurrentInteractionDialog()).thenReturn(dialog);
    }

    private static MarketAPI marketWith(String... submarketIds) {
        Set<String> heldIds = new LinkedHashSet<>(List.of(submarketIds));
        MarketAPI market = mock(MarketAPI.class);
        when(market.hasSubmarket(anyString())).thenAnswer(invocation -> heldIds.contains(invocation.<String>getArgument(0)));
        doAnswer(invocation -> {
            heldIds.add(invocation.getArgument(0));
            return null;
        }).when(market).addSubmarket(anyString());
        doAnswer(invocation -> {
            heldIds.remove(invocation.<String>getArgument(0));
            return null;
        }).when(market).removeSubmarket(anyString());
        when(market.getSubmarketsCopy()).thenAnswer(invocation -> heldIds.stream().map(MarketBenchTest::submarket).toList());
        return market;
    }
}
