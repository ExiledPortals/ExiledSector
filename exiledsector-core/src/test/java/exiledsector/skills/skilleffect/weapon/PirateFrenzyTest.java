package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

class PirateFrenzyTest {

    private static final String FRENZY_MOD_ID = "exiledSector_pirateFrenzy_raider";

    private static ShipAPI ship() {
        return TestShip.ship("raider").build();
    }

    static int stacks(ShipAPI ship) {
        MutableStat.StatMod rateOfFire = ship.getMutableStats().getBallisticRoFMult().getPercentStatMod(FRENZY_MOD_ID);
        return rateOfFire == null ? 0 : Math.round(rateOfFire.getValue() / PirateFrenzy.RATE_OF_FIRE_PERCENT_PER_STACK);
    }

    @Test
    void eachStackRaisesWeaponRateOfFireAndCutsWeaponFluxCost() {
        ShipAPI ship = ship();
        PirateFrenzy frenzy = new PirateFrenzy(ship);
        MutableShipStatsAPI stats = ship.getMutableStats();

        frenzy.gain();
        assertEquals(PirateFrenzy.RATE_OF_FIRE_PERCENT_PER_STACK, stats.getBallisticRoFMult().getPercentStatMod(FRENZY_MOD_ID).getValue());
        assertEquals(-PirateFrenzy.FLUX_COST_REDUCTION_PERCENT_PER_STACK, stats.getEnergyWeaponFluxCostMod().getPercentBonus(FRENZY_MOD_ID).getValue());

        frenzy.gain();
        assertEquals(2, stacks(ship));
        assertEquals(2f * PirateFrenzy.RATE_OF_FIRE_PERCENT_PER_STACK, stats.getMissileRoFMult().getPercentStatMod(FRENZY_MOD_ID).getValue());
        assertEquals(-2f * PirateFrenzy.FLUX_COST_REDUCTION_PERCENT_PER_STACK,
                stats.getBallisticWeaponFluxCostMod().getPercentBonus(FRENZY_MOD_ID).getValue());
    }

    @Test
    void eachStackExpiresOnItsOwnTimer() {
        ShipAPI ship = ship();
        PirateFrenzy frenzy = new PirateFrenzy(ship);

        frenzy.gain();
        frenzy.advance(4f);
        frenzy.gain();
        frenzy.advance(PirateFrenzy.STACK_SECONDS - 4f);
        assertEquals(1, stacks(ship));

        frenzy.advance(4f);
        assertEquals(0, stacks(ship));
        assertNull(ship.getMutableStats().getEnergyRoFMult().getPercentStatMod(FRENZY_MOD_ID));
    }

    @Test
    void extraSecondsLengthenEveryStack() {
        ShipAPI ship = TestShip.ship("raider").dynamic(PirateFrenzy.EXTRA_SECONDS_KEY, 5f).build();
        PirateFrenzy frenzy = new PirateFrenzy(ship);

        frenzy.gain();
        frenzy.advance(PirateFrenzy.STACK_SECONDS + 4f);
        assertEquals(1, stacks(ship));

        frenzy.advance(1f);
        assertEquals(0, stacks(ship));
    }

    @Test
    void aStackGainedAtTheCapReplacesTheOldest() {
        ShipAPI ship = ship();
        PirateFrenzy frenzy = new PirateFrenzy(ship);

        frenzy.gain();
        frenzy.advance(5f);
        for (int i = 0; i < PirateFrenzy.MAX_STACKS; i++) {
            frenzy.gain();
        }
        assertEquals(PirateFrenzy.MAX_STACKS, stacks(ship));

        frenzy.advance(PirateFrenzy.STACK_SECONDS - 1f);
        assertEquals(PirateFrenzy.MAX_STACKS, stacks(ship));
        frenzy.advance(1f);
        assertEquals(0, stacks(ship));
    }

    @Test
    void aDestroyedShipLosesEveryStackAndGainsNoMore() {
        ShipAPI ship = ship();
        PirateFrenzy frenzy = new PirateFrenzy(ship);
        frenzy.gain();

        when(ship.isAlive()).thenReturn(false);
        frenzy.advance(0.1f);
        frenzy.gain();

        assertEquals(0, stacks(ship));
    }
}
