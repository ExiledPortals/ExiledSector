package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FurorListenerTest {

    private static ShipAPI ship(String id, int owner, Map<String, Float> magnitudes) {
        return TestShip.ship(id).owner(owner).dynamic(magnitudes).build();
    }

    private static float rateOfFirePercent(ShipAPI ship) {
        MutableStat.StatMod mod = ship.getMutableStats().getEnergyRoFMult().getPercentStatMod("exiledSector_furor_furor");
        return mod == null ? 0f : mod.getValue();
    }

    private static DamageAPI damage(float amount, float emp) {
        DamageAPI damage = mock(DamageAPI.class);
        when(damage.getDamage()).thenReturn(amount);
        when(damage.getFluxComponent()).thenReturn(emp);
        when(damage.computeFluxDealt(0f)).thenReturn(emp);
        when(damage.getMultiplier()).thenReturn(1f);
        return damage;
    }

    @Test
    void furorCountsShieldHitsAtTheirWeightWithoutEmpAndBeamTicksBySeconds() {
        DamageAPI hullHit = damage(100f, 40f);
        assertEquals(100f + 40f * FurorListener.EMP_WEIGHT, FurorListener.countedDamage(hullHit, false), 0.001f);
        assertEquals(100f * FurorListener.SHIELD_HIT_WEIGHT, FurorListener.countedDamage(hullHit, true), 0.001f);

        DamageAPI beamTick = damage(500f, 0f);
        when(beamTick.isDps()).thenReturn(true);
        when(beamTick.getDpsDuration()).thenReturn(0.1f);
        assertEquals(50f, FurorListener.countedDamage(beamTick, false), 0.001f);
        when(beamTick.getMultiplier()).thenReturn(0.5f);
        when(beamTick.getDamage()).thenReturn(250f);
        assertEquals(25f, FurorListener.countedDamage(beamTick, false), 0.001f, "a half-bright beam counts its multiplier once, not squared");
    }

    @Test
    void furorCountsEmpAfterDamageModifiersAndAcrossTheBeamTick() {
        DamageAPI beamTick = damage(500f, 0f);
        when(beamTick.isDps()).thenReturn(true);
        when(beamTick.getDpsDuration()).thenReturn(0.1f);
        when(beamTick.computeFluxDealt(0f)).thenReturn(40f);

        assertEquals(50f + 40f * FurorListener.EMP_WEIGHT, FurorListener.countedDamage(beamTick, false), 0.001f);
    }

    @Test
    void furorBuildsToItsCapFromDamageAndFadesOverTime() {
        ShipAPI ship = ship("furor", 0, Map.of(FurorListener.RATE_OF_FIRE_PERCENT_KEY, 15f));
        when(ship.getHullSize()).thenReturn(HullSize.DESTROYER);
        FurorListener furor = new FurorListener(ship);
        ShipAPI enemy = ship("enemy", 1, Map.of());
        DamageAPI hit = damage(FurorListener.DAMAGE_FOR_FULL_FUROR.of(HullSize.DESTROYER) / 2f, 0f);
        ShipAPI enemyFighter = ship("fighter", 1, Map.of());
        when(enemyFighter.isFighter()).thenReturn(true);
        furor.modifyDamageDealt(null, enemyFighter, hit, new Vector2f(), false);
        assertEquals(0f, rateOfFirePercent(ship), 0.001f);

        furor.modifyDamageDealt(null, enemy, hit, new Vector2f(), false);
        assertEquals(Math.round(15f / 2f), rateOfFirePercent(ship), 0.001f);
        furor.modifyDamageDealt(null, enemy, hit, new Vector2f(), false);
        furor.modifyDamageDealt(null, enemy, hit, new Vector2f(), false);
        assertEquals(15f, rateOfFirePercent(ship), 0.001f);

        furor.advance(5f);
        float faded = Math.round(15f - FurorListener.DECAY_PERCENT_PER_SECOND * 5f);
        assertEquals(faded, rateOfFirePercent(ship), 0.001f);

        furor.modifyDamageDealt(null, ship("ally", 0, Map.of()), hit, new Vector2f(), false);
        assertEquals(faded, rateOfFirePercent(ship), 0.001f);
    }
}
