package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReserveRacksListenerTest {

    private static WeaponAPI launcher(int maxAmmo) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        WeaponSlotAPI slot = mock(WeaponSlotAPI.class);
        when(weapon.getSlot()).thenReturn(slot);
        when(weapon.getType()).thenReturn(WeaponAPI.WeaponType.MISSILE);
        when(weapon.usesAmmo()).thenReturn(true);
        when(weapon.getMaxAmmo()).thenReturn(maxAmmo);
        return weapon;
    }

    private static ShipAPI shipWith(float reloadPercent, List<WeaponAPI> weapons) {
        ShipAPI ship = TestShip.withDynamic(ReserveRacksListener.RELOAD_PERCENT_KEY, reloadPercent);
        when(ship.getAllWeapons()).thenReturn(weapons);
        return ship;
    }

    @Test
    void onlyAmmoLaunchersWithSomeMaximumAmmoHoldAReserve() {
        assertTrue(ReserveRacksListener.holdsReserve(launcher(4)));
        assertFalse(ReserveRacksListener.holdsReserve(launcher(0)));
    }

    @Test
    void theReloadIsAShareOfMaximumAmmoOfAtLeastOneRound() {
        assertEquals(4, ReserveRacksListener.reloadedAmmo(4, 100f));
        assertEquals(2, ReserveRacksListener.reloadedAmmo(4, 50f));
        assertEquals(1, ReserveRacksListener.reloadedAmmo(2, 10f));
        assertEquals(4, ReserveRacksListener.reloadedAmmo(4, 300f));
    }

    @Test
    void eachLauncherReloadsOnlyTheFirstTimeItRunsDry() {
        WeaponAPI launcher = launcher(4);
        when(launcher.getAmmo()).thenReturn(2, 0, 0, 0);
        ReserveRacksListener listener = new ReserveRacksListener(shipWith(100f, List.of(launcher)));

        for (int i = 0; i < 4; i++) {
            listener.advance(0.5f);
        }

        verify(launcher, times(1)).setAmmo(4);
    }

    @Test
    void aShipWithoutTheEffectNeverReloads() {
        WeaponAPI launcher = launcher(4);
        when(launcher.getAmmo()).thenReturn(0);
        ReserveRacksListener listener = new ReserveRacksListener(shipWith(0f, List.of(launcher)));

        listener.advance(0.5f);

        verify(launcher, never()).setAmmo(anyInt());
    }
}
