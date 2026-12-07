package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.compat.NightcrossStardust;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

class RageFueledListenerTest {

    private static final String MOD_ID = "exiledSector_rageFueled_gazer";

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private static ShipAPI ship(float fluxLevel, float hullLevel) {
        ShipAPI ship = TestShip.ship("gazer")
                .dynamic(RageFueledListener.FLUX_LEVEL_REGENERATION_PERCENT_KEY, 30f)
                .dynamic(RageFueledListener.MISSING_HULL_REGENERATION_PERCENT_KEY, 30f).build();
        when(ship.getFluxLevel()).thenReturn(fluxLevel);
        when(ship.getHullLevel()).thenReturn(hullLevel);
        return ship;
    }

    private static final float FULL_EFFECT_HULL_LEVEL = RageFueledListener.FULL_EFFECT_HULL_LEVEL_PERCENT / 100f;
    private static final float HALFWAY_HULL_LEVEL = (1f + FULL_EFFECT_HULL_LEVEL) / 2f;

    private static MutableStat regeneration(ShipAPI ship) {
        return ship.getMutableStats().getDynamic().getStat(NightcrossStardust.REGENERATION_STAT);
    }

    @Test
    void stardustRegenerationScalesWithFluxLevelAndMissingHull() {
        ShipAPI ship = ship(0.5f, HALFWAY_HULL_LEVEL);
        new RageFueledListener(ship, new FakeStardust(), new Random()).advance(0.1f);

        assertEquals(15f, regeneration(ship).getPercentStatMod(MOD_ID + "_fluxLevel").getValue(), 1e-3f);
        assertEquals(15f, regeneration(ship).getPercentStatMod(MOD_ID + "_missingHull").getValue(), 1e-3f);
    }

    @Test
    void anUndamagedShipAtZeroFluxGetsNoBonus() {
        ShipAPI ship = ship(0f, 1f);
        new RageFueledListener(ship, new FakeStardust(), new Random()).advance(0.1f);

        assertNull(regeneration(ship).getPercentStatMod(MOD_ID + "_fluxLevel"));
        assertNull(regeneration(ship).getPercentStatMod(MOD_ID + "_missingHull"));
    }

    @Test
    void missingHullReachesItsFullShareAtTheFullEffectHullLevel() {
        assertEquals(0f, RageFueledListener.missingHullShare(1f), 1e-4f);
        assertEquals(0.5f, RageFueledListener.missingHullShare(HALFWAY_HULL_LEVEL), 1e-4f);
        assertEquals(1f, RageFueledListener.missingHullShare(FULL_EFFECT_HULL_LEVEL), 1e-4f);
        assertEquals(1f, RageFueledListener.missingHullShare(FULL_EFFECT_HULL_LEVEL / 3f), 1e-4f);
    }
}
