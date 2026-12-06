package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BorrowedGraceListenerTest {

    private static final String GRACE_MOD_ID = "exiledSector_seraphsGrace_grace";

    private static ShipAPI ship(String id, int owner, Map<String, Float> magnitudes) {
        return TestShip.ship(id).owner(owner).dynamic(magnitudes).build();
    }

    private static ApplyDamageResultAPI hit(float armor, float hull) {
        ApplyDamageResultAPI result = mock(ApplyDamageResultAPI.class);
        when(result.getTotalDamageToArmor()).thenReturn(armor);
        when(result.getDamageToHull()).thenReturn(hull);
        return result;
    }

    private static ShipAPI graceShip(float maxStacks) {
        return ship("grace", 0, Map.of(BorrowedGraceListener.MAX_STACKS_KEY, maxStacks));
    }

    @Test
    void graceStacksBuildFromArmorAndHullDamageTakenAndKeepTheRemainder() {
        ShipAPI ship = graceShip(20f);
        BorrowedGraceListener grace = new BorrowedGraceListener(ship);
        MutableShipStatsAPI stats = ship.getMutableStats();

        grace.reportDamageApplied(null, mock(ShipAPI.class), hit(500f, 500f));
        assertEquals(0, grace.stacks());

        grace.reportDamageApplied(null, ship, hit(90f, 60f));
        assertEquals(1, grace.stacks());
        assertEquals(1f, stats.getMaxSpeed().getPercentStatMod(GRACE_MOD_ID).getValue(), 1e-4f);
        assertEquals(-1f, stats.getHullDamageTakenMult().getPercentStatMod(GRACE_MOD_ID).getValue(), 1e-4f);
        assertEquals(-1f, stats.getEnergyWeaponFluxCostMod().getPercentBonus(GRACE_MOD_ID).getValue(), 1e-4f);

        grace.reportDamageApplied(null, ship, hit(0f, 60f));
        assertEquals(2, grace.stacks());
        assertEquals(2f, stats.getFluxDissipation().getPercentStatMod(GRACE_MOD_ID).getValue(), 1e-4f);
    }

    @Test
    void slowStacksAloneComeEvery150DamageWithTheFullStackEffect() {
        ShipAPI ship = ship("grace", 0, Map.of(BorrowedGraceListener.SLOW_MAX_STACKS_KEY, 10f));
        BorrowedGraceListener grace = new BorrowedGraceListener(ship);

        grace.reportDamageApplied(null, ship, hit(0f, 100f));
        assertEquals(0, grace.stacks());

        grace.reportDamageApplied(null, ship, hit(50f, 0f));
        assertEquals(1, grace.stacks());
        assertEquals(BorrowedGraceListener.PERCENT_PER_STACK, ship.getMutableStats().getMaxSpeed().getPercentStatMod(GRACE_MOD_ID).getValue(), 1e-4f);
    }

    @Test
    void theNodeAndSlowStacksShareOnePoolAtTheNodesFasterRate() {
        ShipAPI ship = ship("grace", 0, Map.of(BorrowedGraceListener.MAX_STACKS_KEY, 2f, BorrowedGraceListener.SLOW_MAX_STACKS_KEY, 1f));
        BorrowedGraceListener grace = new BorrowedGraceListener(ship);

        assertEquals(3, grace.maxStacks());
        assertEquals(BorrowedGraceListener.DAMAGE_PER_STACK, grace.damagePerStack());
        grace.reportDamageApplied(null, ship, hit(0f, 400f));
        assertEquals(3, grace.stacks());
    }

    @Test
    void graceStacksExpireAfterTheirDurationButNotWhilePhased() {
        ShipAPI ship = graceShip(20f);
        BorrowedGraceListener grace = new BorrowedGraceListener(ship);

        grace.reportDamageApplied(null, ship, hit(0f, 100f));
        when(ship.isPhased()).thenReturn(true);
        grace.advance(BorrowedGraceListener.STACK_DURATION_SECONDS * 2f);
        assertEquals(1, grace.stacks());

        when(ship.isPhased()).thenReturn(false);
        grace.advance(BorrowedGraceListener.STACK_DURATION_SECONDS);
        assertEquals(0, grace.stacks());
        assertNull(ship.getMutableStats().getMaxSpeed().getPercentStatMod(GRACE_MOD_ID));
    }

    @Test
    void graceReplacesTheOldestStackAtTheCap() {
        ShipAPI ship = graceShip(2f);
        BorrowedGraceListener grace = new BorrowedGraceListener(ship);

        grace.reportDamageApplied(null, ship, hit(0f, 100f));
        grace.advance(10f);
        grace.reportDamageApplied(null, ship, hit(0f, 200f));
        assertEquals(2, grace.stacks());

        grace.advance(BorrowedGraceListener.STACK_DURATION_SECONDS - 1f);
        assertEquals(2, grace.stacks());
        grace.advance(1f);
        assertEquals(0, grace.stacks());
    }
}
