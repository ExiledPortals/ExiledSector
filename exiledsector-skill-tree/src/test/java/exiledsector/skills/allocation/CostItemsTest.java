package exiledsector.skills.allocation;

import com.fs.starfarer.api.campaign.CargoAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CostItemsTest {

    private static final String ITEM_ID = "alpha_core";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static CargoAPI cargoHolding(float quantity) {
        CargoAPI cargo = mock(CargoAPI.class);
        when(cargo.getCommodityQuantity(ITEM_ID)).thenReturn(quantity);
        return cargo;
    }

    @Test
    void heldItemsAddUpAcrossTheFleetCargoAndDockedStorage() {
        assertEquals(5f, CostItems.heldAcross(List.of(cargoHolding(2f), cargoHolding(3f)), ITEM_ID));
        assertEquals(0f, CostItems.heldAcross(List.of(), ITEM_ID));
    }

    @Test
    void paymentEmptiesTheFleetCargoBeforeTouchingStorage() {
        CargoAPI fleetCargo = cargoHolding(2f);
        CargoAPI storageCargo = cargoHolding(3f);

        CostItems.removeAcross(List.of(fleetCargo, storageCargo), ITEM_ID, 4f);

        verify(fleetCargo).removeCommodity(ITEM_ID, 2f);
        verify(storageCargo).removeCommodity(ITEM_ID, 2f);
    }

    @Test
    void storageIsLeftAloneWhenTheFleetCargoCoversTheCost() {
        CargoAPI fleetCargo = cargoHolding(3f);
        CargoAPI storageCargo = cargoHolding(3f);

        CostItems.removeAcross(List.of(fleetCargo, storageCargo), ITEM_ID, 3f);

        verify(fleetCargo).removeCommodity(ITEM_ID, 3f);
        verify(storageCargo, never()).removeCommodity(eq(ITEM_ID), anyFloat());
    }
}
