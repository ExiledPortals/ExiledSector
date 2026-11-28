package exiledsector.items.schematic;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShipSchematicTest {

    private static final ShipSchematic SCHEMATIC = new ShipSchematic() {
        @Override
        public SpecialItemData toSpecialItem() {
            return new SpecialItemData("test_schematic", null);
        }

        @Override
        public String displayName() {
            return "Test Schematic";
        }
    };

    @Test
    void heldCountsTheSchematicInCargoAndNothingWithoutCargo() {
        CargoAPI cargo = mock(CargoAPI.class);
        when(cargo.getQuantity(eq(CargoAPI.CargoItemType.SPECIAL), any())).thenReturn(2f);

        assertEquals(2, SCHEMATIC.heldIn(cargo));
        assertEquals(0, SCHEMATIC.heldIn(null));
    }

    @Test
    void takingOneRemovesASingleSchematicOnlyWhenOneIsHeld() {
        CargoAPI stocked = mock(CargoAPI.class);
        when(stocked.getQuantity(eq(CargoAPI.CargoItemType.SPECIAL), any())).thenReturn(1f);
        CargoAPI empty = mock(CargoAPI.class);

        assertTrue(SCHEMATIC.takeOneFrom(stocked));
        verify(stocked).removeItems(eq(CargoAPI.CargoItemType.SPECIAL), any(), eq(1f));
        assertFalse(SCHEMATIC.takeOneFrom(empty));
        verify(empty, never()).removeItems(any(), any(), anyFloat());
        assertFalse(SCHEMATIC.takeOneFrom(null));
    }
}
