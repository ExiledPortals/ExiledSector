package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import static exiledsector.skills.skilleffect.TestHits.damage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class PristineShipDamageListenerTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() {
        game.dMods("degraded_engines");
        game.hullMod("heavyarmor");
    }

    private static ShipAPI ship(String id, int owner, String... hullMods) {
        return TestShip.ship(id).owner(owner).mods(hullMods).build();
    }

    private static PristineShipDamageListener listener(float percent) {
        return new PristineShipDamageListener(TestShip.ship("reaper").dynamic(PristineShipDamageListener.DAMAGE_PERCENT_KEY, percent).build());
    }

    @Test
    void hitsOnEnemyShipsWithoutDModsDealTheBonusDamage() {
        PristineShipDamageListener listener = listener(8f);
        ShipAPI pristine = ship("pristine", 1, "heavyarmor");
        DamageAPI firstHit = damage();
        DamageAPI secondHit = damage();

        String modId = listener.modifyDamageDealt(null, pristine, firstHit, new Vector2f(), false);
        listener.modifyDamageDealt(null, pristine, secondHit, new Vector2f(), true);

        assertEquals("exiledSector_pristineShipDamage_reaper", modId);
        verify(firstHit.getModifier()).modifyPercent(modId, 8f);
        verify(secondHit.getModifier()).modifyPercent(modId, 8f);
        verify(pristine.getVariant(), times(1)).getHullMods();
    }

    @Test
    void scarredShipsStrikecraftAndAlliesGetNoBonus() {
        PristineShipDamageListener listener = listener(8f);
        ShipAPI fighter = TestShip.fighter().id("fighter").enemy().build();
        DamageAPI hit = damage();

        assertNull(listener.modifyDamageDealt(null, ship("scarred", 1, "heavyarmor", "degraded_engines"), hit, new Vector2f(), false));
        assertNull(listener.modifyDamageDealt(null, fighter, hit, new Vector2f(), false));
        assertNull(listener.modifyDamageDealt(null, ship("ally", 0), hit, new Vector2f(), false));
        assertNull(listener(0f).modifyDamageDealt(null, ship("pristine", 1), hit, new Vector2f(), false));
        verify(hit.getModifier(), never()).modifyPercent(anyString(), anyFloat());
    }
}
