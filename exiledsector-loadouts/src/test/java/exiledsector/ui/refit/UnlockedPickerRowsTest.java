package exiledsector.ui.refit;

import exiledsector.items.lpc.UnlockedLpcSpecs;
import exiledsector.items.weapon.UnlockedWeaponSpecs;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UnlockedPickerRowsTest {

    @Test
    void everyRowThatIsNotAnUnlockedWeaponIsRemoved() {
        Object ordinary = new Object();
        Object unlocked = new Object();
        Object unreadable = new Object();
        Map<Object, String> weaponIdsByRow = Map.of(ordinary, "lightmortar", unlocked, UnlockedWeaponSpecs.ID_PREFIX + "aaa");

        List<Object> removedRows = UnlockedPickerRows.rowsToRemove(List.of(ordinary, unlocked, unreadable), weaponIdsByRow::get,
                UnlockedWeaponSpecs::isUnlockedWeaponId);

        assertEquals(List.of(ordinary, unreadable), removedRows);
    }

    @Test
    void aListOfOnlyUnlockedWeaponsLosesNothing() {
        Object unlocked = new Object();

        assertEquals(List.of(), UnlockedPickerRows.rowsToRemove(List.of(unlocked), row -> UnlockedWeaponSpecs.ID_PREFIX + "aaa",
                UnlockedWeaponSpecs::isUnlockedWeaponId));
    }

    @Test
    void aFighterPickerKeepsOnlyPrivateWingRows() {
        Object talons = new Object();
        Object unlocked = new Object();
        Map<Object, String> wingIdsByRow = Map.of(talons, "talon_wing", unlocked, UnlockedLpcSpecs.ID_PREFIX + "aaa");

        assertEquals(List.of(talons), UnlockedPickerRows.rowsToRemove(List.of(talons, unlocked), wingIdsByRow::get, UnlockedLpcSpecs::isUnlockedLpcId));
    }
}
