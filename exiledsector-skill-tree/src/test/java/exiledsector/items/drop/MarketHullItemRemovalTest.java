package exiledsector.items.drop;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.econ.EconomyAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static exiledsector.items.HullItemRows.row;
import static exiledsector.items.HullItemRows.uniqueRow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MarketHullItemRemovalTest {

    private static final String BRIDGE = "bridge_basic";
    private static final String RELIC = "bridge_relic";
    private static final String DOCTRINE = "doctrine_archive_hegemony";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private EconomyAPI economy;

    @BeforeEach
    void setUp() throws Exception {
        TestItemRows.register(new JSONArray()
                .put(row(BRIDGE, "bridge", "HULL_PERCENT:4:6"))
                .put(uniqueRow(RELIC, "bridge", "HULL_PERCENT:4:6"))
                .put(new JSONObject().put("id", DOCTRINE).put("name", DOCTRINE).put("rarity", "10").put("kind", SubroutineDefinitions.DOCTRINE_ARCHIVE_KIND)));
        economy = mock(EconomyAPI.class);
        when(game.sector().getEconomy()).thenReturn(economy);
    }

    private static SpecialItemData listing(String definitionId, long seed) {
        return ItemData.rolled(ItemDefinitions.get(definitionId), seed).toMarketListing();
    }

    private static CargoStackAPI stack(SpecialItemData special) {
        CargoStackAPI stack = mock(CargoStackAPI.class);
        when(stack.isSpecialStack()).thenReturn(true);
        when(stack.getSpecialDataIfSpecial()).thenReturn(special);
        when(stack.getSize()).thenReturn(1f);
        return stack;
    }

    private static CargoAPI cargoWith(CargoStackAPI... stacks) {
        CargoAPI cargo = mock(CargoAPI.class);
        when(cargo.getStacksCopy()).thenReturn(List.of(stacks));
        return cargo;
    }

    private static SubmarketAPI submarket(CargoAPI cargo) {
        SubmarketAPI submarket = mock(SubmarketAPI.class);
        when(submarket.getCargoNullOk()).thenReturn(cargo);
        return submarket;
    }

    private void marketsWith(SubmarketAPI... submarkets) {
        MarketAPI market = mock(MarketAPI.class);
        when(market.getSubmarketsCopy()).thenReturn(List.of(submarkets));
        when(economy.getMarketsCopy()).thenReturn(List.of(market));
    }

    @Test
    void hullItemListingsLeaveEveryMarketButItemsThePlayerSoldAndOtherListingsStay() {
        CargoStackAPI listedBridge = stack(listing(BRIDGE, 1L));
        CargoStackAPI listedRelic = stack(listing(RELIC, 2L));
        CargoStackAPI soldBridge = stack(ItemData.rolled(ItemDefinitions.get(BRIDGE), 3L).toSpecialItem());
        CargoStackAPI listedDoctrine = stack(listing(DOCTRINE, 4L));
        CargoStackAPI listedBlackMarketBridge = stack(listing(BRIDGE, 5L));
        CargoAPI openMarket = cargoWith(listedBridge, listedRelic, soldBridge, listedDoctrine);
        CargoAPI blackMarket = cargoWith(listedBlackMarketBridge);
        marketsWith(submarket(openMarket), submarket(blackMarket), submarket(null));

        MarketHullItemRemoval.removeOnce(game.sector());

        verify(openMarket).removeStack(listedBridge);
        verify(openMarket).removeStack(listedRelic);
        verify(openMarket, never()).removeStack(soldBridge);
        verify(openMarket, never()).removeStack(listedDoctrine);
        verify(blackMarket).removeStack(listedBlackMarketBridge);
        assertEquals(Boolean.TRUE, game.persistentData().get(MarketHullItemRemoval.DONE_KEY));
    }

    @Test
    void aBoughtListingThePlayerMovedIntoStorageStaysForTheStorageConversion() {
        CargoStackAPI storedBridge = stack(listing(BRIDGE, 1L));
        CargoAPI storageCargo = cargoWith(storedBridge);
        SubmarketAPI storage = submarket(storageCargo);
        when(storage.getSpecId()).thenReturn(Submarkets.SUBMARKET_STORAGE);
        marketsWith(storage);

        MarketHullItemRemoval.removeOnce(game.sector());

        verify(storageCargo, never()).removeStack(any());
    }

    @Test
    void itRunsOncePerSave() {
        CargoStackAPI listedBridge = stack(listing(BRIDGE, 1L));
        CargoAPI openMarket = cargoWith(listedBridge);
        marketsWith(submarket(openMarket));
        game.persistentData().put(MarketHullItemRemoval.DONE_KEY, Boolean.TRUE);

        MarketHullItemRemoval.removeOnce(game.sector());

        verify(openMarket, never()).removeStack(any());
    }
}
