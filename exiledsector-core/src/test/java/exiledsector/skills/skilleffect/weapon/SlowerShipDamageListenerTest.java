package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import static exiledsector.skills.skilleffect.TestHits.damage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SlowerShipDamageListenerTest {

    private static ShipAPI ship(String id, int owner, float topSpeed) {
        return withTopSpeed(TestShip.ship(id).owner(owner).build(), topSpeed);
    }

    private static ShipAPI withTopSpeed(ShipAPI ship, float topSpeed) {
        when(ship.getMaxSpeed()).thenReturn(topSpeed);
        return ship;
    }

    private static SlowerShipDamageListener listener(float topSpeed, float percent) {
        return new SlowerShipDamageListener(withTopSpeed(TestShip.ship("hunter").dynamic(SlowerShipDamageListener.DAMAGE_PERCENT_KEY, percent).build(), topSpeed));
    }

    @Test
    void hitsOnSlowerEnemyShipsDealTheBonusDamage() {
        DamageAPI hit = damage();

        String modId = listener(120f, 8f).modifyDamageDealt(null, ship("prey", 1, 80f), hit, new Vector2f(), false);

        assertEquals("exiledSector_slowerShipDamage_hunter", modId);
        verify(hit.getModifier()).modifyPercent(modId, 8f);
    }

    @Test
    void flamedOutAndTimeDilatedTargetsCountAsSlower() {
        ShipAPI flamedOut = ship("flamed out", 1, 200f);
        when(flamedOut.getEngineController().isFlamedOut()).thenReturn(true);
        ShipAPI dilated = ship("dilated", 1, 150f);
        dilated.getMutableStats().getTimeMult().setBaseValue(0.5f);
        SlowerShipDamageListener listener = listener(120f, 8f);

        DamageAPI flamedOutHit = damage();
        DamageAPI dilatedHit = damage();

        String flamedOutModId = listener.modifyDamageDealt(null, flamedOut, flamedOutHit, new Vector2f(), false);
        String dilatedModId = listener.modifyDamageDealt(null, dilated, dilatedHit, new Vector2f(), false);

        assertEquals(0f, SlowerShipDamageListener.currentTopSpeed(flamedOut));
        assertEquals(75f, SlowerShipDamageListener.currentTopSpeed(dilated), 0.001f);
        verify(flamedOutHit.getModifier()).modifyPercent(flamedOutModId, 8f);
        verify(dilatedHit.getModifier()).modifyPercent(dilatedModId, 8f);
    }

    @Test
    void fasterOrEqualShipsStrikecraftAndAlliesTakeNormalDamage() {
        SlowerShipDamageListener listener = listener(120f, 8f);
        DamageAPI hit = damage();
        ShipAPI fighter = withTopSpeed(TestShip.fighter().id("fighter").enemy().build(), 50f);

        assertNull(listener.modifyDamageDealt(null, ship("faster", 1, 150f), hit, new Vector2f(), false));
        assertNull(listener.modifyDamageDealt(null, ship("equal", 1, 120f), hit, new Vector2f(), false));
        assertNull(listener.modifyDamageDealt(null, fighter, hit, new Vector2f(), false));
        assertNull(listener.modifyDamageDealt(null, ship("ally", 0, 50f), hit, new Vector2f(), false));
        verify(hit.getModifier(), never()).modifyPercent(anyString(), anyFloat());
    }
}
