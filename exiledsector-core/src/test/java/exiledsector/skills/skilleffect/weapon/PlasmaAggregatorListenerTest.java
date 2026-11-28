package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import exiledsector.skills.skilleffect.CombatTestShips;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.mockito.AdditionalMatchers.eq;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlasmaAggregatorListenerTest {

    private static WeaponAPI weapon(WeaponType type, WeaponType slotType, boolean beam) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        WeaponSlotAPI slot = mock(WeaponSlotAPI.class);
        when(slot.getWeaponType()).thenReturn(slotType);
        when(weapon.getSlot()).thenReturn(slot);
        when(weapon.getType()).thenReturn(type);
        when(weapon.isBeam()).thenReturn(beam);
        return weapon;
    }

    private static ShipAPI ship(List<WeaponAPI> weapons) {
        ShipAPI ship = CombatTestShips.shipWithDeepStats()
                .dynamic(PlasmaAggregatorListener.FIRE_RATE_PERCENT_KEY, 40f)
                .dynamic(PlasmaAggregatorListener.FLUX_COST_PERCENT_KEY, 20f)
                .alive()
                .id("aggregator")
                .build();
        when(ship.getAllWeapons()).thenReturn(weapons);
        FluxTrackerAPI flux = mock(FluxTrackerAPI.class);
        when(flux.getCurrFlux()).thenReturn(500f);
        when(flux.getHardFlux()).thenReturn(100f);
        when(ship.getFluxTracker()).thenReturn(flux);
        return ship;
    }

    @Test
    void synergyWeaponsCoolDownFaster() {
        WeaponAPI synergy = weapon(WeaponType.SYNERGY, WeaponType.SYNERGY, false);
        when(synergy.getCooldownRemaining()).thenReturn(1f);

        new PlasmaAggregatorListener(ship(List.of(synergy))).advance(0.5f);

        verify(synergy).setRemainingCooldownTo(eq(0.8f, 1e-5f));
    }

    @Test
    void energyWeaponsInSynergyMountsDoNotFireFaster() {
        WeaponAPI energy = weapon(WeaponType.ENERGY, WeaponType.SYNERGY, false);
        when(energy.getCooldownRemaining()).thenReturn(1f);

        new PlasmaAggregatorListener(ship(List.of(energy))).advance(0.5f);

        verify(energy, never()).setRemainingCooldownTo(anyFloat());
    }

    @Test
    void eachShotFromASynergyMountRefundsAShareOfItsFluxOnce() {
        WeaponAPI energy = weapon(WeaponType.ENERGY, WeaponType.SYNERGY, false);
        when(energy.getFluxCostToFire()).thenReturn(100f);
        when(energy.isFiring()).thenReturn(false, true, true);
        ShipAPI ship = ship(List.of(energy));
        PlasmaAggregatorListener listener = new PlasmaAggregatorListener(ship);

        listener.advance(0.1f);
        listener.advance(0.1f);
        listener.advance(0.1f);

        verify(ship.getFluxTracker()).decreaseFlux(eq(20f, 1e-5f));
    }

    @Test
    void aSynergyMountConvertedToAnotherTypeStillRefundsItsShots() {
        WeaponAPI energy = weapon(WeaponType.ENERGY, WeaponType.UNIVERSAL, false);
        when(energy.getSlot().getId()).thenReturn("WS0001");
        when(energy.getFluxCostToFire()).thenReturn(100f);
        when(energy.isFiring()).thenReturn(false, true);
        ShipAPI ship = ship(List.of(energy));
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.hasTag(WeaponSlotConversion.HULL_TAG)).thenReturn(true);
        when(hullSpec.getTags()).thenReturn(Set.of(WeaponSlotConversion.HULL_TAG, WeaponSlotConversion.SLOT_TAG_PREFIX + "WS0001:SYNERGY"));
        when(ship.getHullSpec()).thenReturn(hullSpec);
        PlasmaAggregatorListener listener = new PlasmaAggregatorListener(ship);

        listener.advance(0.1f);
        listener.advance(0.1f);

        verify(ship.getFluxTracker()).decreaseFlux(eq(20f, 1e-5f));
    }

    @Test
    void weaponsOutsideSynergyMountsRefundNothing() {
        WeaponAPI energy = weapon(WeaponType.ENERGY, WeaponType.ENERGY, false);
        when(energy.getFluxCostToFire()).thenReturn(100f);
        when(energy.isFiring()).thenReturn(false, true);
        ShipAPI ship = ship(List.of(energy));
        PlasmaAggregatorListener listener = new PlasmaAggregatorListener(ship);

        listener.advance(0.1f);
        listener.advance(0.1f);

        verify(ship.getFluxTracker(), never()).decreaseFlux(anyFloat());
    }

    @Test
    void firingSustainedBeamsInSynergyMountsDissipateAShareOfTheirFlux() {
        WeaponAPI beam = weapon(WeaponType.ENERGY, WeaponType.SYNERGY, true);
        when(beam.getFluxCostToFire()).thenReturn(150f);
        when(beam.isFiring()).thenReturn(true);
        ShipAPI ship = ship(List.of(beam));

        new PlasmaAggregatorListener(ship).advance(0.1f);

        verify(ship.getMutableStats().getFluxDissipation()).modifyFlat(anyString(), eq(30f, 1e-5f));
    }
}
