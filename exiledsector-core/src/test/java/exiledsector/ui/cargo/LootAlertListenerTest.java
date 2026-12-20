package exiledsector.ui.cargo;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class LootAlertListenerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static CargoAPI cargoWith(String itemId) {
        CargoStackAPI stack = mock(CargoStackAPI.class);
        when(stack.getSpecialDataIfSpecial()).thenReturn(new SpecialItemData(itemId, null));
        CargoAPI cargo = mock(CargoAPI.class);
        when(cargo.getStacksCopy()).thenReturn(List.of(stack));
        return cargo;
    }

    private static SubmarketAPI submarket(String marketId, CargoAPI cargo) {
        MarketAPI market = mock(MarketAPI.class);
        when(market.getId()).thenReturn(marketId);
        SubmarketAPI submarket = mock(SubmarketAPI.class);
        when(submarket.getMarket()).thenReturn(market);
        when(submarket.getCargo()).thenReturn(cargo);
        return submarket;
    }

    private LootAlertListener.Watcher addedWatcher() {
        ArgumentCaptor<EveryFrameScript> added = ArgumentCaptor.forClass(EveryFrameScript.class);
        verify(game.sector()).addTransientScript(added.capture());
        return assertInstanceOf(LootAlertListener.Watcher.class, added.getValue());
    }

    @Test
    void watchesTheLootScreensStorageInsteadOfTheReportedLoot() {
        LootAlertListener listener = new LootAlertListener();
        CargoAPI loot = cargoWith(Nanoswarm.IMMUTABLE.itemId());
        CargoAPI shown = mock(CargoAPI.class);

        listener.reportAboutToShowLootToPlayer(loot, null);
        listener.reportSubmarketCargoAndShipsUpdated(submarket("some_market", mock(CargoAPI.class)));
        listener.reportSubmarketCargoAndShipsUpdated(submarket(LootAlertListener.LOOT_MARKET_ID, shown));

        assertSame(shown, addedWatcher().watchedCargo());
    }

    @Test
    void ignoresStorageUpdatesOnceTheWatcherHasStarted() {
        LootAlertListener listener = new LootAlertListener();
        CargoAPI loot = cargoWith(Nanoswarm.IMMUTABLE.itemId());
        listener.reportAboutToShowLootToPlayer(loot, null);
        LootAlertListener.Watcher watcher = addedWatcher();
        watcher.advance(0f);

        listener.reportSubmarketCargoAndShipsUpdated(submarket(LootAlertListener.LOOT_MARKET_ID, mock(CargoAPI.class)));

        assertSame(loot, watcher.watchedCargo());
    }

    @Test
    void lootWithoutAlertsAddsNoScript() {
        LootAlertListener listener = new LootAlertListener();
        listener.reportAboutToShowLootToPlayer(cargoWith(ItemDisassembly.FEEDSTOCK_ITEM_ID), null);

        verify(game.sector(), never()).addTransientScript(any(EveryFrameScript.class));
    }
}
