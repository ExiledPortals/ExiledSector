package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static exiledsector.skills.skilleffect.special.BorrowedGraceListener.DAMAGE_PER_STACK;
import static exiledsector.skills.skilleffect.special.BorrowedGraceListener.PERCENT_PER_STACK;
import static exiledsector.skills.skilleffect.special.BorrowedGraceListener.SLOW_DAMAGE_PER_STACK;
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

    private static int stacks(ShipAPI ship) {
        MutableStat.StatMod speed = ship.getMutableStats().getMaxSpeed().getPercentStatMod(GRACE_MOD_ID);
        return speed == null ? 0 : Math.round(speed.getValue() / PERCENT_PER_STACK);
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
        assertEquals(0, stacks(ship));

        grace.reportDamageApplied(null, ship, hit(0.9f * DAMAGE_PER_STACK, 0.6f * DAMAGE_PER_STACK));
        assertEquals(1, stacks(ship));
        assertEquals(PERCENT_PER_STACK, stats.getMaxSpeed().getPercentStatMod(GRACE_MOD_ID).getValue(), 1e-4f);
        assertEquals(1f - PERCENT_PER_STACK / 100f, stats.getHullDamageTakenMult().getMultStatMod(GRACE_MOD_ID).getValue(), 1e-4f);
        assertEquals(1f - PERCENT_PER_STACK / 100f, stats.getEnergyWeaponFluxCostMod().getMultBonus(GRACE_MOD_ID).getValue(), 1e-4f);

        grace.reportDamageApplied(null, ship, hit(0f, 0.6f * DAMAGE_PER_STACK));
        assertEquals(2, stacks(ship));
        assertEquals(2f * PERCENT_PER_STACK, stats.getFluxDissipation().getPercentStatMod(GRACE_MOD_ID).getValue(), 1e-4f);
    }

    @Test
    void slowStacksAloneComeAtTheSlowerRateWithTheFullStackEffect() {
        ShipAPI ship = ship("grace", 0, Map.of(BorrowedGraceListener.SLOW_MAX_STACKS_KEY, 10f));
        BorrowedGraceListener grace = new BorrowedGraceListener(ship);

        grace.reportDamageApplied(null, ship, hit(0f, DAMAGE_PER_STACK));
        assertEquals(0, stacks(ship));

        grace.reportDamageApplied(null, ship, hit(SLOW_DAMAGE_PER_STACK - DAMAGE_PER_STACK, 0f));
        assertEquals(1, stacks(ship));
        assertEquals(PERCENT_PER_STACK, ship.getMutableStats().getMaxSpeed().getPercentStatMod(GRACE_MOD_ID).getValue(), 1e-4f);
    }

    @Test
    void theNodeAndSlowStacksShareOnePoolAtTheNodesFasterRate() {
        ShipAPI ship = ship("grace", 0, Map.of(BorrowedGraceListener.MAX_STACKS_KEY, 2f, BorrowedGraceListener.SLOW_MAX_STACKS_KEY, 1f));
        BorrowedGraceListener grace = new BorrowedGraceListener(ship);

        assertEquals(3, grace.maxStacks());
        assertEquals(DAMAGE_PER_STACK, grace.damagePerStack());
        grace.reportDamageApplied(null, ship, hit(0f, 4f * DAMAGE_PER_STACK));
        assertEquals(3, stacks(ship));
    }

    @Test
    void graceStacksExpireAfterTheirDurationButNotWhilePhased() {
        ShipAPI ship = graceShip(20f);
        BorrowedGraceListener grace = new BorrowedGraceListener(ship);

        grace.reportDamageApplied(null, ship, hit(0f, DAMAGE_PER_STACK));
        when(ship.isPhased()).thenReturn(true);
        grace.advance(BorrowedGraceListener.STACK_DURATION_SECONDS * 2f);
        assertEquals(1, stacks(ship));

        when(ship.isPhased()).thenReturn(false);
        grace.advance(BorrowedGraceListener.STACK_DURATION_SECONDS);
        assertEquals(0, stacks(ship));
        assertNull(ship.getMutableStats().getMaxSpeed().getPercentStatMod(GRACE_MOD_ID));
    }

    @Test
    void graceReplacesTheOldestStackAtTheCap() {
        ShipAPI ship = graceShip(2f);
        BorrowedGraceListener grace = new BorrowedGraceListener(ship);

        grace.reportDamageApplied(null, ship, hit(0f, DAMAGE_PER_STACK));
        grace.advance(10f);
        grace.reportDamageApplied(null, ship, hit(0f, 2f * DAMAGE_PER_STACK));
        assertEquals(2, stacks(ship));

        grace.advance(BorrowedGraceListener.STACK_DURATION_SECONDS - 1f);
        assertEquals(2, stacks(ship));
        grace.advance(1f);
        assertEquals(0, stacks(ship));
    }
}
