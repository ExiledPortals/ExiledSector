package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ArmorGridAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.AdditionalMatchers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HullLossTest {

    private static ShipAPI damagedShip(float hitpoints) {
        return TestShip.ship().hitpoints(hitpoints, 1000f).build();
    }

    @Test
    void hullLossTheShipSurvivesComesStraightOffItsHitpoints() {
        ShipAPI ship = damagedShip(100f);
        CombatEngineAPI engine = mock(CombatEngineAPI.class);

        HullLoss.take(ship, 30f, null, engine);

        assertEquals(70f, ship.getHitpoints(), 0.01f);
        verify(engine, never()).applyDamage(any(CombatEntityAPI.class), any(Vector2f.class), anyFloat(), any(DamageType.class), anyFloat(), anyBoolean(), anyBoolean(), any());
    }

    @Test
    void lethalHullLossLeavesOneHitpointAndLandsAKillingBlowFromTheAttacker() {
        ShipAPI ship = damagedShip(20f);
        ShipAPI attacker = mock(ShipAPI.class);
        CombatEngineAPI engine = mock(CombatEngineAPI.class);

        HullLoss.take(ship, 30f, attacker, engine);

        assertEquals(HullLoss.KILLING_BLOW_HULL_LEFT, ship.getHitpoints(), 0.01f);
        verify(engine).applyDamage(same(ship), any(Vector2f.class), AdditionalMatchers.eq(HullLoss.KILLING_BLOW_MULTIPLE * HullLoss.KILLING_BLOW_HULL_LEFT, 0.01f),
                eq(DamageType.ENERGY), eq(0f), eq(true), eq(false), same(attacker));
    }

    @Test
    void theKillingBlowGrowsToBeatTheShipsDamageResistance() {
        ShipAPI ship = damagedShip(40f);
        ship.getMutableStats().getHullDamageTakenMult().setBaseValue(0.5f);
        ship.getMutableStats().getEnergyDamageTakenMult().setBaseValue(0.5f);

        assertEquals(HullLoss.KILLING_BLOW_MULTIPLE * 40f / 0.25f, HullLoss.killingBlowDamage(ship), 0.01f);
    }

    @Test
    void theKillingBlowGrowsToCutThroughArmourThatTakesLessDamage() {
        ShipAPI ship = damagedShip(10f);
        ArmorGridAPI armor = mock(ArmorGridAPI.class);
        when(armor.getArmorRating()).thenReturn(100f);
        when(ship.getArmorGrid()).thenReturn(armor);
        ship.getMutableStats().getArmorDamageTakenMult().setBaseValue(0.5f);

        assertEquals(HullLoss.KILLING_BLOW_MULTIPLE * (10f + 100f / 0.5f), HullLoss.killingBlowDamage(ship), 0.01f);
    }

    @Test
    void aStatThatMakesTheShipImmuneDoesNotTurnTheKillingBlowIntoNothing() {
        ShipAPI ship = damagedShip(10f);
        ship.getMutableStats().getEnergyDamageTakenMult().setBaseValue(0f);

        assertEquals(HullLoss.KILLING_BLOW_MULTIPLE * 10f, HullLoss.killingBlowDamage(ship), 0.01f);
    }
}
