package exiledsector.ui.refit;

import exiledsector.items.lpc.UnlockedLpcSpecs;
import exiledsector.items.weapon.UnlockedWeaponSpecs;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UnlockedPickerRowsTest {

    private static final float ITEM_HEIGHT = 75f;
    private static final float ITEM_PAD = 3f;

    private static float vanillaListHeight(int visibleRows) {
        return 78f * visibleRows - 3f;
    }

    @Test
    void everyRowThatIsNotAnUnlockedWeaponIsRemoved() {
        Object ordinary = new Object();
        Object unlocked = new Object();
        Object unreadable = new Object();
        Map<Object, String> weaponIdsByRow = Map.of(ordinary, "lightmortar", unlocked, UnlockedWeaponSpecs.specId("aaa"));

        List<Object> removedRows = UnlockedPickerRows.rowsToRemove(List.of(ordinary, unlocked, unreadable), weaponIdsByRow::get,
                UnlockedWeaponSpecs::isUnlockedWeaponId);

        assertEquals(List.of(ordinary, unreadable), removedRows);
    }

    @Test
    void aListOfOnlyUnlockedWeaponsLosesNothing() {
        Object unlocked = new Object();

        assertEquals(List.of(), UnlockedPickerRows.rowsToRemove(List.of(unlocked), row -> UnlockedWeaponSpecs.specId("aaa"),
                UnlockedWeaponSpecs::isUnlockedWeaponId));
    }

    @Test
    void aFighterPickerKeepsOnlyPrivateWingRows() {
        Object talons = new Object();
        Object unlocked = new Object();
        Map<Object, String> wingIdsByRow = Map.of(talons, "talon_wing", unlocked, UnlockedLpcSpecs.specId("aaa"));

        assertEquals(List.of(talons), UnlockedPickerRows.rowsToRemove(List.of(talons, unlocked), wingIdsByRow::get, UnlockedLpcSpecs::isUnlockedLpcId));
    }

    @Test
    void theListShrinksToTheRowsLeft() {
        assertEquals(2, UnlockedPickerRows.visibleRows(2, vanillaListHeight(7), ITEM_HEIGHT, ITEM_PAD));
        assertEquals(vanillaListHeight(2), UnlockedPickerRows.listHeight(2, ITEM_HEIGHT, ITEM_PAD));
    }

    @Test
    void theListNeverGrowsPastTheRowsVanillaGaveIt() {
        assertEquals(6, UnlockedPickerRows.visibleRows(12, vanillaListHeight(6), ITEM_HEIGHT, ITEM_PAD));
    }

    @Test
    void anEmptyListKeepsOneRow() {
        assertEquals(1, UnlockedPickerRows.visibleRows(0, vanillaListHeight(4), ITEM_HEIGHT, ITEM_PAD));
    }
}
