package exiledsector.loot;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.items.crafting.material.CraftingMaterials;
import exiledsector.items.crafting.material.MaterialItems;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LootTakenTest {

    private static final String FEEDSTOCK = ItemDisassembly.FEEDSTOCK_ITEM_ID;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void everyListenerHearsAboutTheTakenLootEvenIfOneBeforeItFails() {
        CargoAPI playerCargo = mock(CargoAPI.class);
        List<CargoAPI> heard = new ArrayList<>();
        LootTakenListener failing = cargo -> {
            throw new IllegalStateException("broken listener");
        };

        LootTaken.report(playerCargo, List.of(failing, heard::add, heard::add));

        assertEquals(List.of(playerCargo, playerCargo), heard);
    }

    @Test
    void takenFeedstockGoesStraightIntoStorageWhileMaterialsAreKeptOutOfCargo() {
        CargoAPI playerCargo = cargoCarryingFeedstock(7f);
        game.luna().set(CraftingMaterials.STORE_FIELD_ID, true);

        LootTaken.report();

        verify(playerCargo).removeItems(CargoAPI.CargoItemType.SPECIAL, MaterialItems.data(FEEDSTOCK), 7f);
        assertEquals(7, CraftingMaterials.forPlayer(playerCargo).stored(FEEDSTOCK));
    }

    @Test
    void takenFeedstockStaysInCargoWhileMaterialsAreKeptInCargo() {
        CargoAPI playerCargo = cargoCarryingFeedstock(7f);

        LootTaken.report();

        verify(playerCargo, never()).removeItems(any(), any(), anyFloat());
        assertEquals(0, CraftingMaterials.forPlayer(playerCargo).stored(FEEDSTOCK));
    }

    private CargoAPI cargoCarryingFeedstock(float quantity) {
        CampaignFleetAPI playerFleet = game.playerFleet();
        CargoAPI playerCargo = mock(CargoAPI.class);
        when(playerFleet.getCargo()).thenReturn(playerCargo);
        when(playerCargo.getQuantity(CargoAPI.CargoItemType.SPECIAL, MaterialItems.data(FEEDSTOCK))).thenReturn(quantity);
        return playerCargo;
    }
}
