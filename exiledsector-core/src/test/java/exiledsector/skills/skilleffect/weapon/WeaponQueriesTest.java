package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class WeaponQueriesTest {

    private static WeaponAPI missileLauncher() {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getSlot()).thenReturn(mock(WeaponSlotAPI.class));
        when(weapon.getType()).thenReturn(WeaponAPI.WeaponType.MISSILE);
        when(weapon.usesAmmo()).thenReturn(true);
        return weapon;
    }

    @Test
    void aMissileWeaponWithAmmoInAFittedSlotIsAnAmmoLauncher() {
        assertTrue(WeaponQueries.isAmmoLauncher(missileLauncher()));
    }

    @Test
    void weaponsWithoutAmmoOrOfAnotherTypeAreNotAmmoLaunchers() {
        WeaponAPI regenerating = missileLauncher();
        when(regenerating.usesAmmo()).thenReturn(false);
        WeaponAPI ballistic = missileLauncher();
        when(ballistic.getType()).thenReturn(WeaponAPI.WeaponType.BALLISTIC);
        WeaponAPI decorative = missileLauncher();
        when(decorative.isDecorative()).thenReturn(true);

        assertFalse(WeaponQueries.isAmmoLauncher(regenerating));
        assertFalse(WeaponQueries.isAmmoLauncher(ballistic));
        assertFalse(WeaponQueries.isAmmoLauncher(decorative));
    }

    @Test
    void launchersInSystemOrDecorativeSlotsOrWithNoSlotAreLeftOut() {
        WeaponAPI system = missileLauncher();
        when(system.getSlot().isSystemSlot()).thenReturn(true);
        WeaponAPI decorativeSlot = missileLauncher();
        when(decorativeSlot.getSlot().isDecorative()).thenReturn(true);
        WeaponAPI slotless = missileLauncher();
        when(slotless.getSlot()).thenReturn(null);

        assertFalse(WeaponQueries.isAmmoLauncher(system));
        assertFalse(WeaponQueries.isAmmoLauncher(decorativeSlot));
        assertFalse(WeaponQueries.isAmmoLauncher(slotless));
    }

    @Test
    void matchingKeepsTheShipsWeaponsThatQualifyInOrder() {
        WeaponAPI first = missileLauncher();
        WeaponAPI skipped = missileLauncher();
        WeaponAPI second = missileLauncher();
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getAllWeapons()).thenReturn(List.of(first, skipped, second));

        assertEquals(List.of(first, second), WeaponQueries.matching(ship, weapon -> weapon != skipped));
    }
}
