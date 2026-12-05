package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.skills.skilleffect.CombatTestShips;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import static exiledsector.skills.skilleffect.TestHits.damage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CrewedShipDamageListenerTest {

    private static ShipAPI ship(String id, int owner, boolean automated) {
        ShipAPI ship = CombatTestShips.ship(mock(MutableShipStatsAPI.class, RETURNS_DEEP_STUBS)).id(id).owner(owner).build();
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(ship.getVariant()).thenReturn(variant);
        when(variant.hasHullMod(HullMods.AUTOMATED)).thenReturn(automated);
        return ship;
    }

    private static CrewedShipDamageListener listener(float percent) {
        ShipAPI owner = ship("remnant", 0, true);
        when(owner.getMutableStats().getDynamic().getValue(CrewedShipDamageListener.DAMAGE_PERCENT_KEY, 0f)).thenReturn(percent);
        return new CrewedShipDamageListener(owner);
    }

    @Test
    void hitsOnEnemyCrewedShipsDealTheBonusDamage() {
        DamageAPI hit = damage();

        String modId = listener(30f).modifyDamageDealt(null, ship("onslaught", 1, false), hit, new Vector2f(), false);

        assertEquals("exiledSector_crewedShipDamage_remnant", modId);
        verify(hit.getModifier()).modifyPercent(modId, 30f);
    }

    @Test
    void automatedTargetsAlliesAndNonShipsGetNoBonus() {
        CrewedShipDamageListener listener = listener(30f);
        DamageAPI hit = damage();

        assertNull(listener.modifyDamageDealt(null, ship("drone", 1, true), hit, new Vector2f(), false));
        assertNull(listener.modifyDamageDealt(null, ship("ally", 0, false), hit, new Vector2f(), false));
        assertNull(listener.modifyDamageDealt(null, null, hit, new Vector2f(), false));
        verify(hit.getModifier(), never()).modifyPercent(anyString(), anyFloat());
    }
}
