package exiledsector.ui.refit;

import com.fs.starfarer.api.loading.WingRole;
import exiledsector.items.ItemStore;
import exiledsector.items.lpc.FakeWingSpec;
import exiledsector.items.lpc.UnlockedLpc;
import exiledsector.items.lpc.UnlockedLpcFixtures;
import exiledsector.items.lpc.UnlockedLpcSpecs;
import exiledsector.items.unlocked.UnlockedItemsSettings;
import exiledsector.items.weapon.UnlockedWeapon;
import exiledsector.items.weapon.UnlockedWeaponFixtures;
import exiledsector.items.weapon.UnlockedWeaponSpecs;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PickerKindTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void eachPickerTellsOnlyItsOwnUnlockedSpecsApart() {
        String unlockedWeaponId = UnlockedWeaponSpecs.ID_PREFIX + "aaa";
        String unlockedWingId = UnlockedLpcSpecs.ID_PREFIX + "bbb";

        assertTrue(WeaponPickerKind.INSTANCE.isUnlockedId(unlockedWeaponId));
        assertFalse(WeaponPickerKind.INSTANCE.isUnlockedId(unlockedWingId));
        assertFalse(WeaponPickerKind.INSTANCE.isUnlockedId("lightmortar"));
        assertTrue(FighterPickerKind.INSTANCE.isUnlockedId(unlockedWingId));
        assertFalse(FighterPickerKind.INSTANCE.isUnlockedId(unlockedWeaponId));
    }

    @Test
    void eachPickerListsOnlyItsOwnOwnedItems() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());
        UnlockedLpcFixtures.install(FakeWingSpec.wing("talon_wing", WingRole.INTERCEPTOR));
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(ItemStore.get(), "lightmortar", "aaa");
        UnlockedLpc lpc = UnlockedLpcFixtures.lpc(ItemStore.get(), "talon_wing", "bbb");

        assertEquals(Map.of(weapon.specId(), weapon), WeaponPickerKind.INSTANCE.ownedBySpecId());
        assertEquals(Map.of(lpc.specId(), lpc), FighterPickerKind.INSTANCE.ownedBySpecId());
    }

    @Test
    void switchingTheDomainOffTurnsBothPickersOff() {
        assertTrue(WeaponPickerKind.INSTANCE.familyOn());
        assertTrue(FighterPickerKind.INSTANCE.familyOn());

        game.luna().set(UnlockedItemsSettings.ENABLED_FIELD_ID, false);
        UnlockedItemsSettings.reload();

        assertFalse(WeaponPickerKind.INSTANCE.familyOn());
        assertFalse(FighterPickerKind.INSTANCE.familyOn());
    }
}
